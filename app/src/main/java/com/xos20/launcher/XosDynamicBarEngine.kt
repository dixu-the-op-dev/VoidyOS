package com.xos20.launcher

import android.app.DownloadManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Collections

enum class BarKind {
    CALL, RECORDING, NAVIGATION, TIMER, MEDIA, JOY_CONNECT, DOWNLOAD, SYSTEM, JARVIS, ALERT
}

enum class DynamicBarMode {
    HIDDEN, PEEK, DECK, EXPANDED
}

enum class DynamicBarLifecycleState {
    IDLE,
    TEMPORARY_NOTIFICATION,
    PERSISTENT_ACTIVITY,
    EXPANDED,
    DISMISSED,
    RETURNING_TO_IDLE
}

enum class DynamicBarRoute {
    SYSTEM_OVERLAY,
    ACCESSIBILITY_OVERLAY,
    IN_LAUNCHER
}

data class BarCard(
    val id: String,
    val sourceKey: String,
    val kind: BarKind,
    val priority: Int,
    val title: String,
    val subtitle: String,
    val appPkg: String = "",
    val isLive: Boolean = true,
    val isPassiveEvent: Boolean = false,
    val isPersistentActivity: Boolean = false,
    val progress: Float? = null,
    val chronometerBaseMs: Long = 0L,
    val countDown: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val artwork: Bitmap? = null,
    val accentColor: Color = Color(0xFF38BDF8),
    val primaryActionLabel: String? = null,
    val onPrimaryAction: (() -> Unit)? = null,
    val secondaryActionLabel: String? = null,
    val onSecondaryAction: (() -> Unit)? = null,
    val nextAction: (() -> Unit)? = null,
    val prevAction: (() -> Unit)? = null,
    val onSeek: ((Long) -> Unit)? = null,
    val requiresHoldCancel: Boolean = false,
    val onCancel: () -> Unit = {},
    val onOpen: (() -> Unit)? = null,
    val presentation: BarActivityPresentation = BarActivityPresentation.COMPACT_PILL
)

interface TaskSource {
    val key: String
    val label: String
    val priority: Int
    val enabledByDefault: Boolean get() = true
    fun cards(): Flow<List<BarCard>>
}

object DynamicBarPrefs {
    private const val PREFS = "xos_dynamic_bar"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val version = MutableStateFlow(0)

    fun isEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("enabled", true)
    fun setEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("enabled", v).apply()
        version.value++
    }

    fun cutoutRevealEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("cutout_reveal", true)
    fun setCutoutRevealEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("cutout_reveal", v).apply()
        version.value++
    }

    fun idleDotEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("idle_dot", false)
    fun setIdleDotEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("idle_dot", v).apply()
        version.value++
    }

    fun alwaysShowEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("always_show_pill", false)
    fun setAlwaysShowEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("always_show_pill", v).apply()
        version.value++
    }

    fun activePeekMs(ctx: Context): Long = sp(ctx).getLong("peek_active_ms", 3500L).coerceIn(1500L, 8000L)
    fun setActivePeekMs(ctx: Context, ms: Long) {
        sp(ctx).edit().putLong("peek_active_ms", ms.coerceIn(1500L, 8000L)).apply()
        version.value++
    }

    fun passivePeekMs(ctx: Context): Long = sp(ctx).getLong("peek_passive_ms", 2500L).coerceIn(1000L, 6000L)
    fun setPassivePeekMs(ctx: Context, ms: Long) {
        sp(ctx).edit().putLong("peek_passive_ms", ms.coerceIn(1000L, 6000L)).apply()
        version.value++
    }

    fun deckAutoCollapseMs(ctx: Context): Long = sp(ctx).getLong("deck_collapse_ms", 4000L).coerceIn(2000L, 10000L)
    fun setDeckAutoCollapseMs(ctx: Context, ms: Long) {
        sp(ctx).edit().putLong("deck_collapse_ms", ms.coerceIn(2000L, 10000L)).apply()
        version.value++
    }

    fun overlayMode(ctx: Context): Int = sp(ctx).getInt("overlay_mode", 0) // 0=System Overlay when permitted, 1=Launcher Only
    fun setOverlayMode(ctx: Context, m: Int) {
        sp(ctx).edit().putInt("overlay_mode", m.coerceIn(0, 1)).apply()
        version.value++
    }

    fun isSourceEnabled(ctx: Context, sourceKey: String, defaultVal: Boolean = true): Boolean =
        sp(ctx).getBoolean("src_$sourceKey", defaultVal)

    fun setSourceEnabled(ctx: Context, sourceKey: String, v: Boolean) {
        sp(ctx).edit().putBoolean("src_$sourceKey", v).apply()
        version.value++
    }

    fun excludedApps(ctx: Context): Set<String> =
        sp(ctx).getStringSet("excluded_apps", emptySet())?.toSet() ?: emptySet()

    fun toggleExcludedApp(ctx: Context, pkg: String) {
        val cur = excludedApps(ctx).toMutableSet()
        if (!cur.add(pkg)) cur.remove(pkg)
        sp(ctx).edit().putStringSet("excluded_apps", cur).apply()
        version.value++
    }

    fun globalEdgeSwipeEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("global_edge_swipe", true)
    fun setGlobalEdgeSwipeEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("global_edge_swipe", v).apply()
        version.value++
    }

    fun floatingJarvisOrbEnabled(ctx: Context): Boolean = sp(ctx).getBoolean("floating_jarvis_orb", false)
    fun setFloatingJarvisOrbEnabled(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("floating_jarvis_orb", v).apply()
        version.value++
    }
}

/**
 * Shared in-process state bridges for built-in Timer, Joy Connect, Jarvis jobs, and foreground app tracking.
 */
object DynamicBarLiveSignals {
    data class TimerState(
        val running: Boolean = false,
        val paused: Boolean = false,
        val isCountdown: Boolean = false,
        val remainingMs: Long = 0L,
        val elapsedMs: Long = 0L,
        val updatedAtMs: Long = 0L
    )

    data class VoiceRecordingState(
        val active: Boolean = false,
        val label: String = "Voice Memo",
        val elapsedSec: Int = 0,
        val isRealMic: Boolean = true,
        val onStop: (() -> Unit)? = null
    )

    val timer = MutableStateFlow(TimerState())
    val voiceRecording = MutableStateFlow(VoiceRecordingState())
    val joyConnectDevice = MutableStateFlow<String?>(null)
    val jarvisBusyLabel = MutableStateFlow<String?>(null)
    val systemTransientCard = MutableStateFlow<BarCard?>(null)
    val foregroundPackage = MutableStateFlow("")
    val suppressedCardIds = MutableStateFlow<Set<String>>(emptySet())

    @Volatile
    private var jarvisCancelCallback: (() -> Unit)? = null

    @Volatile
    private var jarvisOpenCallback: (() -> Unit)? = null

    fun setJarvisCancelHandler(handler: () -> Unit) {
        jarvisCancelCallback = handler
    }

    fun clearJarvisCancelHandler(handler: () -> Unit) {
        if (jarvisCancelCallback === handler) jarvisCancelCallback = null
    }

    fun setJarvisOpenHandler(handler: () -> Unit) {
        jarvisOpenCallback = handler
    }

    fun clearJarvisOpenHandler(handler: () -> Unit) {
        if (jarvisOpenCallback === handler) jarvisOpenCallback = null
    }

    fun openJarvis(): Boolean {
        val cb = jarvisOpenCallback ?: return false
        cb.invoke()
        return true
    }

    fun cancelJarvisJob() {
        jarvisBusyLabel.value = null
        jarvisCancelCallback?.invoke()
    }

    fun suppress(id: String) {
        suppressedCardIds.value = suppressedCardIds.value + id
    }

