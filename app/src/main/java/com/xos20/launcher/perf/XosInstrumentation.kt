package com.xos20.launcher.perf

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.StrictMode
import android.os.SystemClock
import android.os.Trace
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.ref.ReferenceQueue
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.math.roundToInt

enum class LagLevel { Full, NoCaustics, NoLens, Light, Static, Solid }

data class PerfSnapshot(
    val level: LagLevel = LagLevel.Full,
    val avgMs: Float = 0f,
    val p50Ms: Float = 0f,
    val p95Ms: Float = 0f,
    val p99Ms: Float = 0f,
    val jankFrames: Int = 0,
    val totalFrames: Int = 0,
    val idleFps: Int = 0,
    val coldStartMs: Long = 0L,
    val warmStartMs: Long = 0L,
    val rssMb: Int = 0,
    val thermalStatus: Int = 0,
    val powerSave: Boolean = false
)

object LagGuard {
    private const val PREF = "xos_perf_guard"
    private const val KEY_OVERRIDE = "lag_guard_override"

    var level by mutableStateOf(LagLevel.Full)
        private set
    var manualOverride by mutableStateOf<LagLevel?>(null)
        private set
    var thermalStatus by mutableIntStateOf(0)
        private set
    var powerSaveMode by mutableStateOf(false)
        private set

    private var autoLevel = LagLevel.Full
    private var frames = 0
    private var bad = 0
    private var winStart = 0L
    private var lastChange = 0L
    private var stableSince = 0L
    private var thermalRegistered = false
    private var thermalListener: Any? = null
    private var powerReceiver: BroadcastReceiver? = null

    val effectiveLevel: LagLevel
        get() = manualOverride ?: maxLevel(autoLevel, floorFromDeviceHealth())

    private fun floorFromDeviceHealth(): LagLevel {
        var minLvl = LagLevel.Full
        if (powerSaveMode) minLvl = maxLevel(minLvl, LagLevel.NoLens)
        if (Build.VERSION.SDK_INT >= 29) {
            minLvl = when {
                thermalStatus >= PowerManager.THERMAL_STATUS_CRITICAL -> maxLevel(minLvl, LagLevel.Static)
                thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE -> maxLevel(minLvl, LagLevel.Light)
                thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE -> maxLevel(minLvl, LagLevel.NoCaustics)
                else -> minLvl
            }
        }
        return minLvl
    }

    private fun maxLevel(a: LagLevel, b: LagLevel): LagLevel =
        if (a.ordinal >= b.ordinal) a else b

