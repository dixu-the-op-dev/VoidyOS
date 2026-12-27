package com.xos20.launcher.jarvis

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.ui.graphics.Color
import com.xos20.launcher.BarCard
import com.xos20.launcher.BarKind
import com.xos20.launcher.DynamicBarController
import com.xos20.launcher.DynamicBarLiveSignals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.Calendar
import java.util.Locale

class JarvisRoutineRunner(
    private val context: Context,
    private val repository: JarvisRepository,
    private val registry: JarvisToolRegistry
) {
    suspend fun runProtocolByName(
        nameOrId: String,
        settings: JarvisSettingsState,
        onOpenVideoStudio: (String, String?) -> Unit = { _, _ -> }
    ): JarvisToolExecution {
        repository.seedDefaultRoutines()
        val all = repository.getRoutinesOnce()
        val q = nameOrId.trim().lowercase(Locale.US)
        val routine = all.firstOrNull {
            it.id.equals(q, true) || it.name.lowercase(Locale.US).contains(q)
        } ?: return JarvisToolExecution(
            "run_protocol",
            "Protocol '$nameOrId' not found",
            "Available protocols: ${all.joinToString { it.name }}",
            false
        )
        return runRoutine(routine, settings, onOpenVideoStudio)
    }

    suspend fun runRoutine(
        routine: JarvisRoutineEntity,
        settings: JarvisSettingsState,
        onOpenVideoStudio: (String, String?) -> Unit = { _, _ -> }
    ): JarvisToolExecution {
        val steps = parseSteps(routine.stepsJson)
        val summaries = mutableListOf<String>()
        var allOk = true
        for (call in steps) {
            val outcome = registry.execute(call, settings, onOpenVideoStudio)
            summaries += "${call.tool}: ${outcome.execution.summary}"
            if (!outcome.execution.success) allOk = false
            repository.appendLog(
                JarvisLogEntity(
                    threadId = "routine_${routine.id}",
                    toolName = call.tool,
                    argsSummary = call.args.toString(),
                    riskLevel = registry.riskForTool(call.tool, settings.plugins).label,
                    approved = true,
                    success = outcome.execution.success,
                    resultSummary = outcome.execution.summary
                )
            )
        }
        repository.upsertRoutine(routine.copy(lastRunAt = System.currentTimeMillis()))
        return JarvisToolExecution(
            tool = "run_protocol",
            summary = "Executed '${routine.name}' (${steps.size} steps)",
            details = summaries.joinToString("\n"),
            success = allOk
        )
    }

    companion object {
        fun parseSteps(stepsJson: String): List<JarvisToolCall> {
            return runCatching {
                val arr = JSONArray(stepsJson)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val tool = obj.optString("tool").trim()
                        if (tool.isEmpty()) continue
                        val argsObj = obj.optJSONObject("args")
                        val map = mutableMapOf<String, String>()
                        if (argsObj != null) {
                            val keys = argsObj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                map[k] = argsObj.opt(k)?.toString().orEmpty()
                            }
                        }
                        add(JarvisToolCall(tool = tool, args = map))
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}

object JarvisRoutineScheduler {
    const val ACTION_RUN_PROTOCOL = "com.xos20.launcher.ACTION_RUN_JARVIS_PROTOCOL"
    const val EXTRA_ROUTINE_ID = "routine_id"

    fun syncSchedule(context: Context, routine: JarvisRoutineEntity) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pendingIntentFor(context, routine.id)
        if (!routine.enabled || routine.triggerType != "daily_time" || routine.scheduleHour !in 0..23) {
            am.cancel(pi)
            return
        }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, routine.scheduleHour)
            set(Calendar.MINUTE, routine.scheduleMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        }
    }

    fun checkProactiveAlerts(context: Context, onOpenJarvis: (String) -> Unit = {}) {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) (level * 100) / scale else 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        if (pct in 1..15 && !charging) {
            DynamicBarController.postSystemTransient(
                card = BarCard(
                    id = "jarvis_proactive_battery",
                    sourceKey = "jarvis",
                    kind = BarKind.JARVIS,
                    priority = 68,
                    title = "Jarvis Power Advisory ($pct%)",
                    subtitle = "Low battery — tap to run Focus / Power Save",
                    accentColor = Color(0xFFF59E0B),
                    primaryActionLabel = "Conserve",
                    onPrimaryAction = {
                        DynamicBarLiveSignals.systemTransientCard.value = null
                        onOpenJarvis("Run Focus protocol and lower screen brightness to 25%")
                    },
                    onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
                ),
                durationMs = 8000L
            )
        }
    }

    private fun pendingIntentFor(context: Context, routineId: String): PendingIntent {
        val intent = Intent(context, JarvisRoutineReceiver::class.java).apply {
            action = ACTION_RUN_PROTOCOL
            putExtra(EXTRA_ROUTINE_ID, routineId)
        }
        return PendingIntent.getBroadcast(
            context,
            routineId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class JarvisRoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val routineId = intent.getStringExtra(JarvisRoutineScheduler.EXTRA_ROUTINE_ID) ?: return
        val pending = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val db = JarvisDatabase.getInstance(appCtx)
                val repo = JarvisRepository(db.jarvisDao())
                val routine = repo.getRoutineById(routineId) ?: return@launch
                val store = JarvisSecurityStore(appCtx)
                val ai = JarvisAiClient(appCtx)
                val reg = JarvisToolRegistry(appCtx, ai, repo)
                val runner = JarvisRoutineRunner(appCtx, repo, reg)
                val exec = runner.runRoutine(routine, store.current)
                // Re-arm next day's trigger
                JarvisRoutineScheduler.syncSchedule(appCtx, routine)
                DynamicBarController.postSystemTransient(
                    card = BarCard(
                        id = "jarvis_routine_${routine.id}",
                        sourceKey = "jarvis",
                        kind = BarKind.JARVIS,
                        priority = 64,
                        title = "Protocol: ${routine.name}",
                        subtitle = exec.summary,
                        accentColor = Color(0xFF00E5FF),
                        onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
                    ),
                    durationMs = 6000L
                )
            } finally {
                pending.finish()
            }
        }
    }
}