    fun unsuppress(id: String) {
        suppressedCardIds.value = suppressedCardIds.value - id
    }

    fun startStopwatch() {
        timer.value = TimerState(
            running = true,
            paused = false,
            isCountdown = false,
            elapsedMs = 0L,
            updatedAtMs = System.currentTimeMillis()
        )
        unsuppress("builtin_timer")
    }

    fun startCountdown(durationMs: Long) {
        timer.value = TimerState(
            running = true,
            paused = false,
            isCountdown = true,
            remainingMs = durationMs.coerceAtLeast(1000L),
            updatedAtMs = System.currentTimeMillis()
        )
        unsuppress("builtin_timer")
    }

    fun toggleTimerPause() {
        val t = timer.value
        if (!t.running && !t.paused) return
        val now = System.currentTimeMillis()
        val delta = if (t.running) (now - t.updatedAtMs).coerceAtLeast(0L) else 0L
        if (t.running) {
            timer.value = if (t.isCountdown) {
                t.copy(running = false, paused = true, remainingMs = (t.remainingMs - delta).coerceAtLeast(0L), updatedAtMs = now)
            } else {
                t.copy(running = false, paused = true, elapsedMs = t.elapsedMs + delta, updatedAtMs = now)
            }
        } else {
            timer.value = t.copy(running = true, paused = false, updatedAtMs = now)
        }
    }

    fun addOneMinuteToTimer() {
        val t = timer.value
        val now = System.currentTimeMillis()
        if (t.isCountdown) {
            timer.value = t.copy(remainingMs = t.remainingMs + 60_000L, updatedAtMs = now)
        } else {
            timer.value = t.copy(elapsedMs = t.elapsedMs + 60_000L, updatedAtMs = now)
        }
    }

    fun stopTimer() {
        timer.value = TimerState()
    }
}

private class CallTaskSource(private val ctx: Context) : TaskSource {
    override val key = "call"
    override val label = "Ongoing Calls"
    override val priority = 100

    override fun cards(): Flow<List<BarCard>> = NotifStore.items.combine(DynamicBarLiveSignals.suppressedCardIds) { notifs, suppressed ->
        val callNotif = notifs.firstOrNull { n ->
            val p = n.pkg.lowercase()
            n.category == android.app.Notification.CATEGORY_CALL ||
                p.contains("dialer") || p.contains("telecom") || p.contains("incallui")
        }
        val list = mutableListOf<BarCard>()
        if (callNotif != null && "call_${callNotif.key}" !in suppressed) {
            val answerAction = callNotif.actions.firstOrNull {
                it.title.contains("answer", true) || it.title.contains("accept", true)
            }
            val endAction = callNotif.actions.firstOrNull {
                it.title.contains("decline", true) || it.title.contains("hang", true) || it.title.contains("end", true)
            }
            list.add(
                BarCard(
                    id = "call_${callNotif.key}",
                    sourceKey = key,
                    kind = BarKind.CALL,
                    priority = priority,
                    title = callNotif.title.ifBlank { "Active Call" },
                    subtitle = callNotif.text.ifBlank { "In call • Tap to open" },
                    appPkg = callNotif.pkg,
                    isLive = true,
                    isPersistentActivity = true,
                    chronometerBaseMs = if (callNotif.usesChronometer && callNotif.chronometerBase > 0L) callNotif.chronometerBase else callNotif.time,
                    accentColor = Color(0xFF34C759),
                    primaryActionLabel = answerAction?.title ?: "Speaker",
                    onPrimaryAction = {
                        if (answerAction != null) runCatching { answerAction.pi?.send() }
                        else {
                            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
                            am?.let { it.isSpeakerphoneOn = !it.isSpeakerphoneOn }
                        }
                    },
                    requiresHoldCancel = true,
                    onCancel = {
                        var ended = false
                        runCatching { endAction?.pi?.send()?.also { ended = true } }
                        if (!ended) {
                            runCatching {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                    @Suppress("MissingPermission")
                                    (ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.endCall()
                                }
                            }
                        }
                        NotifStore.dismiss(callNotif.key)
                    },
                    onOpen = { runCatching { callNotif.pi?.send() } }
                )
            )
        }
        list
    }.flowOn(Dispatchers.Default)
}

private class RecordingTaskSource : TaskSource {
    override val key = "recording"
    override val label = "Screen & Audio Recording"
    override val priority = 90

    override fun cards(): Flow<List<BarCard>> = combine(
        NotifStore.screenRecording,
        DynamicBarLiveSignals.voiceRecording,
        NotifStore.items,
        DynamicBarLiveSignals.suppressedCardIds
    ) { recActive, voiceRec, notifs, suppressed ->
        val list = mutableListOf<BarCard>()
        val recNotif = notifs.firstOrNull {
            it.pkg != OWN && (it.title.contains("recording", true) || it.text.contains("recording", true))
        }
        if (recActive && "screen_rec_builtin" !in suppressed) {
            list.add(
                BarCard(
                    id = "screen_rec_builtin",
                    sourceKey = key,
                    kind = BarKind.RECORDING,
                    priority = priority,
                    title = "Screen Recording",
                    subtitle = "Capturing display",
                    isLive = true,
                    isPersistentActivity = true,
                    accentColor = Color(0xFFFF3B30),
                    primaryActionLabel = "Stop",
                    onPrimaryAction = { NotifStore.screenRecording.value = false },
                    onCancel = { NotifStore.screenRecording.value = false }
                )
            )
        }
        if (voiceRec.active && "voice_rec_builtin" !in suppressed) {
            val mm = (voiceRec.elapsedSec / 60).coerceAtLeast(0)
            val ss = (voiceRec.elapsedSec % 60).coerceAtLeast(0)
            val timeStr = String.format("%02d:%02d", mm, ss)
            val modeLabel = if (voiceRec.isRealMic) "Mic active" else "Timer active"
            list.add(
                BarCard(
                    id = "voice_rec_builtin",
                    sourceKey = key,
                    kind = BarKind.RECORDING,
                    priority = priority - 1,
                    title = voiceRec.label.ifBlank { "Voice Memo" },
                    subtitle = "$timeStr • $modeLabel",
                    isLive = true,
                    isPersistentActivity = true,
                    accentColor = Color(0xFFFF453A),
                    primaryActionLabel = "Stop",
                    onPrimaryAction = {
                        voiceRec.onStop?.invoke()
                        DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState()
                    },
                    onCancel = {
                        voiceRec.onStop?.invoke()
                        DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState()
                    }
                )
            )
        } else if (!recActive && recNotif != null && "rec_${recNotif.key}" !in suppressed) {
            val stopAct = recNotif.actions.firstOrNull { it.title.contains("stop", true) }
            list.add(
                BarCard(
                    id = "rec_${recNotif.key}",
                    sourceKey = key,
                    kind = BarKind.RECORDING,
                    priority = priority,
                    title = recNotif.title.ifBlank { "Recording Active" },
                    subtitle = recNotif.text.ifBlank { "Active session" },
                    appPkg = recNotif.pkg,
                    isLive = true,
                    isPersistentActivity = true,
                    accentColor = Color(0xFFFF3B30),
                    primaryActionLabel = stopAct?.title ?: "Open",
                    onPrimaryAction = { runCatching { (stopAct?.pi ?: recNotif.pi)?.send() } },
                    onCancel = {
                        runCatching { stopAct?.pi?.send() }
                        NotifStore.dismiss(recNotif.key)
                    },
                    onOpen = { runCatching { recNotif.pi?.send() } }
                )
            )
        }
        list
    }.flowOn(Dispatchers.Default)
}

private class NavigationTaskSource : TaskSource {
    override val key = "navigation"
    override val label = "Turn-by-Turn Navigation"
    override val priority = 80