    fun loadPrefs(ctx: Context) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val raw = sp.getInt(KEY_OVERRIDE, -1)
        manualOverride = if (raw in LagLevel.entries.indices) LagLevel.entries[raw] else null
        level = effectiveLevel
    }

    fun setManualOverride(ctx: Context, target: LagLevel?) {
        manualOverride = target
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_OVERRIDE, target?.ordinal ?: -1)
            .apply()
        level = effectiveLevel
    }

    fun updateDeviceHealth(thermal: Int, powerSave: Boolean) {
        thermalStatus = thermal
        powerSaveMode = powerSave
        level = effectiveLevel
    }

    fun resetForTest() {
        autoLevel = LagLevel.Full
        manualOverride = null
        thermalStatus = 0
        powerSaveMode = false
        frames = 0
        bad = 0
        winStart = 0L
        lastChange = 0L
        stableSince = 0L
        level = LagLevel.Full
    }

    fun onFrame(frameNs: Long, targetNs: Long, now: Long) {
        if (winStart == 0L) winStart = now
        frames++
        if (frameNs > targetNs * 1.6) bad++
        if (now - winStart < 1000L) return
        val ratio = bad / max(1f, frames.toFloat())
        val floor = floorFromDeviceHealth()
        if (frames >= 20 && ratio > 0.25f && now - lastChange >= 2500L && autoLevel != LagLevel.Solid) {
            autoLevel = LagLevel.entries[autoLevel.ordinal + 1]
            lastChange = now
            stableSince = now
        } else if (frames >= 20 && ratio < 0.03f && now - stableSince >= 8000L && autoLevel.ordinal > floor.ordinal) {
            autoLevel = LagLevel.entries[autoLevel.ordinal - 1]
            lastChange = now
            stableSince = now
        } else if (ratio >= 0.03f) {
            stableSince = now
        }
        frames = 0
        bad = 0
        winStart = now
        level = effectiveLevel
    }

    fun attachSystemListeners(ctx: Context) {
        loadPrefs(ctx)
        val appCtx = ctx.applicationContext
        val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        powerSaveMode = pm.isPowerSaveMode
        if (Build.VERSION.SDK_INT >= 29) {
            thermalStatus = runCatching { pm.currentThermalStatus }.getOrDefault(0)
            if (!thermalRegistered) {
                val l = PowerManager.OnThermalStatusChangedListener { status ->
                    updateDeviceHealth(status, pm.isPowerSaveMode)
                }
                runCatching {
                    pm.addThermalStatusListener(appCtx.mainExecutor, l)
                    thermalListener = l
                    thermalRegistered = true
                }
            }
        }
        if (powerReceiver == null) {
            val rx = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    updateDeviceHealth(thermalStatus, pm.isPowerSaveMode)
                }
            }
            runCatching {
                appCtx.registerReceiver(rx, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
                powerReceiver = rx
            }
        }
        level = effectiveLevel
    }

    fun detachSystemListeners(ctx: Context) {
        val appCtx = ctx.applicationContext
        if (Build.VERSION.SDK_INT >= 29 && thermalRegistered) {
            val l = thermalListener as? PowerManager.OnThermalStatusChangedListener
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            if (l != null) runCatching { pm?.removeThermalStatusListener(l) }
            thermalRegistered = false
            thermalListener = null
        }
        powerReceiver?.let {
            runCatching { appCtx.unregisterReceiver(it) }
            powerReceiver = null
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
object InteractionGate {
    private val activeTags = LinkedHashSet<String>()
    private val _isInteracting = MutableStateFlow(false)
    val isInteracting: StateFlow<Boolean> = _isInteracting.asStateFlow()
    var lastInteractionUptimeMs by mutableLongStateOf(0L)
        private set

    val ioDispatcher = Dispatchers.IO.limitedParallelism(2)
    val cpuDispatcher = Dispatchers.Default.limitedParallelism(2)

    private fun safeUptimeMs(): Long =
        runCatching { SystemClock.uptimeMillis() }.getOrElse { System.nanoTime() / 1_000_000L }

    @Synchronized
    fun begin(tag: String) {
        activeTags.add(tag)
        lastInteractionUptimeMs = safeUptimeMs()
        if (!_isInteracting.value) _isInteracting.value = true
    }

    @Synchronized
    fun end(tag: String) {
        activeTags.remove(tag)
        lastInteractionUptimeMs = safeUptimeMs()
        if (activeTags.isEmpty() && _isInteracting.value) _isInteracting.value = false
    }

    @Synchronized
    fun resetForTest() {
        activeTags.clear()
        _isInteracting.value = false
        lastInteractionUptimeMs = 0L
    }

    fun isInCausticsWindow(nowMs: Long = safeUptimeMs()): Boolean {
        if (_isInteracting.value) return true
        val elapsed = nowMs - lastInteractionUptimeMs
        return lastInteractionUptimeMs > 0L && elapsed in 0L..1200L
    }

    suspend fun awaitIdle() {
        if (!_isInteracting.value) return
        isInteracting.first { !it }
    }
}

inline fun <T> xosTrace(section: String, block: () -> T): T {
    Trace.beginSection(section.take(120))
    return try {
        block()
    } finally {
        Trace.endSection()
    }
}

object XosFrameMetricsTracker {
    private const val RING_SIZE = 240
    private val samplesNs = LongArray(RING_SIZE)
    private var cursor = 0
    private var filled = 0

    var totalFrames by mutableIntStateOf(0)
        private set
    var jankFrames by mutableIntStateOf(0)
        private set
    var idleFramesPerSec by mutableIntStateOf(0)
        private set
    var coldStartMs by mutableLongStateOf(0L)
        private set
    var warmStartMs by mutableLongStateOf(0L)
        private set

    private var appStartElapsedMs = 0L
    private var firstFrameRecorded = false
    private var lastPauseElapsedMs = 0L
    private var idleWinStartMs = 0L
    private var idleWinCount = 0

    private var fmThread: HandlerThread? = null
    private var attachedListener: Window.OnFrameMetricsAvailableListener? = null
    var activeScreenTag by mutableStateOf("home")

    fun markProcessStart() {
        if (appStartElapsedMs == 0L) appStartElapsedMs = SystemClock.elapsedRealtime()
    }

    fun markFirstFrameDrawn() {
        if (!firstFrameRecorded && appStartElapsedMs > 0L) {
            firstFrameRecorded = true
            coldStartMs = (SystemClock.elapsedRealtime() - appStartElapsedMs).coerceAtLeast(1L)
        }
    }

    fun markActivityPause() {
        lastPauseElapsedMs = SystemClock.elapsedRealtime()
    }

    fun markActivityResume() {
        if (lastPauseElapsedMs > 0L) {
            warmStartMs = (SystemClock.elapsedRealtime() - lastPauseElapsedMs).coerceIn(1L, 5000L)
        }
    }

    fun attach(activity: Activity, targetHzProvider: () -> Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val thread = fmThread ?: HandlerThread("xos_frame_metrics", Process.THREAD_PRIORITY_BACKGROUND).apply {
            start()
            fmThread = this
        }
        val handler = Handler(thread.looper)
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
                markFirstFrameDrawn()
            }
            val uiNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
                .takeIf { it > 0L }
                ?: metrics.getMetric(FrameMetrics.DRAW_DURATION)
            if (uiNs <= 0L) return@OnFrameMetricsAvailableListener
            val hz = targetHzProvider().coerceIn(60f, 144f)
            val targetNs = (1_000_000_000.0 / hz).toLong()
            recordFrame(uiNs, targetNs)
        }
        runCatching {
            activity.window.addOnFrameMetricsAvailableListener(listener, handler)
            attachedListener = listener
        }
    }

    fun detach(activity: Activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        attachedListener?.let { l ->
            runCatching { activity.window.removeOnFrameMetricsAvailableListener(l) }
        }
        attachedListener = null
    }

    @Synchronized
    fun recordFrame(durationNs: Long, targetNs: Long) {
        samplesNs[cursor] = durationNs
        cursor = (cursor + 1) % RING_SIZE
        if (filled < RING_SIZE) filled++
        totalFrames++
        if (durationNs > (targetNs * 1.15).toLong()) jankFrames++

        val now = SystemClock.uptimeMillis()
        LagGuard.onFrame(durationNs, targetNs, now)
        if (!InteractionGate.isInteracting.value && !InteractionGate.isInCausticsWindow(now)) {
            if (idleWinStartMs == 0L) idleWinStartMs = now
            idleWinCount++
            if (now - idleWinStartMs >= 1000L) {
                idleFramesPerSec = idleWinCount
                idleWinCount = 0
                idleWinStartMs = now
            }
        } else {
            idleWinCount = 0
            idleWinStartMs = now
        }
    }

    @Synchronized
    fun snapshot(): PerfSnapshot {
        val arr = LongArray(filled)
        for (i in 0 until filled) arr[i] = samplesNs[i]
        arr.sort()
        fun pct(p: Float): Float {
            if (arr.isEmpty()) return 0f
            val idx = ((arr.size - 1) * p).roundToInt().coerceIn(0, arr.lastIndex)
            return arr[idx] / 1_000_000f
        }
        val avg = if (arr.isEmpty()) 0f else arr.average().toFloat() / 1_000_000f
        val mi = Debug.MemoryInfo()
        runCatching { Debug.getMemoryInfo(mi) }
        val rssMb = (mi.totalPss / 1024f).roundToInt().coerceAtLeast(
            ((Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L)).toInt()
        )
        return PerfSnapshot(
            level = LagGuard.level,
            avgMs = avg,
            p50Ms = pct(0.50f),
            p95Ms = pct(0.95f),
            p99Ms = pct(0.99f),
            jankFrames = jankFrames,
            totalFrames = totalFrames,
            idleFps = idleFramesPerSec,
            coldStartMs = coldStartMs,
            warmStartMs = warmStartMs,
            rssMb = rssMb,
            thermalStatus = LagGuard.thermalStatus,
            powerSave = LagGuard.powerSaveMode
        )
    }

    fun baselineFile(ctx: Context): File = File(ctx.filesDir, "xos_perf_baseline.json")

    fun ensureBaselineSaved(ctx: Context) {
        val f = baselineFile(ctx)
        if (f.exists()) return
        val s = snapshot()
        val j = JSONObject().apply {
            put("capturedAtMs", System.currentTimeMillis())
            put("coldStartMs", s.coldStartMs)
            put("p99Ms", s.p99Ms.toDouble())
            put("avgMs", s.avgMs.toDouble())
            put("jankFrames", s.jankFrames)
            put("rssMb", s.rssMb)
            put("idleFps", s.idleFps)
            put("note", "Captured on device during active instrumentation")
        }
        runCatching { f.writeText(j.toString(2)) }
    }

    fun readBaselineText(ctx: Context): String {
        val f = baselineFile(ctx)
        if (!f.exists()) return "Baseline not captured yet"
        return runCatching {
            val j = JSONObject(f.readText())
            "p99=${"%.2f".format(j.optDouble("p99Ms", 0.0))}ms • " +
                "cold=${j.optLong("coldStartMs", 0L)}ms • " +
                "RSS=${j.optInt("rssMb", 0)}MB • " +
                "idleFPS=${j.optInt("idleFps", 0)}"
        }.getOrDefault("Unavailable")
    }
}

