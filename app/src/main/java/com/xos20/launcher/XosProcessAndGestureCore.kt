package com.xos20.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Process-scoped state flags that must survive Activity recreation / Back press
 * so the launcher never replays the boot animation or spuriously locks itself.
 */
object XosProcessState {
    @Volatile var bootAnimationPlayed: Boolean = false
    @Volatile var photoBootAdvanced: Boolean = false

    /**
     * Pure decision rule: ONLY real power-button / sleep (`ACTION_SCREEN_OFF`) or actual
     * device boot may lock Voidy OS. Back presses, recents, SCREEN_ON, or app updates must NOT.
     */
    fun shouldLockOnBroadcast(action: String?): Boolean = when (action) {
        Intent.ACTION_SCREEN_OFF,
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_LOCKED_BOOT_COMPLETED -> true
        else -> false
    }

    /** Reset helper for JVM unit tests only. */
    fun resetForTest() {
        bootAnimationPlayed = false
        photoBootAdvanced = false
    }
}

/**
 * Pure-Kotlin double-shake / wrist-twist state machine shared by both the launcher UI
 * ([GyroShakeDetector]) and background cross-app overlay services ([CrossAppTorchController]).
 */
class ShakeGestureMath(
    val minDoubleShakeIntervalMs: Long = 140L,
    val maxDoubleShakeIntervalMs: Long = 1100L,
    val cooldownMs: Long = 750L
) {
    private var firstShakeTime = 0L
    private var lastTriggerTime = 0L

    fun accelThresholdForSensitivity(sens: Int): Float = when (sens) {
        0 -> 14.5f // Low (strong shake)
        2 -> 7.2f  // High (easy shake)
        else -> 10.2f // Medium (balanced, reliable one-handed chop)
    }

    fun gyroThresholdForSensitivity(sens: Int): Float = when (sens) {
        0 -> 4.8f
        2 -> 2.2f
        else -> 3.3f
    }

    fun onAccelerometer(x: Float, y: Float, z: Float, sens: Int, nowMs: Long): Boolean {
        val g = sqrt(x * x + y * y + z * z)
        val delta = abs(g - SensorManager.GRAVITY_EARTH)
        return feedImpulse(delta > accelThresholdForSensitivity(sens), nowMs)
    }

    fun onGyroscope(rx: Float, ry: Float, rz: Float, sens: Int, nowMs: Long): Boolean {
        val rot = sqrt(rx * rx + ry * ry + rz * rz)
        return feedImpulse(rot > gyroThresholdForSensitivity(sens), nowMs)
    }

    fun feedImpulse(impulseDetected: Boolean, nowMs: Long): Boolean {
        if (!impulseDetected) return false
        if (lastTriggerTime > 0L && nowMs - lastTriggerTime < cooldownMs) return false
        return if (firstShakeTime == 0L || (nowMs - firstShakeTime) > maxDoubleShakeIntervalMs) {
            firstShakeTime = nowMs
            false
        } else if ((nowMs - firstShakeTime) >= minDoubleShakeIntervalMs) {
            firstShakeTime = 0L
            lastTriggerTime = nowMs
            true
        } else {
            false
        }
    }

    fun reset() {
        firstShakeTime = 0L
        lastTriggerTime = 0L
    }
}

/**
 * Cross-app shake/twist-to-torch controller usable from foreground services
 * (Dynamic Bar Overlay, Accessibility Service) so flashlight gestures work even when
 * another app is open on top of the launcher.
 * Automatically pauses sensors when the screen turns off to guarantee zero sleep drain.
 */
object CrossAppTorchController {
    @Volatile private var active = false
    private var appCtx: Context? = null
    private var sensorManager: SensorManager? = null
    private var sensorListener: SensorEventListener? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var sensorsListening = false
    private val math = ShakeGestureMath()

    fun start(ctx: Context) {
        if (active) return
        val context = ctx.applicationContext
        appCtx = context
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return
        sensorManager = sm
        active = true
        math.reset()

        val rx = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> stopSensors()
                    Intent.ACTION_SCREEN_ON -> startSensorsIfInteractive()
                }
            }
        }
        runCatching {
            context.registerReceiver(
                rx,
                IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                }
            )
            screenReceiver = rx
        }
        startSensorsIfInteractive()
    }

    fun stop() {
        if (!active) return
        active = false
        stopSensors()
        val ctx = appCtx
        val rx = screenReceiver
        if (ctx != null && rx != null) {
            runCatching { ctx.unregisterReceiver(rx) }
        }
        screenReceiver = null
        sensorManager = null
        appCtx = null
    }

    private fun startSensorsIfInteractive() {
        val ctx = appCtx ?: return
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (pm != null && !pm.isInteractive) return
        if (sensorsListening) return
        val sm = sensorManager ?: return
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                val c = appCtx ?: return
                val cfg = Cfg(c.getSharedPreferences("xos20", 0))
                if (!cfg.shakeOn.v) return
                // Let MainActivity handle the action while launcher is foregrounded to show glass toast
                if (DynamicBarController.launcherIsForeground.value) return
                val now = System.currentTimeMillis()
                val triggered = when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> math.onAccelerometer(
                        event.values[0], event.values[1], event.values[2], cfg.shakeSens.v, now
                    )
                    Sensor.TYPE_GYROSCOPE -> math.onGyroscope(
                        event.values[0], event.values[1], event.values[2], cfg.shakeSens.v, now
                    )
                    else -> false
                }
                if (triggered) {
                    executeCrossAppShakeAction(c, cfg.shakeAction.v)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (accel == null && gyro == null) return
        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        gyro?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        sensorListener = listener
        sensorsListening = true
    }

    private fun stopSensors() {
        val sm = sensorManager
        val listener = sensorListener
        if (sm != null && listener != null) {
            runCatching { sm.unregisterListener(listener) }
        }
        sensorListener = null
        sensorsListening = false
        math.reset()
    }

    private fun executeCrossAppShakeAction(ctx: Context, action: String) {
        triggerShortPulse(ctx)
        when (action) {
            "mute" -> {
                Sys.toggleSilent(ctx)
                val msg = if (Sys.silent(ctx)) "Silent Mode ON" else "Sound Normal"
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }
            "camera" -> {
                runCatching {
                    ctx.startActivity(
                        Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            "jarvis" -> {
                runCatching {
                    ctx.startActivity(
                        Intent(ctx, com.xos20.launcher.jarvis.JarvisAssistantActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            else -> {
                val ok = Torch.toggle(ctx)
                val msg = when {
                    !ok -> "Flashlight unavailable on this device"
                    Torch.on -> "Flashlight ON"
                    else -> "Flashlight OFF"
                }
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun triggerShortPulse(ctx: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator?.vibrate(VibrationEffect.createOneShot(65, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(65)
            }
        }
    }
}