    override fun cards(): Flow<List<BarCard>> = NotifStore.items.combine(DynamicBarLiveSignals.suppressedCardIds) { notifs, suppressed ->
        notifs.filter { n ->
            n.category == android.app.Notification.CATEGORY_NAVIGATION ||
                (n.ongoing && (n.pkg.contains("maps", true) || n.pkg.contains("waze", true)))
        }.filter { "nav_${it.key}" !in suppressed }.map { n ->
            val exitAct = n.actions.firstOrNull { it.title.contains("exit", true) || it.title.contains("stop", true) }
            BarCard(
                id = "nav_${n.key}",
                sourceKey = key,
                kind = BarKind.NAVIGATION,
                priority = priority,
                title = n.title.ifBlank { "Navigating" },
                subtitle = n.text.ifBlank { n.subText.ifBlank { "Follow route guidance" } },
                appPkg = n.pkg,
                isLive = true,
                isPersistentActivity = true,
                accentColor = Color(0xFF0A84FF),
                primaryActionLabel = "Open Maps",
                onPrimaryAction = { runCatching { n.pi?.send() } },
                onCancel = {
                    runCatching { exitAct?.pi?.send() }
                    NotifStore.dismiss(n.key)
                },
                onOpen = { runCatching { n.pi?.send() } }
            )
        }
    }.flowOn(Dispatchers.Default)
}

private class TimerTaskSource : TaskSource {
    override val key = "timer"
    override val label = "Timers & Alarms"
    override val priority = 70

    override fun cards(): Flow<List<BarCard>> = combine(
        DynamicBarLiveSignals.timer,
        NotifStore.items,
        DynamicBarLiveSignals.suppressedCardIds
    ) { timerState, notifs, suppressed ->
        val list = mutableListOf<BarCard>()
        if ((timerState.running || timerState.paused) && "builtin_timer" !in suppressed) {
            val now = System.currentTimeMillis()
            val curMs = if (timerState.isCountdown) {
                if (timerState.running) (timerState.remainingMs - (now - timerState.updatedAtMs)).coerceAtLeast(0L) else timerState.remainingMs
            } else {
                if (timerState.running) timerState.elapsedMs + (now - timerState.updatedAtMs).coerceAtLeast(0L) else timerState.elapsedMs
            }
            val totalSec = (curMs / 1000L).coerceAtLeast(0L)
            val mm = totalSec / 60L
            val ss = totalSec % 60L
            list.add(
                BarCard(
                    id = "builtin_timer",
                    sourceKey = key,
                    kind = BarKind.TIMER,
                    priority = priority,
                    title = if (timerState.isCountdown) "Timer" else "Stopwatch",
                    subtitle = String.format("%02d:%02d • %s", mm, ss, if (timerState.running) "Running" else "Paused"),
                    isLive = true,
                    isPersistentActivity = true,
                    countDown = timerState.isCountdown,
                    isPlaying = timerState.running,
                    accentColor = Color(0xFFFF9F0A),
                    primaryActionLabel = if (timerState.running) "Pause" else "Resume",
                    onPrimaryAction = { DynamicBarLiveSignals.toggleTimerPause() },
                    secondaryActionLabel = "+1m",
                    onSecondaryAction = { DynamicBarLiveSignals.addOneMinuteToTimer() },
                    onCancel = { DynamicBarLiveSignals.stopTimer() }
                )
            )
        }
        notifs.filter { n ->
            n.category == android.app.Notification.CATEGORY_ALARM ||
                (n.ongoing && (n.pkg.contains("deskclock", true) || n.pkg.contains("clock", true)))
        }.filter { "alarm_${it.key}" !in suppressed }.forEach { n ->
            val pauseOrStop = n.actions.firstOrNull {
                it.title.contains("pause", true) || it.title.contains("stop", true) || it.title.contains("dismiss", true)
            }
            list.add(
                BarCard(
                    id = "alarm_${n.key}",
                    sourceKey = key,
                    kind = BarKind.TIMER,
                    priority = priority - 1,
                    title = n.title.ifBlank { "Clock Timer" },
                    subtitle = n.text.ifBlank { "Active countdown" },
                    appPkg = n.pkg,
                    isLive = true,
                    accentColor = Color(0xFFFF9F0A),
                    primaryActionLabel = pauseOrStop?.title ?: "Open Clock",
                    onPrimaryAction = { runCatching { (pauseOrStop?.pi ?: n.pi)?.send() } },
                    onCancel = {
                        runCatching { pauseOrStop?.pi?.send() }
                        NotifStore.dismiss(n.key)
                    },
                    onOpen = { runCatching { n.pi?.send() } }
                )
            )
        }
        list
    }.flowOn(Dispatchers.Default)
}

private class MediaTaskSource(private val ctx: Context) : TaskSource {
    override val key = "media"
    override val label = "Media Playback"
    override val priority = 60

    override fun cards(): Flow<List<BarCard>> = callbackFlow {
        val msm = runCatching { ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager }.getOrNull()
        val comp = ComponentName(ctx, XosNotificationService::class.java)
        var lastSnapshot: List<BarCard>? = null
        var trackedController: MediaController? = null
        var progressTickerJob: Job? = null

        fun buildCardsSnapshot(): Pair<List<BarCard>, Boolean> {
            val cards = mutableListOf<BarCard>()
            val suppressed = DynamicBarLiveSignals.suppressedCardIds.value
            val controllers = if (NotifStore.enabled.value && msm != null) {
                runCatching { msm.getActiveSessions(comp) }.getOrDefault(emptyList())
            } else emptyList()

            val activeController: MediaController? = controllers.firstOrNull {
                val st = it.playbackState?.state
                st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
            } ?: controllers.firstOrNull()

            var needsProgressTick = false
            if (activeController != null) {
                val meta = activeController.metadata
                val st = activeController.playbackState
                val playing = st?.state == PlaybackState.STATE_PLAYING
                val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().ifBlank { "Now Playing" }
                val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
                    .ifBlank { meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty() }
                val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                val pos = st?.position ?: 0L
                needsProgressTick = playing && duration > 0L
                val id = "media_${activeController.packageName}"
                if (id !in suppressed) {
                    cards.add(
                        BarCard(
                            id = id,
                            sourceKey = key,
                            kind = BarKind.MEDIA,
                            priority = priority,
                            title = title,
                            subtitle = artist.ifBlank { activeController.packageName.substringAfterLast('.') },
                            appPkg = activeController.packageName,
                            isLive = playing,
                            isPassiveEvent = !playing,
                            isPersistentActivity = playing,
                            isPlaying = playing,
                            positionMs = pos,
                            durationMs = duration,
                            progress = if (duration > 0L) (pos.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else null,
                            artwork = art,
                            accentColor = Color(0xFFFA233B),
                            primaryActionLabel = if (playing) "Pause" else "Play",
                            onPrimaryAction = {
                                runCatching {
                                    if (playing) activeController.transportControls.pause()
                                    else activeController.transportControls.play()
                                }
                            },
                            nextAction = { runCatching { activeController.transportControls.skipToNext() } },
                            prevAction = { runCatching { activeController.transportControls.skipToPrevious() } },
                            onSeek = { targetMs -> runCatching { activeController.transportControls.seekTo(targetMs) } },
                            onCancel = {
                                runCatching { activeController.transportControls.stop() }
                                NotifStore.items.value.firstOrNull { it.transport && it.pkg == activeController.packageName }?.let {
                                    NotifStore.dismiss(it.key)
                                }
                                DynamicBarLiveSignals.suppress(id)
                            },
                            onOpen = {
                                runCatching {
                                    activeController.sessionActivity?.send() ?: ctx.packageManager
                                        .getLaunchIntentForPackage(activeController.packageName)
                                        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        ?.let { ctx.startActivity(it) }
                                }
                            }
                        )
                    )
                }
            } else {
                val tNotif = NotifStore.items.value.firstOrNull { it.transport }
                if (tNotif != null && "media_notif_${tNotif.key}" !in suppressed) {
                    val playPause = tNotif.actions.firstOrNull {
                        it.title.contains("pause", true) || it.title.contains("play", true)
                    }
                    val nextAct = tNotif.actions.firstOrNull { it.title.contains("next", true) }
                    val prevAct = tNotif.actions.firstOrNull { it.title.contains("prev", true) }
                    cards.add(
                        BarCard(
                            id = "media_notif_${tNotif.key}",
                            sourceKey = key,
                            kind = BarKind.MEDIA,
                            priority = priority,
                            title = tNotif.title.ifBlank { "Now Playing" },
                            subtitle = tNotif.text.ifBlank { "Media session" },
                            appPkg = tNotif.pkg,
                            isLive = true,
                            isPersistentActivity = true,
                            isPlaying = true,
                            artwork = tNotif.albumArt,
                            accentColor = Color(0xFFFA233B),
                            primaryActionLabel = playPause?.title ?: "Open",
                            onPrimaryAction = { runCatching { (playPause?.pi ?: tNotif.pi)?.send() } },
                            nextAction = { runCatching { nextAct?.pi?.send() } },
                            prevAction = { runCatching { prevAct?.pi?.send() } },
                            onCancel = { NotifStore.dismiss(tNotif.key) },
                            onOpen = { runCatching { tNotif.pi?.send() } }
                        )
                    )
                }
            }
            return cards to needsProgressTick
        }

        val controllerCallback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) = refreshAndEmit()
            override fun onMetadataChanged(metadata: MediaMetadata?) = refreshAndEmit()
            override fun onSessionDestroyed() = refreshAndEmit()

            fun refreshAndEmit() {
                val (cards, needsTick) = buildCardsSnapshot()
                if (cards != lastSnapshot) {
                    lastSnapshot = cards
                    trySend(cards)
                }
                if (needsTick && progressTickerJob?.isActive != true) {
                    progressTickerJob = launch(Dispatchers.Default) {
                        while (isActive) {
                            delay(1000L)
                            val (tickCards, stillPlaying) = buildCardsSnapshot()
                            if (tickCards != lastSnapshot) {
                                lastSnapshot = tickCards
                                trySend(tickCards)
                            }
                            if (!stillPlaying) break
                        }
                    }
                } else if (!needsTick) {
                    progressTickerJob?.cancel()
                    progressTickerJob = null
                }
            }
        }