data class BugSweepReport(
    val strictModeActive: Boolean,
    val leakSuspects: Int,
    val anrCount: Int,
    val sessionsTracked: Int,
    val crashesInLast20: Int,
    val notes: List<String>
)

object XosBugSweep {
    private const val SESSIONS_FILE = "xos_crash_sessions.json"
    private const val ANR_FILE = "xos_anr_watchdog.log"

    private val refQueue = ReferenceQueue<Any>()
    private val trackedRefs = CopyOnWriteArrayList<Pair<String, WeakReference<Any>>>()
    private val anrCount = AtomicInteger(0)
    private var watchdogStarted = false
    private var crashHandlerInstalled = false

    fun install(ctx: Context) {
        if (BuildConfig.DEBUG) {
            runCatching {
                StrictMode.setThreadPolicy(
                    StrictMode.ThreadPolicy.Builder()
                        .detectNetwork()
                        .detectCustomSlowCalls()
                        .penaltyLog()
                        .build()
                )
                StrictMode.setVmPolicy(
                    StrictMode.VmPolicy.Builder()
                        .detectLeakedClosableObjects()
                        .detectLeakedSqlLiteObjects()
                        .detectActivityLeaks()
                        .penaltyLog()
                        .build()
                )
            }
        }
        installCrashSessions(ctx)
        startAnrWatchdog(ctx)
    }