        fun rebindControllerCallback(controllers: List<MediaController>?) {
            val nextCtrl = controllers?.firstOrNull {
                val st = it.playbackState?.state
                st == PlaybackState.STATE_PLAYING || st == PlaybackState.STATE_PAUSED || st == PlaybackState.STATE_BUFFERING
            } ?: controllers?.firstOrNull()
            if (trackedController?.sessionToken != nextCtrl?.sessionToken) {
                runCatching { trackedController?.unregisterCallback(controllerCallback) }
                trackedController = nextCtrl
                runCatching { trackedController?.registerCallback(controllerCallback) }
            }
        }

        val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            rebindControllerCallback(controllers)
            controllerCallback.refreshAndEmit()
        }

        if (msm != null) {
            runCatching {
                msm.addOnActiveSessionsChangedListener(sessionsListener, comp)
                rebindControllerCallback(msm.getActiveSessions(comp))
            }
        }

        val stateWatcher = launch(Dispatchers.Default) {
            combine(
                NotifStore.items,
                NotifStore.enabled,
                DynamicBarLiveSignals.suppressedCardIds
            ) { _, _, _ -> Unit }.collect {
                controllerCallback.refreshAndEmit()
            }
        }

        controllerCallback.refreshAndEmit()

        awaitClose {
            progressTickerJob?.cancel()
            stateWatcher.cancel()
            runCatching { trackedController?.unregisterCallback(controllerCallback) }
            if (msm != null) {
                runCatching { msm.removeOnActiveSessionsChangedListener(sessionsListener) }
            }
        }
    }.flowOn(Dispatchers.Default)
}

private class JoyConnectTaskSource : TaskSource {
    override val key = "joy_connect"
    override val label = "Joy Connect & Sharing"
    override val priority = 50

    override fun cards(): Flow<List<BarCard>> = combine(
        DynamicBarLiveSignals.joyConnectDevice,
        NotifStore.items,
        DynamicBarLiveSignals.suppressedCardIds
    ) { joyDevice, notifs, suppressed ->
        val list = mutableListOf<BarCard>()
        if (!joyDevice.isNullOrBlank() && "joy_live" !in suppressed) {
            list.add(
                BarCard(
                    id = "joy_live",
                    sourceKey = key,
                    kind = BarKind.JOY_CONNECT,
                    priority = priority,
                    title = "Joy Connect",
                    subtitle = joyDevice,
                    isLive = true,
                    accentColor = Color(0xFF00E5FF),
                    onCancel = { DynamicBarLiveSignals.joyConnectDevice.value = null }
                )
            )
        }
        notifs.firstOrNull {
            it.pkg.contains("nearby", true) || it.title.contains("Quick Share", true) || it.title.contains("Joy Connect", true)
        }?.takeIf { "joy_${it.key}" !in suppressed }?.let { n ->
            list.add(
                BarCard(
                    id = "joy_${n.key}",
                    sourceKey = key,
                    kind = BarKind.JOY_CONNECT,
                    priority = priority,
                    title = n.title.ifBlank { "Device Link" },
                    subtitle = n.text.ifBlank { "Transfer active" },
                    appPkg = n.pkg,
                    isLive = true,
                    progress = if (n.progressMax > 0) (n.progress.toFloat() / n.progressMax).coerceIn(0f, 1f) else null,
                    accentColor = Color(0xFF00E5FF),
                    onCancel = { NotifStore.dismiss(n.key) },
                    onOpen = { runCatching { n.pi?.send() } }
                )
            )
        }
        list
    }.flowOn(Dispatchers.Default)
}

private class DownloadTaskSource(private val ctx: Context) : TaskSource {
    override val key = "downloads"
    override val label = "Downloads & Progress"
    override val priority = 40

    override fun cards(): Flow<List<BarCard>> = NotifStore.items.combine(DynamicBarLiveSignals.suppressedCardIds) { notifs, suppressed ->
        val list = mutableListOf<BarCard>()
        notifs.filter {
            it.category == android.app.Notification.CATEGORY_PROGRESS || it.progressMax > 0
        }.filter { "dl_${it.key}" !in suppressed }.forEach { n ->
            val frac = if (n.progressMax > 0) (n.progress.toFloat() / n.progressMax).coerceIn(0f, 1f) else null
            val cancelAct = n.actions.firstOrNull { it.title.contains("cancel", true) }
            list.add(
                BarCard(
                    id = "dl_${n.key}",
                    sourceKey = key,
                    kind = BarKind.DOWNLOAD,
                    priority = priority,
                    title = n.title.ifBlank { "Downloading" },
                    subtitle = if (frac != null) "${(frac * 100).toInt()}% • ${n.text}" else n.text.ifBlank { "In progress" },
                    appPkg = n.pkg,
                    isLive = true,
                    progress = frac,
                    accentColor = Color(0xFF38BDF8),
                    primaryActionLabel = "Open",
                    onPrimaryAction = { runCatching { n.pi?.send() } },
                    onCancel = {
                        runCatching { cancelAct?.pi?.send() }
                        NotifStore.dismiss(n.key)
                    },
                    onOpen = { runCatching { n.pi?.send() } }
                )
            )
        }
        // Also query DownloadManager for active downloads belonging to launcher/system when visible
        runCatching {
            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return@runCatching
            val q = DownloadManager.Query().setFilterByStatus(DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PENDING)
            dm.query(q)?.use { c ->
                while (c.moveToNext()) {
                    val dlId = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID))
                    val cardId = "dm_$dlId"
                    if (cardId in suppressed || list.any { it.id == cardId }) continue
                    val title = c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)) ?: "Download #$dlId"
                    val soFar = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val frac = if (total > 0L) (soFar.toFloat() / total).coerceIn(0f, 1f) else null
                    list.add(
                        BarCard(
                            id = cardId,
                            sourceKey = key,
                            kind = BarKind.DOWNLOAD,
                            priority = priority,
                            title = title,
                            subtitle = if (frac != null) "${(frac * 100).toInt()}% downloaded" else "Downloading…",
                            isLive = true,
                            progress = frac,
                            accentColor = Color(0xFF38BDF8),
                            onCancel = {
                                runCatching { dm.remove(dlId) }
                                DynamicBarLiveSignals.suppress(cardId)
                            }
                        )
                    )
                }
            }
        }
        list
    }.flowOn(Dispatchers.IO)
}

private class SystemHardwareTaskSource(private val ctx: Context) : TaskSource {
    override val key = "system"
    override val label = "Battery, Bluetooth & System"
    override val priority = 30

    override fun cards(): Flow<List<BarCard>> = combine(
        DynamicBarLiveSignals.systemTransientCard,
        NotifStore.items,
        DynamicBarLiveSignals.suppressedCardIds
    ) { transient, notifs, suppressed ->
        val list = mutableListOf<BarCard>()
        if (transient != null && transient.id !in suppressed) {
            list.add(transient)
        }
        val sysNotif = notifs.firstOrNull { n ->
            !n.transport &&
                n.category != android.app.Notification.CATEGORY_CALL &&
                n.category != android.app.Notification.CATEGORY_NAVIGATION &&
                n.category != android.app.Notification.CATEGORY_ALARM &&
                n.category != android.app.Notification.CATEGORY_PROGRESS &&
                (n.title.isNotBlank() || n.text.isNotBlank()) &&
                "notif_${n.key}" !in suppressed
        }
        if (sysNotif != null) {
            list.add(
                BarCard(
                    id = "notif_${sysNotif.key}",
                    sourceKey = key,
                    kind = BarKind.ALERT,
                    priority = priority - 5,
                    title = sysNotif.title.ifBlank { sysNotif.pkg.substringAfterLast('.') },
                    subtitle = sysNotif.text.ifBlank { "New notification" },
                    appPkg = sysNotif.pkg,
                    isLive = false,
                    isPassiveEvent = true,
                    accentColor = Color(0xFF00E5FF),
                    onCancel = { NotifStore.dismiss(sysNotif.key) },
                    onOpen = { runCatching { sysNotif.pi?.send() } }
                )
            )
        }
        list
    }.flowOn(Dispatchers.Default)
}

private class JarvisJobTaskSource : TaskSource {
    override val key = "jarvis"
    override val label = "Jarvis Tasks"
    override val priority = 65

    override fun cards(): Flow<List<BarCard>> = combine(
        DynamicBarLiveSignals.jarvisBusyLabel,
        DynamicBarLiveSignals.suppressedCardIds
    ) { label, suppressed ->
        if (!label.isNullOrBlank() && "jarvis_task" !in suppressed) {
            listOf(
                BarCard(
                    id = "jarvis_task",
                    sourceKey = key,
                    kind = BarKind.JARVIS,
                    priority = priority,
                    title = "J.A.R.V.I.S.",
                    subtitle = label,
                    isLive = true,
                    isPersistentActivity = true,
                    accentColor = Color(0xFF818CF8),
                    onOpen = { DynamicBarLiveSignals.openJarvis() },
                    onCancel = { DynamicBarLiveSignals.cancelJarvisJob() }
                )
            )
        } else emptyList()
    }.flowOn(Dispatchers.Default)
}

private class TorchTaskSource(private val ctx: Context) : TaskSource {
    override val key = "system"
    override val label = "Flashlight Active"
    override val priority = 72

    override fun cards(): Flow<List<BarCard>> = Torch.stateFlow.map { torchOn ->
        if (torchOn) {
            listOf(
                BarCard(
                    id = "torch_on",
                    sourceKey = key,
                    kind = BarKind.SYSTEM,
                    priority = priority,
                    title = "Flashlight On",
                    subtitle = "Tap Turn Off to extinguish torch",
                    isLive = true,
                    isPersistentActivity = true,
                    accentColor = Color(0xFFFFB300),
                    primaryActionLabel = "Turn Off",
                    onPrimaryAction = { Torch.turnOff(ctx) },
                    onCancel = { Torch.turnOff(ctx) }
                )
            )
        } else {
            emptyList()
        }
    }.flowOn(Dispatchers.Default)
}

private class ChargingTaskSource(private val ctx: Context) : TaskSource {
    override val key = "system"
    override val label = "Charging Status"
    override val priority = 55

    override fun cards(): Flow<List<BarCard>> = combine(
        XosChargingController.liveTelemetry,
        DynamicBarLiveSignals.suppressedCardIds
    ) { tel, suppressed ->
        if (tel.isCharging && "charging_live" !in suppressed) {
            val modeText = if (tel.isFull) "Battery Full" else "${tel.chargeModeBadge} • ${tel.percent}%"
            val eta = tel.estimatedMinutesToFull
            val subText = if (eta != null && !tel.isFull) {
                "${"%.1f".format(tel.watts)}W • ~${eta}m to full"
            } else {
                "${tel.plugType.name} • ${"%.2f".format(tel.voltageMv / 1000f)}V"
            }
            listOf(
                BarCard(
                    id = "charging_live",
                    sourceKey = key,
                    kind = BarKind.SYSTEM,
                    priority = priority,
                    title = modeText,
                    subtitle = subText,
                    isLive = true,
                    isPersistentActivity = !tel.isFull,
                    isPassiveEvent = tel.isFull,
                    progress = (tel.percent / 100f).coerceIn(0f, 1f),
                    accentColor = Color(0xFF34C759),
                    onCancel = { DynamicBarLiveSignals.suppress("charging_live") }
                )
            )
        } else {
            emptyList()
        }
    }.flowOn(Dispatchers.Default)
}

private class GameModeTaskSource : TaskSource {
    override val key = "system"
    override val label = "Game Mode Boost"
    override val priority = 78

    override fun cards(): Flow<List<BarCard>> = combine(
        GameModeController.activeGamePkg,
        GameModeController.activeGameLabel,
        GameModeController.bannerUntilMs,
        DynamicBarLiveSignals.suppressedCardIds
    ) { pkg, label, untilMs, suppressed ->
        val now = System.currentTimeMillis()
        if (!pkg.isNullOrBlank() && !label.isNullOrBlank() && now < untilMs && "game_mode_$pkg" !in suppressed) {
            listOf(
                BarCard(
                    id = "game_mode_$pkg",
                    sourceKey = key,
                    kind = BarKind.SYSTEM,
                    priority = priority,
                    title = "Game Boost Active",
                    subtitle = "$label • Performance locked",
                    appPkg = pkg,
                    isLive = true,
                    isPassiveEvent = true,
                    accentColor = Color(0xFF38BDF8),
                    onCancel = { DynamicBarLiveSignals.suppress("game_mode_$pkg") }
                )
            )
        } else {
            emptyList()
        }
    }.flowOn(Dispatchers.Default)
}

data class DynamicBarState(
    val cards: List<BarCard> = emptyList(),
    val mode: DynamicBarMode = DynamicBarMode.HIDDEN,
    val pinnedCardId: String? = null,
    val frontIndex: Int = 0,
    val imeVisible: Boolean = false
) {
    val activeCard: BarCard?
        get() = if (cards.isEmpty()) null else cards[frontIndex.coerceIn(0, cards.lastIndex)]
}