    fun trackForLeaks(tag: String, obj: Any) {
        trackedRefs.add(tag to WeakReference(obj, refQueue))
        if (trackedRefs.size > 64) {
            trackedRefs.removeAll { it.second.get() == null }
        }
    }

    fun countRetainedLeaks(): Int {
        while (refQueue.poll() != null) { /* drain cleared refs */ }
        trackedRefs.removeAll { it.second.get() == null }
        return trackedRefs.count { it.second.get() != null }
    }

    private fun startAnrWatchdog(ctx: Context) {
        if (watchdogStarted) return
        watchdogStarted = true
        val mainHandler = Handler(Looper.getMainLooper())
        val logFile = File(ctx.filesDir, ANR_FILE)
        val t = Thread {
            while (!Thread.currentThread().isInterrupted) {
                var ack = false
                mainHandler.post { ack = true }
                try {
                    Thread.sleep(2500L)
                } catch (_: InterruptedException) {
                    break
                }
                if (!ack) {
                    anrCount.incrementAndGet()
                    val trace = Looper.getMainLooper().thread.stackTrace
                        .take(16)
                        .joinToString("\n") { "  at $it" }
                    runCatching {
                        logFile.appendText("ANR stall @${System.currentTimeMillis()} screen=${XosFrameMetricsTracker.activeScreenTag}\n$trace\n")
                    }
                }
            }
        }.apply {
            name = "XosAnrWatchdog"
            isDaemon = true
            start()
        }
        // Keep thread reference reachable via JVM daemon thread registry
        if (!t.isAlive) watchdogStarted = false
    }

    private fun installCrashSessions(ctx: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val file = File(ctx.filesDir, SESSIONS_FILE)
        val arr = runCatching {
            if (file.exists()) JSONArray(file.readText()) else JSONArray()
        }.getOrDefault(JSONArray())
        val sessionId = System.currentTimeMillis()
        arr.put(JSONObject().apply {
            put("ts", sessionId)
            put("crashed", false)
            put("cause", "")
        })
        while (arr.length() > 20) arr.remove(0)
        runCatching { file.writeText(arr.toString()) }

        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val cur = if (file.exists()) JSONArray(file.readText()) else JSONArray()
                if (cur.length() > 0) {
                    val last = cur.getJSONObject(cur.length() - 1)
                    last.put("crashed", true)
                    last.put("cause", "${thread.name}: ${throwable.javaClass.simpleName}: ${throwable.message}".take(240))
                }
                while (cur.length() > 20) cur.remove(0)
                file.writeText(cur.toString())
            }
            prev?.uncaughtException(thread, throwable)
        }
    }

    fun auditReport(ctx: Context): BugSweepReport {
        val file = File(ctx.filesDir, SESSIONS_FILE)
        val arr = runCatching {
            if (file.exists()) JSONArray(file.readText()) else JSONArray()
        }.getOrDefault(JSONArray())
        var crashCount = 0
        val notes = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            if (obj.optBoolean("crashed", false)) {
                crashCount++
                notes.add("Crash: ${obj.optString("cause")}")
            }
        }
        val anrFile = File(ctx.filesDir, ANR_FILE)
        val loggedAnrs = if (anrFile.exists()) {
            anrFile.readLines().count { it.startsWith("ANR stall") }
        } else 0
        val retained = countRetainedLeaks()
        return BugSweepReport(
            strictModeActive = BuildConfig.DEBUG,
            leakSuspects = retained,
            anrCount = max(anrCount.get(), loggedAnrs),
            sessionsTracked = arr.length(),
            crashesInLast20 = crashCount,
            notes = notes.takeLast(5)
        )
    }
}