/**
 * Single source of truth for Dynamic Bar across both WindowManager Overlay, Accessibility Overlay,
 * and In-Launcher DynamicBarHost.
 */
data class DynamicBarDiagnostics(
    val sourceCardCounts: Map<String, Int> = emptyMap(),
    val totalLiveCards: Int = 0,
    val lastEventTimestampMs: Long = 0L,
    val lastMergedReason: String = "Idle"
)

internal fun isLauncherDynamicBarAllowed(
    isDeviceLocked: Boolean,
    isBarEditing: Boolean,
    isPanelVisible: Boolean,
    isHomeScreen: Boolean,
    isHomeEditOrSelection: Boolean,
    isDrawerOrDragging: Boolean,
    hasMenuOrDialogOrOverlay: Boolean,
    isImeVisible: Boolean,
    isBarStudioOpen: Boolean = false
): Boolean {
    if (isDeviceLocked) return false
    if (isBarStudioOpen) return true
    if (isImeVisible && !isBarEditing) return false
    if (isBarEditing) return true
    if (isPanelVisible) return true
    if (!isHomeScreen) return false
    if (isDrawerOrDragging) return false
    if (isHomeEditOrSelection) return false
    if (hasMenuOrDialogOrOverlay) return false
    return true
}

internal fun resolveDynamicBarLifecycleState(
    barState: DynamicBarState,
    wasVisible: Boolean,
    dismissedAction: Boolean
): DynamicBarLifecycleState {
    if (barState.imeVisible || barState.cards.isEmpty() || barState.mode == DynamicBarMode.HIDDEN) {
        return when {
            dismissedAction -> DynamicBarLifecycleState.DISMISSED
            wasVisible -> DynamicBarLifecycleState.RETURNING_TO_IDLE
            else -> DynamicBarLifecycleState.IDLE
        }
    }
    if (barState.mode == DynamicBarMode.EXPANDED || barState.mode == DynamicBarMode.DECK) {
        return DynamicBarLifecycleState.EXPANDED
    }
    val active = barState.activeCard
    return if (active != null && (active.isPersistentActivity || !active.isPassiveEvent)) {
        DynamicBarLifecycleState.PERSISTENT_ACTIVITY
    } else {
        DynamicBarLifecycleState.TEMPORARY_NOTIFICATION
    }
}

data class BarWindowRuntimeInfo(
    val attached: Boolean = false,
    val route: DynamicBarRoute = DynamicBarRoute.IN_LAUNCHER,
    val windowLeftPx: Int = 0,
    val windowTopPx: Int = 0,
    val windowWidthPx: Int = 0,
    val windowHeightPx: Int = 0,
    val measuredBarWidthPx: Int = 0,
    val measuredBarHeightPx: Int = 0,
    val screenWidthPx: Int = 0,
    val screenHeightPx: Int = 0,
    val cutoutCenterPx: Int? = null,
    val cutoutBottomPx: Int = 0,
    val cutoutRectValid: Boolean = true,
    val touchFlagsValid: Boolean = true,
    val recalcCount: Int = 0
)

object DynamicBarController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(DynamicBarState())
    val state: StateFlow<DynamicBarState> = _state.asStateFlow()

    private val _lifecycleState = MutableStateFlow(DynamicBarLifecycleState.IDLE)
    val lifecycleState: StateFlow<DynamicBarLifecycleState> = _lifecycleState.asStateFlow()

    private val _diagnostics = MutableStateFlow(DynamicBarDiagnostics())
    val diagnostics: StateFlow<DynamicBarDiagnostics> = _diagnostics.asStateFlow()

    val launcherSuppressBar = MutableStateFlow(false)
    val launcherIsForeground = MutableStateFlow(true)
    val serviceRunning = MutableStateFlow(false)
    val windowAttached = MutableStateFlow(false)
    val attachedWindowRoute = MutableStateFlow(DynamicBarRoute.IN_LAUNCHER)
    val barWindowRuntimeInfo = MutableStateFlow(BarWindowRuntimeInfo())
    val studioPreviewActive = MutableStateFlow(false)
    val completionPulseSeq = MutableStateFlow(0L)

    private var started = false
    private var autoHideJob: Job? = null
    private var transientExpireJob: Job? = null
    private var lifecycleTransitionJob: Job? = null
    private var appContext: Context? = null
    private var lastCardIds: List<String> = emptyList()
    private val orderedCardIdList: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private var systemReceiver: BroadcastReceiver? = null

    val allSourceMetadata: List<Pair<String, String>> = listOf(
        "call" to "Ongoing Calls",
        "recording" to "Screen & Audio Recording",
        "navigation" to "Turn-by-Turn Navigation",
        "timer" to "Timers, Stopwatch & Alarms",
        "jarvis" to "Jarvis AI Jobs",
        "media" to "Media & Music Playback",
        "joy_connect" to "Joy Connect & Sharing",
        "downloads" to "Downloads & Progress",
        "system" to "Flashlight, Charging, Game Boost & Alerts"
    )

    fun emitCompletionPulse() {
        completionPulseSeq.value = System.currentTimeMillis()
    }

    fun ensureStarted(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (started) return
        started = true

        XosChargingController.ensureStarted(ctx)
        registerHardwareBroadcasts(ctx)

        val sources: List<TaskSource> = listOf(
            CallTaskSource(ctx),
            RecordingTaskSource(),
            NavigationTaskSource(),
            TimerTaskSource(),
            JarvisJobTaskSource(),
            TorchTaskSource(ctx),
            ChargingTaskSource(ctx),
            GameModeTaskSource(),
            MediaTaskSource(ctx),
            JoyConnectTaskSource(),
            DownloadTaskSource(ctx),
            SystemHardwareTaskSource(ctx)
        )

        scope.launch {
            combine(
                sources.map { it.cards() } + listOf(
                    DynamicBarPrefs.version,
                    BarActivityRulePrefs.version,
                    DynamicBarLiveSignals.foregroundPackage
                )
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val rawLists = values.dropLast(3).map { it as List<BarCard> }
                val fgPkg = values.last() as String
                val counts = sources.indices.associate { idx -> sources[idx].key to rawLists[idx].size }
                Triple(buildMergedCards(ctx, rawLists, fgPkg), counts, fgPkg)
            }.flowOn(Dispatchers.Default).collect { (merged, counts, fgPkg) ->
                onCardsUpdated(ctx, merged, counts, fgPkg)
            }
        }
    }

    internal fun buildMergedCards(
        ctx: Context,
        rawLists: List<List<BarCard>>,
        foregroundPkg: String
    ): List<BarCard> {
        if (!DynamicBarPrefs.isEnabled(ctx)) return emptyList()
        if (!studioPreviewActive.value && foregroundPkg.isNotBlank() && GameModeController.isDynamicBarSuppressedFor(foregroundPkg)) {
            return emptyList()
        }
        val excluded = DynamicBarPrefs.excludedApps(ctx)
        if (!studioPreviewActive.value && foregroundPkg.isNotBlank() && foregroundPkg in excluded) return emptyList()
        val rules = BarActivityRulePrefs.loadAll(ctx)

        val filtered = rawLists.flatten()
            .filter { DynamicBarPrefs.isSourceEnabled(ctx, it.sourceKey, true) }
            .filter { rules[it.kind]?.visible != false }
            .filter { it.appPkg.isBlank() || it.appPkg !in excluded }
            .map { card ->
                val pres = rules[card.kind]?.presentation ?: BarActivityPresentation.COMPACT_PILL
                if (card.presentation == pres) card else card.copy(presentation = pres)
            }
            .distinctBy { it.id }
            .distinctBy { card ->
                if (card.isPassiveEvent) "passive|${card.kind}|${card.appPkg}|${card.title}|${card.subtitle}"
                else "active|${card.id}"
            }
            .sortedWith(
                compareByDescending<BarCard> { it.priority }
                    .thenByDescending { it.isLive }
                    .thenBy { it.id }
            )
            .take(8)
        return filtered
    }

    private val recentAlertFingerprints = LinkedHashMap<String, Long>()

    internal fun resetAlertDebounceForTest() {
        synchronized(recentAlertFingerprints) {
            recentAlertFingerprints.clear()
        }
    }

    internal fun isDuplicateAlertBurst(
        card: BarCard,
        nowMs: Long = System.currentTimeMillis(),
        windowMs: Long = 3_500L
    ): Boolean {
        if (!card.isPassiveEvent) return false
        val fp = "${card.kind}|${card.appPkg}|${card.title}|${card.subtitle}"
        synchronized(recentAlertFingerprints) {
            val prev = recentAlertFingerprints[fp]
            // Prune stale entries so map stays bounded
            if (recentAlertFingerprints.size > 32) {
                val cutoff = nowMs - windowMs * 2
                val it = recentAlertFingerprints.entries.iterator()
                while (it.hasNext()) {
                    if (it.next().value < cutoff) it.remove()
                }
            }
            recentAlertFingerprints[fp] = nowMs
            return prev != null && (nowMs - prev) in 0L..windowMs
        }
    }

    private fun onCardsUpdated(
        ctx: Context,
        merged: List<BarCard>,
        sourceCounts: Map<String, Int> = _diagnostics.value.sourceCardCounts,
        fgPkg: String = ""
    ) {
        val cur = _state.value
        val curPinned = cur.pinnedCardId?.takeIf { pin -> merged.any { it.id == pin } }
        val newIds = merged.map { it.id }
        val newlyArrivedRaw = merged.firstOrNull { it.id !in lastCardIds }
        val newlyArrived = newlyArrivedRaw?.takeUnless { isDuplicateAlertBurst(it) }
        val prevCount = lastCardIds.size
        lastCardIds = newIds

        // Maintain deck cycling order without resetting while interacting
        synchronized(orderedCardIdList) {
            orderedCardIdList.removeAll { id -> id !in newIds }
            merged.forEach { card ->
                if (card.id !in orderedCardIdList) orderedCardIdList.add(card.id)
            }
        }

        val reordered = orderedCardIdList.mapNotNull { id -> merged.firstOrNull { it.id == id } }
        val nextFront = if (cur.frontIndex >= reordered.size) 0 else cur.frontIndex

        val persistentPresent = reordered.any { it.isPersistentActivity || !it.isPassiveEvent }
        var nextMode = cur.mode
        if (reordered.isEmpty()) {
            nextMode = DynamicBarMode.HIDDEN
            autoHideJob?.cancel()
        } else if (newlyArrived?.presentation == BarActivityPresentation.EXPANDED_CARD && cur.mode == DynamicBarMode.HIDDEN) {
            nextMode = DynamicBarMode.EXPANDED
            autoHideJob?.cancel()
        } else if (persistentPresent && cur.mode == DynamicBarMode.HIDDEN) {
            nextMode = DynamicBarMode.PEEK
            autoHideJob?.cancel()
        } else if (curPinned != null && cur.mode == DynamicBarMode.HIDDEN) {
            nextMode = DynamicBarMode.PEEK
        } else if (newlyArrived != null && cur.mode == DynamicBarMode.HIDDEN) {
            nextMode = DynamicBarMode.PEEK
            scheduleAutoCollapse(
                ms = if (newlyArrived.isPassiveEvent) DynamicBarPrefs.passivePeekMs(ctx)
                else DynamicBarPrefs.activePeekMs(ctx)
            )
        } else if (cur.mode == DynamicBarMode.PEEK && persistentPresent && reordered.firstOrNull()?.isPersistentActivity == true) {
            autoHideJob?.cancel()
        }

        val prevDiag = _diagnostics.value
        val eventTime = if (newlyArrived != null || reordered.size != prevCount) {
            System.currentTimeMillis()
        } else prevDiag.lastEventTimestampMs
        _diagnostics.value = prevDiag.copy(
            sourceCardCounts = sourceCounts,
            totalLiveCards = reordered.size,
            lastEventTimestampMs = eventTime,
            lastMergedReason = when {
                newlyArrived != null -> "Event: ${newlyArrived.title}"
                reordered.isEmpty() && fgPkg.isNotBlank() && fgPkg in DynamicBarPrefs.excludedApps(ctx) -> "Hidden in excluded app"
                reordered.isNotEmpty() -> "${reordered.size} active card(s)"
                else -> "Idle"
            }
        )

        val nextState = cur.copy(
            cards = reordered,
            mode = nextMode,
            pinnedCardId = curPinned,
            frontIndex = nextFront
        )
        _state.value = nextState
        updateLifecycleStateFor(nextState, dismissedAction = false)
    }

    internal fun computeLauncherDynamicBarAllowed(
        isDeviceLocked: Boolean,
        isBarEditing: Boolean,
        isPanelVisible: Boolean,
        isHomeScreen: Boolean,
        isHomeEditOrSelection: Boolean,
        isDrawerOrDragging: Boolean,
        hasMenuOrDialogOrOverlay: Boolean,
        isImeVisible: Boolean,
        isBarStudioOpen: Boolean = false
    ): Boolean = isLauncherDynamicBarAllowed(
        isDeviceLocked = isDeviceLocked,
        isBarEditing = isBarEditing,
        isPanelVisible = isPanelVisible,
        isHomeScreen = isHomeScreen,
        isHomeEditOrSelection = isHomeEditOrSelection,
        isDrawerOrDragging = isDrawerOrDragging,
        hasMenuOrDialogOrOverlay = hasMenuOrDialogOrOverlay,
        isImeVisible = isImeVisible,
        isBarStudioOpen = isBarStudioOpen
    )

    internal fun resolveLifecycleState(
        barState: DynamicBarState,
        wasVisible: Boolean,
        dismissedAction: Boolean
    ): DynamicBarLifecycleState = resolveDynamicBarLifecycleState(
        barState = barState,
        wasVisible = wasVisible,
        dismissedAction = dismissedAction
    )

    private fun updateLifecycleStateFor(nextState: DynamicBarState, dismissedAction: Boolean) {
        val prevLifecycle = _lifecycleState.value
        val wasVisible = prevLifecycle == DynamicBarLifecycleState.TEMPORARY_NOTIFICATION ||
            prevLifecycle == DynamicBarLifecycleState.PERSISTENT_ACTIVITY ||
            prevLifecycle == DynamicBarLifecycleState.EXPANDED
        val resolved = resolveLifecycleState(nextState, wasVisible, dismissedAction)
        _lifecycleState.value = resolved
        lifecycleTransitionJob?.cancel()
        if (resolved == DynamicBarLifecycleState.DISMISSED || resolved == DynamicBarLifecycleState.RETURNING_TO_IDLE) {
            lifecycleTransitionJob = scope.launch {
                delay(if (resolved == DynamicBarLifecycleState.DISMISSED) 220L else 260L)
                val curResolved = resolveLifecycleState(_state.value, wasVisible = false, dismissedAction = false)
                if (curResolved == DynamicBarLifecycleState.IDLE) {
                    _lifecycleState.value = DynamicBarLifecycleState.IDLE
                }
            }
        }
    }

    private fun registerHardwareBroadcasts(ctx: Context) {
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        @Suppress("DEPRECATION")
                        val dev: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        val name = runCatching { dev?.name }.getOrNull().orEmpty().ifBlank { "Bluetooth Audio" }
                        postSystemTransient(
                            BarCard(
                                id = "sys_bt_${System.currentTimeMillis() / 1000}",
                                sourceKey = "system",
                                kind = BarKind.SYSTEM,
                                priority = 58,
                                title = name,
                                subtitle = "Connected",
                                isLive = false,
                                isPassiveEvent = true,
                                accentColor = Color(0xFF0A84FF),
                                onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
                            ),
                            durationMs = DynamicBarPrefs.passivePeekMs(ctx)
                        )
                    }
                }
            }
        }
        runCatching { ctx.registerReceiver(receiver, filter) }
        systemReceiver = receiver
    }

    fun postSystemTransient(card: BarCard, durationMs: Long = 2500L) {
        DynamicBarLiveSignals.systemTransientCard.value = card
        transientExpireJob?.cancel()
        transientExpireJob = scope.launch {
            delay(durationMs)
            if (DynamicBarLiveSignals.systemTransientCard.value?.id == card.id) {
                DynamicBarLiveSignals.systemTransientCard.value = null
            }
        }
    }

    fun triggerPeek(active: Boolean = true) {
        val ctx = appContext
        val cur = _state.value
        if (cur.cards.isEmpty()) return
        val next = cur.copy(mode = DynamicBarMode.PEEK)
        _state.value = next
        updateLifecycleStateFor(next, dismissedAction = false)
        val persistentPresent = next.activeCard?.let { it.isPersistentActivity || !it.isPassiveEvent } == true
        if (!persistentPresent && next.pinnedCardId == null) {
            val ms = if (ctx != null) {
                if (active) DynamicBarPrefs.activePeekMs(ctx) else DynamicBarPrefs.passivePeekMs(ctx)
            } else 3500L
            scheduleAutoCollapse(ms)
        }
    }

    fun revealDeck() {
        val cur = _state.value
        if (cur.cards.isEmpty()) return
        val next = cur.copy(mode = DynamicBarMode.DECK)
        _state.value = next
        updateLifecycleStateFor(next, dismissedAction = false)
        val ms = appContext?.let { DynamicBarPrefs.deckAutoCollapseMs(it) } ?: 4000L
        scheduleAutoCollapse(ms)
    }

    fun expandFront() {
        val cur = _state.value
        if (cur.cards.isEmpty()) return
        autoHideJob?.cancel()
        val next = cur.copy(mode = DynamicBarMode.EXPANDED)
        _state.value = next
        updateLifecycleStateFor(next, dismissedAction = false)
    }

    fun collapse() {
        autoHideJob?.cancel()
        val cur = _state.value
        val hasPersistent = cur.activeCard?.let { it.isPersistentActivity || !it.isPassiveEvent } == true
        val nextMode = if ((cur.pinnedCardId != null && cur.cards.any { it.id == cur.pinnedCardId }) || hasPersistent) {
            DynamicBarMode.PEEK
        } else {
            DynamicBarMode.HIDDEN
        }
        val next = cur.copy(mode = nextMode)
        _state.value = next
        updateLifecycleStateFor(next, dismissedAction = false)
    }

    fun onUserInteraction() {
        val cur = _state.value
        if (cur.mode == DynamicBarMode.DECK) {
            val ms = appContext?.let { DynamicBarPrefs.deckAutoCollapseMs(it) } ?: 4000L
            scheduleAutoCollapse(ms)
        } else if (cur.mode == DynamicBarMode.PEEK && cur.pinnedCardId == null && cur.activeCard?.isPersistentActivity != true) {
            val ms = appContext?.let { DynamicBarPrefs.activePeekMs(it) } ?: 3500L
            scheduleAutoCollapse(ms)
        }
    }

    fun cycleNext() {
        val cur = _state.value
        if (cur.cards.size <= 1) return
        val next = (cur.frontIndex + 1) % cur.cards.size
        val nextState = cur.copy(frontIndex = next)
        _state.value = nextState
        updateLifecycleStateFor(nextState, dismissedAction = false)
        onUserInteraction()
    }

    fun cyclePrev() {
        val cur = _state.value
        if (cur.cards.size <= 1) return
        val prev = if (cur.frontIndex - 1 < 0) cur.cards.lastIndex else cur.frontIndex - 1
        val nextState = cur.copy(frontIndex = prev)
        _state.value = nextState
        updateLifecycleStateFor(nextState, dismissedAction = false)
        onUserInteraction()
    }

    fun togglePin(cardId: String) {
        val cur = _state.value
        val nextPin = if (cur.pinnedCardId == cardId) null else cardId
        _state.value = cur.copy(pinnedCardId = nextPin)
        if (nextPin != null) autoHideJob?.cancel() else onUserInteraction()
    }

    fun cancelCard(card: BarCard) {
        runCatching { card.onCancel() }
        DynamicBarLiveSignals.suppress(card.id)
        val cur = _state.value
        val remaining = cur.cards.filterNot { it.id == card.id }
        val nextPin = if (cur.pinnedCardId == card.id) null else cur.pinnedCardId
        val nextIdx = if (remaining.isEmpty()) 0 else cur.frontIndex.coerceIn(0, remaining.lastIndex)
        val nextMode = if (remaining.isEmpty()) DynamicBarMode.HIDDEN else cur.mode
        val next = cur.copy(
            cards = remaining,
            frontIndex = nextIdx,
            pinnedCardId = nextPin,
            mode = nextMode
        )
        _state.value = next
        updateLifecycleStateFor(next, dismissedAction = true)
    }

    fun setImeVisible(visible: Boolean) {
        if (_state.value.imeVisible != visible) {
            val next = _state.value.copy(imeVisible = visible)
            _state.value = next
            updateLifecycleStateFor(next, dismissedAction = false)
        }
    }

    /**
     * Injects a real 45s countdown timer card plus a sample live media card so diagnostics
     * can immediately demonstrate stacked deck cycling, peek, expand, and cancel.
     */
    fun triggerDiagnosticTest(context: Context) {
        val appCtx = context.applicationContext
        ensureStarted(appCtx)
        DynamicBarLiveSignals.unsuppress("builtin_timer")
        DynamicBarLiveSignals.unsuppress("diag_sample_media")
        DynamicBarLiveSignals.startCountdown(45_000L)
        postSystemTransient(
            card = BarCard(
                id = "diag_sample_media",
                sourceKey = "system",
                kind = BarKind.MEDIA,
                priority = 62,
                title = "Skyline Pulse (Test)",
                subtitle = "Swipe to cycle cards • Tap × to cancel",
                isLive = true,
                isPassiveEvent = false,
                isPersistentActivity = true,
                isPlaying = true,
                progress = 0.42f,
                durationMs = 195_000L,
                positionMs = 82_000L,
                accentColor = Color(0xFFFA233B),
                primaryActionLabel = "Pause",
                onPrimaryAction = {
                    val cur = DynamicBarLiveSignals.systemTransientCard.value ?: return@BarCard
                    val nowPlaying = !cur.isPlaying
                    DynamicBarLiveSignals.systemTransientCard.value = cur.copy(
                        isPlaying = nowPlaying,
                        primaryActionLabel = if (nowPlaying) "Pause" else "Play"
                    )
                },
                onCancel = { DynamicBarLiveSignals.systemTransientCard.value = null }
            ),
            durationMs = 30_000L
        )
        scope.launch {
            delay(80L)
            revealDeck()
        }
    }

    private fun scheduleAutoCollapse(ms: Long) {
        autoHideJob?.cancel()
        autoHideJob = scope.launch {
            delay(ms)
            val cur = _state.value
            if (cur.pinnedCardId != null) return@launch
            if (cur.activeCard?.isPersistentActivity == true) return@launch
            if (cur.mode == DynamicBarMode.PEEK || cur.mode == DynamicBarMode.DECK) {
                val next = cur.copy(mode = DynamicBarMode.HIDDEN)
                _state.value = next
                updateLifecycleStateFor(next, dismissedAction = false)
            }
        }
    }
}
