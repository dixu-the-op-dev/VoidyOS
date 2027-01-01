package com.xos20.launcher.sidekick

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.TextureView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Character rig type rendered by the real-time GPU OpenGL ES 2.0 3D mesh engine.
 */
enum class RigCharacterType {
    MORA_ANIME_3D,
    ROBLOX_R15_3D
}

/**
 * Skeletal 3D animation clips driven procedurally in real time (zero images).
 */
enum class SidekickAnimClip(val id: String, val label: String) {
    IDLE("idle", "Idle"),
    WALK("walk", "Walk"),
    RUN("run", "Run"),
    SIT_DOCK("sit_dock", "Sit Dock"),
    CHARGE_CHIBI("charge_chibi", "Chibi ⚡"),
    TALK("talk", "Talk"),
    WAVE("wave", "Wave"),
    DANCE("dance", "Dance"),
    JUMP("jump", "Jump"),
    SPIN("spin", "Spin 360°");

    companion object {
        fun fromId(raw: String?): SidekickAnimClip =
            entries.firstOrNull { it.id == raw } ?: IDLE
    }
}

/**
 * Live talking mouth visemes synced to TTS / speech energy.
 */
enum class MouthViseme {
    CLOSED,
    SMILE,
    OPEN_AH,
    ROUND_O,
    WIDE_EE,
    SMALL_M
}

private data class RigRenderState(
    val character: RigCharacterType,
    val animClip: SidekickAnimClip,
    val yawOverrideDeg: Float,
    val autoSpin: Boolean,
    val facingLeft: Boolean,
    val isSpeaking: Boolean,
    val mouthOpen: Float,
    val mouthViseme: MouthViseme,
    val happyPulse: Boolean,
    val isCharging: Boolean,
    val accentR: Float,
    val accentG: Float,
    val accentB: Float,
    val moraSkin: MoraSkin = MoraSkin.SILVER_WUTHERING,
    val animDefId: String? = null,
    val jiggleEnabled: Boolean = true,
    val jigglePulseSeq: Int = 0
)

/**
 * Computed skeletal bone transforms for one animation frame (shared between GPU GLES20
 * renderer and pure-Kotlin software triangle-mesh fallback).
 */
private class RigPoseFrame(
    val rootMat: FloatArray,
    val torsoMat: FloatArray,
    val bustMat: FloatArray,
    val skirtMat: FloatArray,
    val headMat: FloatArray,
    val mouthMat: FloatArray,
    val mouthOpenAmt: Float,
    val isBlinking: Boolean,
    val tailLA: FloatArray,
    val tailLB: FloatArray,
    val tailRA: FloatArray,
    val tailRB: FloatArray,
    val uArmL: FloatArray,
    val fArmL: FloatArray,
    val uArmR: FloatArray,
    val fArmR: FloatArray,
    val thighL: FloatArray,
    val calfL: FloatArray,
    val thighR: FloatArray,
    val calfR: FloatArray,
    val isChibi: Boolean,
    val jumpLift: Float,
    val effectiveClip: SidekickAnimClip
)

private fun smoothWindow(x: Float, start: Float, end: Float, fade: Float = 0.55f): Float {
    if (x <= start || x >= end) return 0f
    val fi = ((x - start) / fade).coerceIn(0f, 1f)
    val fo = ((end - x) / fade).coerceIn(0f, 1f)
    val eIn = fi * fi * (3f - 2f * fi)
    val eOut = fo * fo * (3f - 2f * fo)
    return min(eIn, eOut)
}

private fun computePoseFrame(
    s: RigRenderState,
    t: Float,
    physics: SidekickPhysicsSolver? = null,
    dtSec: Float = 0.016f
): RigPoseFrame {
    val explicitDef = s.animDefId?.takeIf { it.isNotBlank() }?.let { SidekickAnimCatalog.byId(it) }
    val clip = if (
        s.isSpeaking &&
        s.animClip != SidekickAnimClip.DANCE &&
        s.animClip != SidekickAnimClip.SIT_DOCK &&
        s.animClip != SidekickAnimClip.CHARGE_CHIBI &&
        explicitDef == null
    ) {
        SidekickAnimClip.TALK
    } else {
        explicitDef?.baseClip ?: s.animClip
    }
    val def = explicitDef ?: SidekickAnimCatalog.defaultForBaseClip(clip)
    val useCatalogCurves = explicitDef != null
    val isChibi = clip == SidekickAnimClip.CHARGE_CHIBI || s.isCharging || def.chibiScale
    val speed = if (useCatalogCurves) {
        def.speed
    } else {
        when (clip) {
            SidekickAnimClip.CHARGE_CHIBI -> 12.2f
            SidekickAnimClip.RUN -> 9.2f
            SidekickAnimClip.WALK -> 5.4f
            SidekickAnimClip.DANCE -> 6.8f
            SidekickAnimClip.JUMP -> 4.6f
            else -> 2.1f
        }
    }
    val ph = t * speed
    val breath = sin(t * 2.2f)

    val yawDeg = when {
        useCatalogCurves && def.spinSpeedDeg > 0f -> (t * def.spinSpeedDeg + s.yawOverrideDeg) % 360f
        s.autoSpin || clip == SidekickAnimClip.SPIN -> (t * 88f + s.yawOverrideDeg) % 360f
        clip == SidekickAnimClip.WALK || clip == SidekickAnimClip.RUN || clip == SidekickAnimClip.CHARGE_CHIBI -> {
            (if (s.facingLeft) -38f else 38f) + s.yawOverrideDeg
        }
        else -> s.yawOverrideDeg
    }

    val jumpWave = sin(ph)
    val jumpLift = when {
        useCatalogCurves && def.jumpAmp > 0f -> max(0f, jumpWave) * def.jumpAmp
        clip == SidekickAnimClip.JUMP -> max(0f, jumpWave) * 0.28f
        else -> 0f
    }
    val squash = if (jumpLift > 0.001f) {
        if (jumpWave < 0f) abs(jumpWave) * 0.08f else -jumpWave * 0.05f
    } else 0f

    val bobY = if (useCatalogCurves) {
        if (clip == SidekickAnimClip.SIT_DOCK) 0.14f + def.bobAmp * sin(ph)
        else if (def.jumpAmp > 0f) jumpLift + sin(ph * 0.5f) * def.bobAmp * 0.4f
        else def.bobAmp * (if (def.bobAmp >= 0.025f) abs(sin(ph)) else sin(ph))
    } else {
        when (clip) {
            SidekickAnimClip.CHARGE_CHIBI -> abs(sin(ph)) * 0.085f
            SidekickAnimClip.RUN -> abs(sin(ph)) * 0.07f
            SidekickAnimClip.WALK -> abs(sin(ph)) * 0.036f
            SidekickAnimClip.DANCE -> abs(sin(ph)) * 0.06f
            SidekickAnimClip.JUMP -> jumpLift
            SidekickAnimClip.SIT_DOCK -> 0.14f
            else -> breath * 0.015f
        }
    }
    // Expressive 12-second idle routine:
    //  0.0..3.2s : looks curiously over the screen toward the user
    //  3.2..5.4s : looks down checking herself with gentle hip sway
    //  5.4..8.2s : reaches left hand across to wipe her right shoulder
    //  8.2..11.0s: reaches right hand across to wipe her left shoulder
    // 11.0..12.0s: settles smoothly back into poised neutral stance
    val isExpressiveIdle = clip == SidekickAnimClip.IDLE && !useCatalogCurves && !s.isSpeaking
    val idleCycle = t % 12f
    val idleLookScreenW = if (isExpressiveIdle) smoothWindow(idleCycle, 0.0f, 3.3f, 0.6f) else 0f
    val idleCheckSelfW = if (isExpressiveIdle) smoothWindow(idleCycle, 3.1f, 5.5f, 0.55f) else 0f
    val idleWipeRightShW = if (isExpressiveIdle) smoothWindow(idleCycle, 5.3f, 8.3f, 0.55f) else 0f
    val idleWipeLeftShW = if (isExpressiveIdle) smoothWindow(idleCycle, 8.1f, 11.1f, 0.55f) else 0f
    val wipeScrub = sin(t * 9.5f)
    val armSweepVel = when {
        idleWipeRightShW > 0.05f -> idleWipeRightShW * cos(t * 9.5f) * 2.2f
        idleWipeLeftShW > 0.05f -> -idleWipeLeftShW * cos(t * 9.5f) * 2.2f
        clip == SidekickAnimClip.WAVE -> cos(t * 10f) * 1.6f
        clip == SidekickAnimClip.DANCE -> cos(ph) * 1.8f
        clip == SidekickAnimClip.RUN || clip == SidekickAnimClip.CHARGE_CHIBI -> cos(ph) * 1.5f
        else -> 0f
    }

    val rootPitch = if (useCatalogCurves) {
        def.pitchBase + breath * 1.4f + if (s.isSpeaking) sin(t * 3.8f) * 2.0f else 0f
    } else {
        when (clip) {
            SidekickAnimClip.CHARGE_CHIBI -> 18f
            SidekickAnimClip.RUN -> 12f
            SidekickAnimClip.WALK -> 4f
            SidekickAnimClip.TALK -> 2f + sin(t * 3.8f) * 2.5f
            SidekickAnimClip.IDLE -> breath * 1.2f + idleLookScreenW * 4.5f + idleCheckSelfW * 3.0f
            else -> breath * 1.2f
        }
    }
    val rootTwist = if (useCatalogCurves) {
        sin(ph * 0.5f) * def.twistAmp
    } else {
        when (clip) {
            SidekickAnimClip.WALK -> sin(ph) * 7f
            SidekickAnimClip.RUN, SidekickAnimClip.CHARGE_CHIBI -> sin(ph) * 14f
            SidekickAnimClip.DANCE -> sin(ph * 0.5f) * 20f
            SidekickAnimClip.WAVE -> -8f
            SidekickAnimClip.IDLE -> sin(t * 1.1f) * 4f + idleWipeRightShW * 8f - idleWipeLeftShW * 8f + idleCheckSelfW * sin(t * 2.2f) * 9f
            else -> sin(t * 1.1f) * 4f
        }
    }
    val hipSway = if (useCatalogCurves) {
        sin(ph * 0.5f) * def.hipSwayAmp
    } else {
        when (clip) {
            SidekickAnimClip.DANCE -> sin(ph * 0.5f) * 8f
            SidekickAnimClip.WALK -> sin(ph) * 3.2f
            SidekickAnimClip.IDLE -> sin(t * 1.1f) * 1.6f + idleCheckSelfW * sin(t * 2.0f) * 4.4f + idleWipeRightShW * 2.6f - idleWipeLeftShW * 2.6f
            else -> sin(t * 1.1f) * 1.4f
        }
    }

    val baseSkirtFlare = if (useCatalogCurves) {
        def.skirtFlare
    } else {
        1f + when (clip) {
            SidekickAnimClip.DANCE -> abs(sin(ph)) * 0.14f
            SidekickAnimClip.RUN, SidekickAnimClip.CHARGE_CHIBI -> 0.16f
            SidekickAnimClip.WALK -> abs(sin(ph)) * 0.08f
            SidekickAnimClip.SIT_DOCK -> 0.22f
            else -> 0f
        }
    }

    val phys = if (s.jiggleEnabled && physics != null) {
        physics.step(
            dtSec = dtSec,
            bobY = bobY,
            yawDeg = yawDeg + rootTwist,
            hipSwayDeg = hipSway,
            jiggleGain = def.jiggleGain,
            baseSkirtFlare = baseSkirtFlare,
            armSweepVel = armSweepVel
        )
    } else {
        SecondaryPhysicsSnapshot()
    }

    val root = Mat4.identity().also {
        Mat4.translate(it, if (clip == SidekickAnimClip.DANCE || def.hipSwayAmp >= 6f) sin(ph * 0.5f) * 0.05f else 0f, bobY, 0f)
        Mat4.rotateY(it, yawDeg + rootTwist)
        Mat4.rotateX(it, rootPitch)
        Mat4.rotateZ(it, hipSway)
        if (jumpLift > 0.001f) Mat4.scale(it, 1f + squash, 1f - squash * 0.8f, 1f + squash)
        if (isChibi) Mat4.scale(it, 0.86f, 0.80f, 0.86f)
    }

    // Torso (subtle breath + elastic hip follow-through)
    val torso = FloatArray(16).also {
        Mat4.copy(root, it)
        Mat4.translate(it, 0f, phys.chestBounceY * 0.28f, 0f)
        Mat4.rotateZ(it, phys.hipSwayFollowZ * 0.32f)
        val bScale = 1f + breath * 0.014f + phys.chestBounceY * 0.38f
        Mat4.scale(it, 1f + breath * 0.012f, bScale.coerceIn(0.96f, 1.05f), (1f + breath * 0.015f).coerceIn(0.96f, 1.05f))
    }

    // Dedicated articulated bust bone (fuller spring-damper jiggle physics!)
    val bustMat = FloatArray(16).also {
        Mat4.copy(torso, it)
        val bPivotY = 0.355f
        val bPivotZ = 0.115f
        Mat4.translate(it, phys.bustSpreadX * 0.22f, phys.chestBounceY * 1.15f, phys.bustZ * 0.90f)
        Mat4.translate(it, 0f, bPivotY, bPivotZ)
        Mat4.rotateX(it, phys.bustPitchDeg * 0.72f)
        Mat4.rotateZ(it, -phys.hipSwayFollowZ * 0.48f)
        val sx = (1f + breath * 0.016f + abs(phys.bustSpreadX) * 2.2f).coerceIn(0.94f, 1.09f)
        val sy = (1f + breath * 0.018f + phys.chestBounceY * 1.35f).coerceIn(0.92f, 1.11f)
        val sz = (1f + breath * 0.022f + abs(phys.bustZ) * 2.1f).coerceIn(0.94f, 1.12f)
        Mat4.scale(it, sx, sy, sz)
        Mat4.translate(it, 0f, -bPivotY, -bPivotZ)
    }

    // Flowing asymmetric waist ribbon/veil flares & sways with spring-damper inertia
    val skirt = FloatArray(16).also {
        Mat4.copy(root, it)
        val flare = (baseSkirtFlare + phys.skirtFlareBoost * 0.55f).coerceIn(0.90f, 1.52f)
        Mat4.translate(it, 0f, 0.04f, 0f)
        Mat4.rotateX(it, if (clip == SidekickAnimClip.SIT_DOCK) -14f else 0f)
        Mat4.rotateZ(it, -hipSway * 0.8f + phys.skirtSwayZ + phys.hipSwayFollowZ * 0.35f)
        Mat4.scale(it, flare, 1f, flare)
    }

    // Head (with Chibi 1.42x oversized scale, lively nods, tilts, horn flutter & gaze!)
    val headScale = if (isChibi) 1.42f else 1.0f
    val headNod = if (useCatalogCurves) {
        sin(ph) * def.headPitchAmp + (if (s.isSpeaking) sin(t * 7.2f) * 5.0f else 0f) + phys.hornFlutter * 0.25f
    } else {
        when (clip) {
            SidekickAnimClip.TALK -> sin(t * 7.2f) * 6.5f
            SidekickAnimClip.DANCE -> sin(ph) * 7f
            SidekickAnimClip.SIT_DOCK -> 6f + sin(t * 1.6f) * 4f
            SidekickAnimClip.WAVE -> -4f
            SidekickAnimClip.CHARGE_CHIBI -> -10f
            SidekickAnimClip.IDLE -> sin(t * 1.8f) * 2.5f + idleLookScreenW * 4f + idleCheckSelfW * 16.5f + idleWipeRightShW * 9f + idleWipeLeftShW * 9f
            else -> sin(t * 1.8f) * 2.5f
        } + phys.hornFlutter * 0.22f
    }
    val headTilt = if (useCatalogCurves) {
        def.headRollBase + sin(ph * 0.7f) * def.headRollAmp + (if (s.isSpeaking) sin(t * 3.1f) * 3.5f else 0f)
    } else {
        when (clip) {
            SidekickAnimClip.WAVE -> 8f + sin(t * 5f) * 3f
            SidekickAnimClip.DANCE -> sin(ph * 0.5f) * 9f
            SidekickAnimClip.TALK -> sin(t * 3.1f) * 5f
            SidekickAnimClip.IDLE -> sin(t * 1.3f) * 2.8f + idleLookScreenW * sin(t * 1.8f) * 6f + idleWipeRightShW * 7f - idleWipeLeftShW * 7f
            else -> sin(t * 1.3f) * 2.8f
        }
    }
    val headYaw = if (useCatalogCurves) {
        sin(ph * 0.45f) * def.headYawAmp - rootTwist * 0.35f
    } else {
        -rootTwist * 0.45f +
            idleLookScreenW * sin(idleCycle * 1.9f) * 20f +
            idleCheckSelfW * sin(t * 2.2f) * 14f +
            idleWipeRightShW * 18f -
            idleWipeLeftShW * 18f
    }
    val head = FloatArray(16).also {
        Mat4.copy(torso, it)
        Mat4.translate(it, 0f, if (s.character == RigCharacterType.MORA_ANIME_3D) 0.54f else 0.52f, 0f)
        Mat4.rotateY(it, headYaw)
        Mat4.rotateX(it, headNod)
        Mat4.rotateZ(it, headTilt)
        Mat4.scale(it, headScale, headScale, headScale)
    }

    // Blinking cadence + happy pulse eyes
    val blinkPhase = t % 3.9f
    val isBlinking = s.happyPulse || (blinkPhase in 3.70f..3.82f)

    // Live talking mouth open amount & viseme proportions
    val talkEnergy = when {
        s.isSpeaking -> s.mouthOpen.coerceIn(0.22f, 1f)
        clip == SidekickAnimClip.TALK -> (0.30f + 0.65f * abs(sin(t * 10.5f) * cos(t * 3.4f))).coerceIn(0f, 1f)
        clip == SidekickAnimClip.WAVE || clip == SidekickAnimClip.DANCE || s.happyPulse || def.blushBoost > 0.6f -> 0.42f
        else -> 0f
    }
    val (mouthSX, mouthSY) = when {
        s.isSpeaking -> when (s.mouthViseme) {
            MouthViseme.OPEN_AH -> 1.05f to (0.65f + talkEnergy * 0.95f)
            MouthViseme.ROUND_O -> 0.68f to (0.75f + talkEnergy * 0.85f)
            MouthViseme.WIDE_EE -> 1.35f to (0.40f + talkEnergy * 0.48f)
            MouthViseme.SMILE -> 1.15f to (0.50f + talkEnergy * 0.45f)
            MouthViseme.SMALL_M -> 0.72f to 0.25f
            MouthViseme.CLOSED -> 0.6f to 0.1f
        }
        clip == SidekickAnimClip.TALK -> (0.85f + 0.35f * sin(t * 8f)) to (0.38f + talkEnergy * 0.98f)
        else -> 1.0f to 0.78f
    }
    val mouthMat = FloatArray(16).also {
        Mat4.copy(head, it)
        if (s.character == RigCharacterType.MORA_ANIME_3D) {
            Mat4.translate(it, 0f, 0.068f, 0.172f)
        } else {
            Mat4.translate(it, 0f, 0.125f, 0.194f)
        }
        Mat4.scale(it, mouthSX, mouthSY.coerceAtLeast(0.15f), 1f)
    }

    // Twin-tail spring lag + jiggle physics (Mora!)
    val hairBack = when (clip) {
        SidekickAnimClip.CHARGE_CHIBI -> 28f
        SidekickAnimClip.RUN -> 20f
        SidekickAnimClip.WALK -> 9f
        else -> 3f
    }
    val tailWaveL = sin(t * (if (isChibi) 9.5f else 2.6f)) * (if (clip == SidekickAnimClip.DANCE) 14f else 6f)
    val tailWaveR = sin(t * (if (isChibi) 9.5f else 2.6f) + 0.8f) * (if (clip == SidekickAnimClip.DANCE) 14f else 6f)
    val tailLA = FloatArray(16).also {
        Mat4.copy(head, it)
        Mat4.translate(it, -0.208f, 0.295f, -0.072f)
        Mat4.rotateX(it, hairBack + tailWaveL * 0.4f + phys.hairLeftX * 0.55f)
        Mat4.rotateZ(it, (if (s.jiggleEnabled) phys.hairLeftZ else -6f) - abs(tailWaveL) * 0.45f)
    }
    val tailLB = FloatArray(16).also {
        Mat4.copy(tailLA, it)
        Mat4.translate(it, -0.142f, -0.365f, -0.115f)
        Mat4.rotateX(it, hairBack * 0.6f + sin(t * 2.8f - 0.6f) * 8f + phys.hairLeftX * 0.65f)
        Mat4.rotateZ(it, -tailWaveL * 0.8f + phys.hairLeftZ * 0.35f)
    }
    val tailRA = FloatArray(16).also {
        Mat4.copy(head, it)
        Mat4.translate(it, 0.208f, 0.295f, -0.072f)
        Mat4.rotateX(it, hairBack + tailWaveR * 0.4f + phys.hairRightX * 0.55f)
        Mat4.rotateZ(it, (if (s.jiggleEnabled) phys.hairRightZ else 6f) + abs(tailWaveR) * 0.45f)
    }
    val tailRB = FloatArray(16).also {
        Mat4.copy(tailRA, it)
        Mat4.translate(it, 0.142f, -0.365f, -0.115f)
        Mat4.rotateX(it, hairBack * 0.6f + sin(t * 2.8f + 0.2f) * 8f + phys.hairRightX * 0.65f)
        Mat4.rotateZ(it, tailWaveR * 0.8f + phys.hairRightZ * 0.35f)
    }

    // Arm kinematics
    val isMora = s.character == RigCharacterType.MORA_ANIME_3D
    val shX = if (isMora) 0.195f else 0.375f
    val shY = if (isMora) 0.425f else 0.455f

    fun armAngles(isLeft: Boolean): Triple<Float, Float, Float> { // (pitchX, rollZ, elbowBendX)
        val side = if (isLeft) -1f else 1f
        if (useCatalogCurves) {
            val phaseOffset = if (isLeft) 0f else PI.toFloat()
            val sw = sin(ph + phaseOffset)
            return if (isLeft) {
                Triple(def.armLX + sw * def.armLSwing, side * (def.armLZ + breath * 1.5f), def.elbowL)
            } else {
                Triple(def.armRX + sw * def.armRSwing, side * (def.armRZ + breath * 1.5f), def.elbowR)
            }
        }
        return when (clip) {
            SidekickAnimClip.WALK -> {
                val sw = sin(ph) * (if (isLeft) 1f else -1f)
                Triple(sw * 28f, side * 10f, -18f - max(0f, sw) * 20f)
            }
            SidekickAnimClip.RUN, SidekickAnimClip.CHARGE_CHIBI -> {
                val sw = sin(ph) * (if (isLeft) 1f else -1f)
                Triple(sw * 52f - 10f, side * 16f, -68f)
            }
            SidekickAnimClip.WAVE -> if (!isLeft) {
                Triple(-16f, 138f + sin(t * 10f) * 18f, -24f)
            } else {
                Triple(4f, -12f, -14f)
            }
            SidekickAnimClip.TALK -> {
                val g = sin(t * 4.8f + if (isLeft) 0f else 1.7f)
                Triple(-22f - g * 14f, side * (16f + abs(g) * 6f), -44f - abs(g) * 20f)
            }
            SidekickAnimClip.DANCE -> {
                val pump = sin(ph + if (isLeft) 0f else PI.toFloat())
                Triple(-40f, side * (95f + pump * 36f), -35f)
            }
            SidekickAnimClip.JUMP -> Triple(-25f, side * 132f, -18f)
            SidekickAnimClip.SIT_DOCK -> Triple(-12f, side * 18f, -22f)
            else -> Triple(breath * 2.5f, side * (12f + breath * 2f), -12f)
        }
    }

    val (lAX, lAZ, lEB) = armAngles(true)
    val (rAX, rAZ, rEB) = armAngles(false)

    // Blend idle shoulder-wipe gesture smoothly on top of relaxed idle stance
    val finalLAX = lAX * (1f - idleWipeRightShW) + (-62f + wipeScrub * 8f) * idleWipeRightShW
    val finalLAZ = lAZ * (1f - idleWipeRightShW) + (28f + wipeScrub * 4f) * idleWipeRightShW
    val finalLEB = lEB * (1f - idleWipeRightShW) + (-114f + wipeScrub * 10f) * idleWipeRightShW
    val finalLRoll = 36f * idleWipeRightShW

    val finalRAX = rAX * (1f - idleWipeLeftShW) + (-62f + wipeScrub * 8f) * idleWipeLeftShW
    val finalRAZ = rAZ * (1f - idleWipeLeftShW) + (-28f - wipeScrub * 4f) * idleWipeLeftShW
    val finalREB = rEB * (1f - idleWipeLeftShW) + (-114f + wipeScrub * 10f) * idleWipeLeftShW
    val finalRRoll = -36f * idleWipeLeftShW

    val uArmL = FloatArray(16).also {
        Mat4.copy(torso, it)
        Mat4.translate(it, -shX, shY, 0f)
        Mat4.rotateX(it, finalLAX)
        Mat4.rotateZ(it, finalLAZ)
    }
    val fArmL = FloatArray(16).also {
        Mat4.copy(uArmL, it)
        Mat4.translate(it, 0f, -0.25f, 0f)
        Mat4.rotateX(it, finalLEB)
        if (abs(finalLRoll) > 0.1f) Mat4.rotateZ(it, finalLRoll)
    }
    val uArmR = FloatArray(16).also {
        Mat4.copy(torso, it)
        Mat4.translate(it, shX, shY, 0f)
        Mat4.rotateX(it, finalRAX)
        Mat4.rotateZ(it, finalRAZ)
    }
    val fArmR = FloatArray(16).also {
        Mat4.copy(uArmR, it)
        Mat4.translate(it, 0f, -0.25f, 0f)
        Mat4.rotateX(it, finalREB)
        if (abs(finalRRoll) > 0.1f) Mat4.rotateZ(it, finalRRoll)
    }

    // Leg kinematics (SIT_DOCK genuinely bends knees 90° and dangles shins DOWN!)
    val hipX = if (isMora) 0.095f else 0.138f
    val hipY = if (isMora) -0.02f else -0.03f

    fun legAngles(isLeft: Boolean): Pair<Float, Float> { // (hipX, kneeBendX)
        val sw = sin(ph) * (if (isLeft) -1f else 1f)
        if (useCatalogCurves) {
            val base = if (isLeft) def.legLBase else def.legRBase
            return Pair(base + sw * def.legSwing, def.kneeBase + max(0f, sw) * def.kneeSwing)
        }
        return when (clip) {
            SidekickAnimClip.SIT_DOCK -> {
                val kick = sin(t * 2.9f + if (isLeft) 0f else PI.toFloat()) * 16f
                Pair(-88f, 86f + kick)
            }
            SidekickAnimClip.WALK -> Pair(sw * 28f, max(0f, sw) * 32f)
            SidekickAnimClip.RUN, SidekickAnimClip.CHARGE_CHIBI -> Pair(sw * 52f, max(0f, sw) * 58f + 12f)
            SidekickAnimClip.JUMP -> Pair(-28f, 44f)
            SidekickAnimClip.DANCE -> Pair(sw * 14f, max(0f, sw) * 20f)
            else -> Pair(0f, 0f)
        }
    }
    val (lHX, lKB) = legAngles(true)
    val (rHX, rKB) = legAngles(false)

    val thighL = FloatArray(16).also {
        Mat4.copy(root, it)
        Mat4.translate(it, -hipX, hipY, 0f)
        Mat4.rotateX(it, lHX)
        if (clip == SidekickAnimClip.DANCE) Mat4.rotateZ(it, -5f)
    }
    val calfL = FloatArray(16).also {
        Mat4.copy(thighL, it)
        Mat4.translate(it, 0f, -0.385f, 0f)
        Mat4.rotateX(it, lKB)
    }
    val thighR = FloatArray(16).also {
        Mat4.copy(root, it)
        Mat4.translate(it, hipX, hipY, 0f)
        Mat4.rotateX(it, rHX)
        if (clip == SidekickAnimClip.DANCE) Mat4.rotateZ(it, 5f)
    }
    val calfR = FloatArray(16).also {
        Mat4.copy(thighR, it)
        Mat4.translate(it, 0f, -0.385f, 0f)
        Mat4.rotateX(it, rKB)
    }

    return RigPoseFrame(
        rootMat = root, torsoMat = torso, bustMat = bustMat, skirtMat = skirt, headMat = head, mouthMat = mouthMat,
        mouthOpenAmt = talkEnergy, isBlinking = isBlinking,
        tailLA = tailLA, tailLB = tailLB, tailRA = tailRA, tailRB = tailRB,
        uArmL = uArmL, fArmL = fArmL, uArmR = uArmR, fArmR = fArmR,
        thighL = thighL, calfL = calfL, thighR = thighR, calfR = calfR,
        isChibi = isChibi, jumpLift = jumpLift, effectiveClip = clip
    )
}

/**
 * Hardware-accelerated GPU OpenGL ES 2.0 transparent 3D Character Renderer (zero images!).
 * Uses Genshin/Unreal-style ramped toon cel-shading, warm skin shadow shift,
 * silky anisotropic hair angel-ring highlights, Blinn-Phong specular, Fresnel rim glow & emissives.
 */
@Composable
fun Sidekick3dRigCanvas(
    character: RigCharacterType,
    animClip: SidekickAnimClip,
    modifier: Modifier = Modifier,
    yawOverrideDeg: Float = 0f,
    autoSpin: Boolean = false,
    facingLeft: Boolean = false,
    isSpeaking: Boolean = false,
    mouthOpen: Float = 0f,
    mouthViseme: MouthViseme = MouthViseme.SMILE,
    happyPulse: Boolean = false,
    isCharging: Boolean = false,
    showGroundShadow: Boolean = true,
    accentColor: Color = if (character == RigCharacterType.MORA_ANIME_3D) Color(0xFFFF2D55) else Color(0xFF38BDF8),
    moraSkin: MoraSkin = MoraSkin.SILVER_WUTHERING,
    animDefId: String? = null,
    jiggleEnabled: Boolean = true,
    jigglePulseSeq: Int = 0
) {
    val isPreview = LocalInspectionMode.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var glFailed by remember { mutableStateOf(false) }
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> false
                else -> isResumed
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val stateRef = remember {
        AtomicReference(
            RigRenderState(
                character, animClip, yawOverrideDeg, autoSpin, facingLeft,
                isSpeaking, mouthOpen, mouthViseme, happyPulse, isCharging,
                accentColor.red, accentColor.green, accentColor.blue,
                moraSkin, animDefId, jiggleEnabled, jigglePulseSeq
            )
        )
    }
    stateRef.set(
        RigRenderState(
            character, animClip, yawOverrideDeg, autoSpin, facingLeft,
            isSpeaking, mouthOpen, mouthViseme, happyPulse, isCharging,
            accentColor.red, accentColor.green, accentColor.blue,
            moraSkin, animDefId, jiggleEnabled, jigglePulseSeq
        )
    )

    val glowColor = if (animClip == SidekickAnimClip.CHARGE_CHIBI || isCharging) Color(0xFF34C759) else accentColor
    val isFxAnimated = isSpeaking || animClip == SidekickAnimClip.TALK || animClip == SidekickAnimClip.CHARGE_CHIBI || isCharging || animClip == SidekickAnimClip.JUMP
    val showFxOverlay = isFxAnimated || animClip == SidekickAnimClip.SIT_DOCK || showGroundShadow

    Box(modifier = modifier.fillMaxSize()) {
        // Soft ambient rim glow, ground contact shadow, voice waveform ring & charging speed-lines FX
        if (showFxOverlay) {
            var fxClock by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(isPreview, isResumed, isFxAnimated) {
                if (isPreview || !isResumed || !isFxAnimated) return@LaunchedEffect
                var start = -1L
                while (true) {
                    withFrameNanos { n ->
                        if (start < 0L) start = n
                        fxClock = (n - start) / 1_000_000_000f
                    }
                }
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val minDim = min(size.width, size.height)
                if (minDim <= 4f) return@Canvas
                val cx = size.width * 0.5f
                val cy = size.height * 0.50f
                val isChibi = animClip == SidekickAnimClip.CHARGE_CHIBI || isCharging

                // Ambient volumetric backlight glow behind the real 3D mesh
                val backGlowRadius = (minDim * 0.45f).coerceAtLeast(2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            glowColor.copy(alpha = if (isChibi) 0.30f else if (isSpeaking) 0.28f else 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = backGlowRadius
                    ),
                    radius = backGlowRadius,
                    center = Offset(cx, cy)
                )

                if (showGroundShadow && animClip != SidekickAnimClip.SIT_DOCK) {
                    val shadowY = size.height * 0.90f
                    val sw = (minDim * (0.48f - if (animClip == SidekickAnimClip.JUMP) abs(sin(fxClock * 4.6f)) * 0.18f else 0f)).coerceAtLeast(4f)
                    val sh = (minDim * 0.08f).coerceAtLeast(2f)
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(glowColor.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.34f), Color.Transparent),
                            center = Offset(cx, shadowY),
                            radius = (sw * 0.62f).coerceAtLeast(2f)
                        ),
                        topLeft = Offset(cx - sw / 2f, shadowY - sh / 2f),
                        size = Size(sw, sh)
                    )
                    if (isSpeaking || animClip == SidekickAnimClip.TALK) {
                        val pulse = (fxClock * 1.9f) % 1f
                        val rw = minDim * (0.48f + pulse * 0.34f)
                        val rh = minDim * 0.10f
                        drawOval(
                            color = glowColor.copy(alpha = (1f - pulse) * 0.55f),
                            topLeft = Offset(cx - rw / 2f, shadowY - rh / 2f),
                            size = Size(rw, rh),
                            style = Stroke(width = 2.4f)
                        )
                    }
                }

                if (animClip == SidekickAnimClip.SIT_DOCK) {
                    val ledgeY = size.height * 0.54f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, glowColor.copy(0.7f), Color.White.copy(0.85f), glowColor.copy(0.7f), Color.Transparent)
                        ),
                        start = Offset(cx - minDim * 0.32f, ledgeY),
                        end = Offset(cx + minDim * 0.32f, ledgeY),
                        strokeWidth = 2.6f,
                        cap = StrokeCap.Round
                    )
                }

                if (isChibi) {
                    val dir = if (facingLeft) 1f else -1f
                    repeat(3) { i ->
                        val ly = cy + (i - 1) * minDim * 0.15f
                        val lx = cx + dir * minDim * 0.22f
                        val len = minDim * (0.14f + 0.06f * abs(sin(fxClock * 15f + i)))
                        drawLine(
                            color = (if (i == 1) Color(0xFF34C759) else Color(0xFF7DD3FC)).copy(0.74f),
                            start = Offset(lx, ly),
                            end = Offset(lx + dir * len, ly),
                            strokeWidth = 2.8f,
                            cap = StrokeCap.Round
                        )
                    }
                    repeat(4) { i ->
                        val ang = fxClock * 6.5f + i * 1.57f
                        drawCircle(
                            color = if (i % 2 == 0) Color(0xFF34C759) else Color(0xFF38BDF8),
                            radius = (3.4f + (i % 2) * 1.2f),
                            center = Offset(cx + cos(ang) * minDim * 0.34f, cy + sin(ang) * minDim * 0.15f)
                        )
                    }
                }
            }
        }

        if (!isPreview && !glFailed) {
            EglTextureView3d(
                stateRef = stateRef,
                isResumed = isResumed,
                onGlUnavailable = { glFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Lightweight decimated 3D triangle mesh fallback (ZERO images, guaranteed ANR-free!)
            Software3dMeshFallback(
                stateRef = stateRef,
                isResumed = isResumed,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun EglTextureView3d(
    stateRef: AtomicReference<RigRenderState>,
    isResumed: Boolean,
    onGlUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val holderRef = remember { AtomicReference<GlRenderThread?>(null) }
    val latestOnUnavailable by rememberUpdatedState(onGlUnavailable)

    LaunchedEffect(isResumed) {
        holderRef.get()?.setPaused(!isResumed)
    }

    DisposableEffect(Unit) {
        onDispose {
            holderRef.getAndSet(null)?.stopAndRelease()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                        holderRef.getAndSet(null)?.stopAndRelease()
                        val thread = GlRenderThread(
                            surfaceTexture = surface,
                            width = width,
                            height = height,
                            stateRef = stateRef,
                            onGlUnavailable = { latestOnUnavailable() }
                        ).apply {
                            setPaused(!isResumed)
                        }
                        holderRef.set(thread)
                        thread.start()
                    }

                    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                        holderRef.get()?.resize(width, height)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        holderRef.getAndSet(null)?.stopAndRelease()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

private class GpuMeshHandle(
    val vboId: Int,
    val iboId: Int,
    val indexCount: Int
)

/**
 * Dedicated EGL14 + GLES20 rendering thread drawing sculpted Mora / Roblox 3D meshes
 * into a transparent TextureView using per-context GPU VBOs/IBOs (100% thread-safe,
 * zero CPU->GPU copies per frame, zero image dependencies).
 */
private class GlRenderThread(
    private val surfaceTexture: SurfaceTexture,
    @Volatile private var width: Int,
    @Volatile private var height: Int,
    private val stateRef: AtomicReference<RigRenderState>,
    private val onGlUnavailable: () -> Unit
) : Thread("Voidy3dGlThread") {
    private val running = AtomicBoolean(true)
    private val paused = AtomicBoolean(false)
    private val reportedFallback = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    fun setPaused(isPaused: Boolean) {
        paused.set(isPaused)
    }

    fun resize(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
    }

    fun stopAndRelease() {
        running.set(false)
        interrupt()
        runCatching { join(80) }
    }

    private fun reportUnavailable() {
        if (reportedFallback.compareAndSet(false, true) && running.get()) {
            mainHandler.post { onGlUnavailable() }
        }
    }

    private fun chooseEglConfig(eglDisplay: EGLDisplay): EGLConfig? {
        val preferred = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_NONE
        )
        val fallback = intArrayOf(
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_RED_SIZE, 5,
            EGL14.EGL_GREEN_SIZE, 6,
            EGL14.EGL_BLUE_SIZE, 5,
            EGL14.EGL_ALPHA_SIZE, 0,
            EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numCfg = IntArray(1)
        if (EGL14.eglChooseConfig(eglDisplay, preferred, 0, configs, 0, 1, numCfg, 0) && numCfg[0] > 0 && configs[0] != null) {
            return configs[0]
        }
        if (EGL14.eglChooseConfig(eglDisplay, fallback, 0, configs, 0, 1, numCfg, 0) && numCfg[0] > 0 && configs[0] != null) {
            return configs[0]
        }
        return null
    }

    override fun run() {
        var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
        var program = 0
        var outlineProgram = 0
        val gpuCache = HashMap<Mesh3d, GpuMeshHandle>(32)
        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
                reportUnavailable(); return
            }
            val vers = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, vers, 0, vers, 1)) {
                reportUnavailable(); return
            }
            val config = chooseEglConfig(eglDisplay)
            if (config == null) {
                Log.e(TAG, "No compatible EGLConfig found for OpenGL ES 2.0")
                reportUnavailable(); return
            }
            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                Log.e(TAG, "eglCreateContext failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
                reportUnavailable(); return
            }
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surfaceTexture, intArrayOf(EGL14.EGL_NONE), 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e(TAG, "eglCreateWindowSurface failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
                reportUnavailable(); return
            }
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                Log.e(TAG, "eglMakeCurrent failed: 0x${Integer.toHexString(EGL14.eglGetError())}")
                reportUnavailable(); return
            }

            program = createShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            outlineProgram = createShaderProgram(OUTLINE_VERTEX_SHADER, OUTLINE_FRAGMENT_SHADER)
            if (program == 0) {
                reportUnavailable(); return
            }
            val locPos = GLES20.glGetAttribLocation(program, "aPos")
            val locNorm = GLES20.glGetAttribLocation(program, "aNormal")
            val locCol = GLES20.glGetAttribLocation(program, "aColor")
            val locMat = GLES20.glGetAttribLocation(program, "aMatType")
            val locMvp = GLES20.glGetUniformLocation(program, "uMvp")
            val locModel = GLES20.glGetUniformLocation(program, "uModel")
            val locRimCol = GLES20.glGetUniformLocation(program, "uRimColor")

            val outPos = if (outlineProgram != 0) GLES20.glGetAttribLocation(outlineProgram, "aPos") else -1
            val outNorm = if (outlineProgram != 0) GLES20.glGetAttribLocation(outlineProgram, "aNormal") else -1
            val outCol = if (outlineProgram != 0) GLES20.glGetAttribLocation(outlineProgram, "aColor") else -1
            val outMvp = if (outlineProgram != 0) GLES20.glGetUniformLocation(outlineProgram, "uMvp") else -1
            val outWidth = if (outlineProgram != 0) GLES20.glGetUniformLocation(outlineProgram, "uOutlineWidth") else -1

            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthFunc(GLES20.GL_LEQUAL)
            GLES20.glEnable(GLES20.GL_CULL_FACE)
            GLES20.glCullFace(GLES20.GL_BACK)
            GLES20.glClearColor(0f, 0f, 0f, 0f)

            val proj = FloatArray(16)
            val view = FloatArray(16)
            val vp = FloatArray(16)
            val mvp = FloatArray(16)
            Mat4.lookAt(view, 0f, 0.18f, 3.68f, 0f, 0.12f, 0f, 0f, 1f, 0f)

            val roblox = SidekickMeshLibrary.roblox
            val physics = SidekickPhysicsSolver()
            var lastFrameNs = 0L
            var lastPulseSeq = stateRef.get().jigglePulseSeq
            var lastHappy = stateRef.get().happyPulse
            val startNs = System.nanoTime()

            fun getOrUploadGpuMesh(mesh: Mesh3d): GpuMeshHandle? {
                gpuCache[mesh]?.let { return it }
                if (mesh.vertexCount <= 0 || mesh.vertexCount > 32767 || mesh.indices.isEmpty()) {
                    return null
                }
                val ids = IntArray(2)
                GLES20.glGenBuffers(2, ids, 0)
                if (ids[0] == 0 || ids[1] == 0) {
                    return null
                }
                synchronized(mesh) {
                    val vb = mesh.vertexBuffer
                    vb.position(0)
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
                    GLES20.glBufferData(
                        GLES20.GL_ARRAY_BUFFER,
                        mesh.vertexData.size * 4,
                        vb,
                        GLES20.GL_STATIC_DRAW
                    )
                    val ib = mesh.indexBuffer
                    ib.position(0)
                    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ids[1])
                    GLES20.glBufferData(
                        GLES20.GL_ELEMENT_ARRAY_BUFFER,
                        mesh.indices.size * 2,
                        ib,
                        GLES20.GL_STATIC_DRAW
                    )
                }
                val handle = GpuMeshHandle(ids[0], ids[1], mesh.indices.size)
                gpuCache[mesh] = handle
                return handle
            }

            fun drawMesh(mesh: Mesh3d, model: FloatArray) {
                val handle = getOrUploadGpuMesh(mesh) ?: return
                Mat4.multiply(mvp, vp, model)
                GLES20.glUniformMatrix4fv(locMvp, 1, false, mvp, 0)
                GLES20.glUniformMatrix4fv(locModel, 1, false, model, 0)

                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, handle.vboId)
                GLES20.glVertexAttribPointer(locPos, 3, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 0)
                GLES20.glVertexAttribPointer(locNorm, 3, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 12)
                GLES20.glVertexAttribPointer(locCol, 3, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 24)
                GLES20.glVertexAttribPointer(locMat, 1, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 36)

                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, handle.iboId)
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, handle.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
            }

            fun drawOutline(mesh: Mesh3d, model: FloatArray, widthWorld: Float) {
                if (outlineProgram == 0 || outPos < 0 || outNorm < 0 || outCol < 0) return
                val handle = getOrUploadGpuMesh(mesh) ?: return
                Mat4.multiply(mvp, vp, model)
                GLES20.glUniformMatrix4fv(outMvp, 1, false, mvp, 0)
                GLES20.glUniform1f(outWidth, widthWorld)

                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, handle.vboId)
                GLES20.glVertexAttribPointer(outPos, 3, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 0)
                GLES20.glVertexAttribPointer(outNorm, 3, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 12)
                GLES20.glVertexAttribPointer(outCol, 3, GLES20.GL_FLOAT, false, Mesh3d.STRIDE_BYTES, 24)

                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, handle.iboId)
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, handle.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
            }

            while (running.get()) {
                val w = width
                val h = height
                if (paused.get() || w <= 1 || h <= 1) {
                    lastFrameNs = 0L
                    sleep(32L)
                    continue
                }
                val frameStart = System.nanoTime()
                val dtSec = if (lastFrameNs == 0L) 0.016f else ((frameStart - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastFrameNs = frameStart
                GLES20.glViewport(0, 0, w, h)
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

                val aspect = w.toFloat() / h.toFloat()
                Mat4.perspective(proj, 33f, aspect, 0.4f, 18f)
                Mat4.multiply(vp, proj, view)

                val t = (frameStart - startNs) / 1_000_000_000f
                val st = stateRef.get()
                if (st.jiggleEnabled) {
                    if (st.jigglePulseSeq != lastPulseSeq) {
                        lastPulseSeq = st.jigglePulseSeq
                        physics.applyTouchImpulse(1.25f)
                    } else if (st.happyPulse && !lastHappy) {
                        physics.applyTouchImpulse(1.0f)
                    }
                } else {
                    physics.reset()
                    lastPulseSeq = st.jigglePulseSeq
                }
                lastHappy = st.happyPulse
                val pose = computePoseFrame(st, t, physics, dtSec)

                GLES20.glUseProgram(program)
                GLES20.glEnableVertexAttribArray(locPos)
                GLES20.glEnableVertexAttribArray(locNorm)
                GLES20.glEnableVertexAttribArray(locCol)
                GLES20.glEnableVertexAttribArray(locMat)

                val rimR = if (pose.isChibi) 0.20f else st.accentR
                val rimG = if (pose.isChibi) 0.78f else st.accentG
                val rimB = if (pose.isChibi) 0.35f else st.accentB
                GLES20.glUniform3f(locRimCol, rimR, rimG, rimB)

                if (st.character == RigCharacterType.MORA_ANIME_3D) {
                    val mora = SidekickMeshLibrary.moraFor(st.moraSkin)
                    drawMesh(mora.torso, pose.torsoMat)
                    drawMesh(mora.bust, pose.bustMat)
                    GLES20.glDisable(GLES20.GL_CULL_FACE) // waist drape / skirt visible inside & out
                    drawMesh(mora.skirt, pose.skirtMat)
                    GLES20.glEnable(GLES20.GL_CULL_FACE)
                    drawMesh(mora.head, pose.headMat)
                    if (pose.isBlinking) {
                        drawMesh(mora.eyelidsBlink, pose.headMat)
                    } else {
                        drawMesh(mora.eyesOpen, pose.headMat)
                    }
                    if (pose.mouthOpenAmt > 0.14f) {
                        drawMesh(mora.mouthOpenCavity, pose.mouthMat)
                    } else {
                        drawMesh(mora.mouthSmile, pose.headMat)
                    }
                    drawMesh(mora.twinTailLeftA, pose.tailLA)
                    drawMesh(mora.twinTailLeftB, pose.tailLB)
                    drawMesh(mora.twinTailRightA, pose.tailRA)
                    drawMesh(mora.twinTailRightB, pose.tailRB)
                    drawMesh(mora.upperArmL, pose.uArmL)
                    drawMesh(mora.forearmL, pose.fArmL)
                    drawMesh(mora.upperArmR, pose.uArmR)
                    drawMesh(mora.forearmR, pose.fArmR)
                    drawMesh(mora.thighL, pose.thighL)
                    drawMesh(mora.calfBootL, pose.calfL)
                    drawMesh(mora.thighR, pose.thighR)
                    drawMesh(mora.calfBootR, pose.calfR)

                    // Classic 3D anime inverted-hull colored lineart outline pass!
                    if (outlineProgram != 0) {
                        GLES20.glUseProgram(outlineProgram)
                        GLES20.glEnableVertexAttribArray(outPos)
                        GLES20.glEnableVertexAttribArray(outNorm)
                        GLES20.glEnableVertexAttribArray(outCol)
                        GLES20.glCullFace(GLES20.GL_FRONT)
                        drawOutline(mora.torso, pose.torsoMat, 0.0040f)
                        drawOutline(mora.bust, pose.bustMat, 0.0036f)
                        drawOutline(mora.skirt, pose.skirtMat, 0.0030f)
                        drawOutline(mora.head, pose.headMat, 0.0036f)
                        drawOutline(mora.twinTailLeftA, pose.tailLA, 0.0035f)
                        drawOutline(mora.twinTailLeftB, pose.tailLB, 0.0032f)
                        drawOutline(mora.twinTailRightA, pose.tailRA, 0.0035f)
                        drawOutline(mora.twinTailRightB, pose.tailRB, 0.0032f)
                        drawOutline(mora.upperArmL, pose.uArmL, 0.0036f)
                        drawOutline(mora.forearmL, pose.fArmL, 0.0038f)
                        drawOutline(mora.upperArmR, pose.uArmR, 0.0036f)
                        drawOutline(mora.forearmR, pose.fArmR, 0.0038f)
                        drawOutline(mora.thighL, pose.thighL, 0.0040f)
                        drawOutline(mora.calfBootL, pose.calfL, 0.0040f)
                        drawOutline(mora.thighR, pose.thighR, 0.0040f)
                        drawOutline(mora.calfBootR, pose.calfR, 0.0040f)
                        GLES20.glCullFace(GLES20.GL_BACK)
                        GLES20.glDisableVertexAttribArray(outPos)
                        GLES20.glDisableVertexAttribArray(outNorm)
                        GLES20.glDisableVertexAttribArray(outCol)
                    }
                } else {
                    drawMesh(roblox.torso, pose.torsoMat)
                    drawMesh(roblox.head, pose.headMat)
                    if (pose.isBlinking) {
                        drawMesh(roblox.eyelidsBlink, pose.headMat)
                    } else {
                        drawMesh(roblox.eyesOpen, pose.headMat)
                    }
                    if (pose.mouthOpenAmt > 0.14f) {
                        drawMesh(roblox.mouthOpenCavity, pose.mouthMat)
                    } else {
                        drawMesh(roblox.mouthSmile, pose.headMat)
                    }
                    drawMesh(roblox.armL, pose.uArmL)
                    drawMesh(roblox.armR, pose.uArmR)
                    drawMesh(roblox.legL, pose.thighL)
                    drawMesh(roblox.legR, pose.thighR)

                    if (outlineProgram != 0) {
                        GLES20.glUseProgram(outlineProgram)
                        GLES20.glEnableVertexAttribArray(outPos)
                        GLES20.glEnableVertexAttribArray(outNorm)
                        GLES20.glEnableVertexAttribArray(outCol)
                        GLES20.glCullFace(GLES20.GL_FRONT)
                        drawOutline(roblox.torso, pose.torsoMat, 0.0052f)
                        drawOutline(roblox.head, pose.headMat, 0.0048f)
                        drawOutline(roblox.armL, pose.uArmL, 0.0048f)
                        drawOutline(roblox.armR, pose.uArmR, 0.0048f)
                        drawOutline(roblox.legL, pose.thighL, 0.0050f)
                        drawOutline(roblox.legR, pose.thighR, 0.0050f)
                        GLES20.glCullFace(GLES20.GL_BACK)
                        GLES20.glDisableVertexAttribArray(outPos)
                        GLES20.glDisableVertexAttribArray(outNorm)
                        GLES20.glDisableVertexAttribArray(outCol)
                    }
                }

                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)

                if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                    val err = EGL14.eglGetError()
                    Log.w(TAG, "eglSwapBuffers failed: 0x${Integer.toHexString(err)}")
                    if (err == EGL14.EGL_CONTEXT_LOST) {
                        reportUnavailable()
                        break
                    }
                }

                // 120 FPS target for active clips, smooth 60 FPS for calm idle to save battery & RAM thermals
                val highMotion = pose.isChibi || st.autoSpin || st.isSpeaking ||
                    pose.effectiveClip == SidekickAnimClip.DANCE ||
                    pose.effectiveClip == SidekickAnimClip.RUN ||
                    pose.effectiveClip == SidekickAnimClip.SPIN
                val targetMs = if (highMotion) 8L else 16L
                val elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L
                val sleepMs = (targetMs - elapsedMs).coerceAtLeast(2L)
                sleep(sleepMs)
            }
        } catch (_: InterruptedException) {
            // Normal exit
        } catch (t: Throwable) {
            Log.e(TAG, "GL render loop error", t)
            reportUnavailable()
        } finally {
            runCatching {
                if (gpuCache.isNotEmpty()) {
                    val bufIds = IntArray(gpuCache.size * 2)
                    var idx = 0
                    gpuCache.values.forEach {
                        bufIds[idx++] = it.vboId
                        bufIds[idx++] = it.iboId
                    }
                    GLES20.glDeleteBuffers(bufIds.size, bufIds, 0)
                    gpuCache.clear()
                }
                if (program != 0) GLES20.glDeleteProgram(program)
                if (outlineProgram != 0) GLES20.glDeleteProgram(outlineProgram)
                if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
                    EGL14.eglTerminate(eglDisplay)
                }
            }
        }
    }

    private fun createShaderProgram(vsSrc: String, fsSrc: String): Int {
        fun compile(type: Int, src: String): Int {
            val s = GLES20.glCreateShader(type)
            if (s == 0) return 0
            GLES20.glShaderSource(s, src)
            GLES20.glCompileShader(s)
            val ok = IntArray(1)
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
            if (ok[0] == 0) {
                val info = GLES20.glGetShaderInfoLog(s)
                Log.e(TAG, "Shader compile failed (type=$type): $info")
                GLES20.glDeleteShader(s)
                return 0
            }
            return s
        }
        val vs = compile(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        if (vs == 0 || fs == 0) {
            if (vs != 0) GLES20.glDeleteShader(vs)
            if (fs != 0) GLES20.glDeleteShader(fs)
            return 0
        }
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, linked, 0)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        if (linked[0] == 0) {
            Log.e(TAG, "Program link failed: ${GLES20.glGetProgramInfoLog(prog)}")
            GLES20.glDeleteProgram(prog)
            return 0
        }
        return prog
    }

    companion object {
        private const val TAG = "Voidy3dGl"

        // Valid GLSL ES 1.00 (OpenGL ES 2.0) Anime Cel-PBR Vertex Shader
        // NOTE: Upper 3x3 extracted explicitly from uModel columns — mat3(mat4) is GLSL ES 3.00 only!
        internal const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute float aMatType;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec3 vColor;
            varying float vMat;
            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                mat3 normMat = mat3(
                    uModel[0].xyz,
                    uModel[1].xyz,
                    uModel[2].xyz
                );
                vec3 rawN = normMat * aNormal;
                float nLen = length(rawN);
                vNormal = (nLen > 0.0001) ? (rawN / nLen) : vec3(0.0, 0.0, 1.0);
                vColor = aColor;
                vMat = aMatType;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        // Valid GLSL ES 1.00 Inverted-Hull Colored Anime Outline Shaders
        internal const val OUTLINE_VERTEX_SHADER = """
            uniform mat4 uMvp;
            uniform float uOutlineWidth;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            varying vec3 vColor;
            void main() {
                float nLen = length(aNormal);
                vec3 n = (nLen > 0.0001) ? (aNormal / nLen) : vec3(0.0, 0.0, 1.0);
                vec3 extruded = aPos + n * uOutlineWidth;
                vColor = aColor;
                gl_Position = uMvp * vec4(extruded, 1.0);
            }
        """

        internal const val OUTLINE_FRAGMENT_SHADER = """
            precision mediump float;
            varying vec3 vColor;
            void main() {
                // Soft colored anime ink (rose-plum/charcoal tinted by surface color, exact illustration lineart feel!)
                vec3 inkBase = vec3(0.22, 0.14, 0.19);
                vec3 tinted = mix(inkBase, vColor * 0.44, 0.42);
                gl_FragColor = vec4(clamp(tinted, 0.0, 1.0), 1.0);
            }
        """

        // Valid GLSL ES 1.00 Fragment Shader tuned for crisp luminous pastel anime cel-shading
        internal const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uRimColor;
            varying vec3 vNormal;
            varying vec3 vWorldPos;
            varying vec3 vColor;
            varying float vMat;

            vec3 safeNorm(vec3 v, vec3 fallback) {
                float len = length(v);
                return (len > 0.0001) ? (v / len) : fallback;
            }

            void main() {
                vec3 N = safeNorm(vNormal, vec3(0.0, 0.0, 1.0));
                vec3 V = safeNorm(vec3(0.0, 0.18, 3.68) - vWorldPos, vec3(0.0, 0.0, 1.0));
                vec3 L = safeNorm(vec3(-0.32, 0.68, 0.78), vec3(0.0, 1.0, 0.0));
                vec3 L2 = safeNorm(vec3(0.65, 0.35, -0.45), vec3(0.0, 0.0, -1.0));
                vec3 H = safeNorm(L + V, vec3(0.0, 0.0, 1.0));

                float ndl = max(dot(N, L), 0.0);
                float ndlFill = max(dot(N, L2), 0.0);
                float ndv = max(dot(N, V), 0.0);
                float fresnel = pow(max(1.0 - ndv, 0.0001), 3.0);

                // Emissive tiny throat gem & eye catchlights
                if (vMat > 3.5 && vMat < 4.5) {
                    vec3 em = vColor * (1.06 + 0.14 * fresnel);
                    gl_FragColor = vec4(clamp(em, 0.0, 1.0), 1.0);
                    return;
                }

                // Vivid self-lit anime eyes with crisp specular dot
                if (vMat > 4.5) {
                    float eyeSpec = pow(max(dot(N, H), 0.0001), 52.0) * 0.36;
                    vec3 col = vColor * 1.02 + vec3(eyeSpec);
                    gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
                    return;
                }

                // Airy 2-tone anime illustration cel-shading (keeps white hair & white bodysuit luminous!)
                float toon = smoothstep(0.08, 0.22, ndl) * 0.72 + ndl * 0.28;
                vec3 shadowTint;
                if (vMat < 0.5) {
                    // Skin: delicate warm peach-rose shadow
                    shadowTint = vec3(0.95, 0.81, 0.82);
                } else if (vMat < 1.5) {
                    // Hair: soft cool periwinkle-silver shadow (no muddy dark gray!)
                    shadowTint = vec3(0.84, 0.86, 0.94);
                } else if (vMat < 2.5) {
                    // Cloth: clean cool lilac-white shadow
                    shadowTint = vec3(0.82, 0.83, 0.91);
                } else {
                    // Glossy armor / shorts / horns
                    shadowTint = vec3(0.74, 0.72, 0.82);
                }
                vec3 lit = mix(vColor * shadowTint, vColor * 1.03, toon);

                // Soft sky bounce fill
                lit += vColor * vec3(0.10, 0.12, 0.16) * ndlFill * 0.32;

                // Silky anisotropic anime hair angel-ring halo highlight
                if (vMat > 0.5 && vMat < 1.5) {
                    float band = 1.0 - abs(dot(N, safeNorm(vec3(0.0, 0.76, 0.58), vec3(0.0, 1.0, 0.0))) - 0.64) * 5.6;
                    float angelRing = pow(max(band, 0.0001), 3.0) * (0.45 + 0.55 * ndl);
                    lit += vec3(1.0, 0.97, 0.99) * angelRing * 0.34;
                }

                // Crisp studio specular on armor, boots, gauntlets & vinyl R15
                if (vMat > 2.5 && vMat < 3.5) {
                    float spec = pow(max(dot(N, H), 0.0001), 24.0);
                    lit += vec3(1.0, 0.98, 1.0) * spec * 0.28;
                }

                // Delicate clean silver-white rim light (never muddies white hair with neon red!)
                lit += mix(vec3(1.0, 0.96, 0.98), uRimColor, 0.14) * fresnel * 0.18;

                gl_FragColor = vec4(clamp(lit, 0.0, 1.0), 1.0);
            }
        """
    }
}

private class FallbackTri(
    var z: Float = 0f,
    var x0: Float = 0f,
    var y0: Float = 0f,
    var x1: Float = 0f,
    var y1: Float = 0f,
    var x2: Float = 0f,
    var y2: Float = 0f,
    var col: Color = Color.White
)

/**
 * Ultra-lightweight, decimated Z-sorted 3D Triangle Mesh fallback used ONLY when EGL is
 * unavailable (e.g. Compose Preview / Robolectric JVM tests / legacy software-only GPUs).
 * Caps triangles at <= 280 and throttles to ~24 FPS so the main UI thread never ANRs!
 */
@Composable
private fun Software3dMeshFallback(
    stateRef: AtomicReference<RigRenderState>,
    isResumed: Boolean,
    modifier: Modifier = Modifier
) {
    val isPreview = LocalInspectionMode.current
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPreview, isResumed) {
        if (isPreview || !isResumed) return@LaunchedEffect
        var startNs = -1L
        var lastTickNs = -1L
        while (true) {
            withFrameNanos { n ->
                if (startNs < 0L) startNs = n
                if (lastTickNs < 0L || (n - lastTickNs) >= 42_000_000L) {
                    lastTickNs = n
                    clock = (n - startNs) / 1_000_000_000f
                }
            }
        }
    }

    val proj = remember { FloatArray(16) }
    val view = remember { FloatArray(16) }
    val vp = remember { FloatArray(16) }
    val mvp = remember { FloatArray(16) }
    val triPool = remember { ArrayList<FallbackTri>(320) }
    val scratchPath = remember { Path() }
    val light = remember { Vec3f(-0.32f, 0.68f, 0.78f).normalized() }
    val fallbackPhysics = remember { SidekickPhysicsSolver() }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 2f || size.height <= 2f) return@Canvas
        val st = stateRef.get()
        val pose = computePoseFrame(st, clock, fallbackPhysics, 0.042f)
        val aspect = (size.width / size.height.coerceAtLeast(1f))
        Mat4.perspective(proj, 33f, aspect, 0.4f, 18f)
        Mat4.lookAt(view, 0f, 0.18f, 3.68f, 0f, 0.12f, 0f, 0f, 1f, 0f)
        Mat4.multiply(vp, proj, view)

        var triCount = 0
        val maxTotalTris = 280

        fun emitMesh(mesh: Mesh3d, model: FloatArray, budget: Int) {
            if (triCount >= maxTotalTris || mesh.indices.size < 3 || budget <= 0) return
            Mat4.multiply(mvp, vp, model)
            val vd = mesh.vertexData
            val ix = mesh.indices
            val totalMeshTris = ix.size / 3
            val stepTris = max(1, totalMeshTris / budget)
            val step = stepTris * 3
            var i = 0
            while (i + 2 < ix.size && triCount < maxTotalTris) {
                val a = (ix[i].toInt() and 0xFFFF) * Mesh3d.STRIDE_FLOATS
                val b = (ix[i + 1].toInt() and 0xFFFF) * Mesh3d.STRIDE_FLOATS
                val c = (ix[i + 2].toInt() and 0xFFFF) * Mesh3d.STRIDE_FLOATS
                if (a + 9 < vd.size && b + 9 < vd.size && c + 9 < vd.size) {
                    val p0 = Mat4.projectPoint(mvp, vd[a], vd[a + 1], vd[a + 2])
                    val p1 = Mat4.projectPoint(mvp, vd[b], vd[b + 1], vd[b + 2])
                    val p2 = Mat4.projectPoint(mvp, vd[c], vd[c + 1], vd[c + 2])
                    val sx0 = (p0.x * 0.5f + 0.5f) * size.width
                    val sy0 = (0.5f - p0.y * 0.5f) * size.height
                    val sx1 = (p1.x * 0.5f + 0.5f) * size.width
                    val sy1 = (0.5f - p1.y * 0.5f) * size.height
                    val sx2 = (p2.x * 0.5f + 0.5f) * size.width
                    val sy2 = (0.5f - p2.y * 0.5f) * size.height
                    val cross = (sx1 - sx0) * (sy2 - sy0) - (sy1 - sy0) * (sx2 - sx0)
                    if (cross < 0f) {
                        val nx = (vd[a + 3] + vd[b + 3] + vd[c + 3]) / 3f
                        val ny = (vd[a + 4] + vd[b + 4] + vd[c + 4]) / 3f
                        val nz = (vd[a + 5] + vd[b + 5] + vd[c + 5]) / 3f
                        val wn = Mat4.transformNormal(model, nx, ny, nz)
                        val ndl = max(0f, wn.dot(light))
                        val toon = 0.84f + ndl * 0.20f
                        val cr = (vd[a + 6] * toon).coerceIn(0f, 1f)
                        val cg = (vd[a + 7] * toon).coerceIn(0f, 1f)
                        val cb = (vd[a + 8] * toon).coerceIn(0f, 1f)
                        val slot = if (triCount < triPool.size) {
                            triPool[triCount]
                        } else {
                            FallbackTri().also { triPool.add(it) }
                        }
                        slot.z = (p0.z + p1.z + p2.z) / 3f
                        slot.x0 = sx0; slot.y0 = sy0
                        slot.x1 = sx1; slot.y1 = sy1
                        slot.x2 = sx2; slot.y2 = sy2
                        slot.col = Color(cr, cg, cb)
                        triCount++
                    }
                }
                i += step
            }
        }

        if (st.character == RigCharacterType.MORA_ANIME_3D) {
            val m = SidekickMeshLibrary.moraFor(st.moraSkin)
            emitMesh(m.torso, pose.torsoMat, 36)
            emitMesh(m.bust, pose.bustMat, 22)
            emitMesh(m.skirt, pose.skirtMat, 28)
            emitMesh(m.head, pose.headMat, 48)
            emitMesh(if (pose.isBlinking) m.eyelidsBlink else m.eyesOpen, pose.headMat, 16)
            emitMesh(if (pose.mouthOpenAmt > 0.14f) m.mouthOpenCavity else m.mouthSmile, if (pose.mouthOpenAmt > 0.14f) pose.mouthMat else pose.headMat, 8)
            emitMesh(m.twinTailLeftA, pose.tailLA, 16)
            emitMesh(m.twinTailLeftB, pose.tailLB, 14)
            emitMesh(m.twinTailRightA, pose.tailRA, 16)
            emitMesh(m.twinTailRightB, pose.tailRB, 14)
            emitMesh(m.upperArmL, pose.uArmL, 10); emitMesh(m.forearmL, pose.fArmL, 10)
            emitMesh(m.upperArmR, pose.uArmR, 10); emitMesh(m.forearmR, pose.fArmR, 10)
            emitMesh(m.thighL, pose.thighL, 12); emitMesh(m.calfBootL, pose.calfL, 12)
            emitMesh(m.thighR, pose.thighR, 12); emitMesh(m.calfBootR, pose.calfR, 12)
        } else {
            val r = SidekickMeshLibrary.roblox
            emitMesh(r.torso, pose.torsoMat, 42)
            emitMesh(r.head, pose.headMat, 48)
            emitMesh(if (pose.isBlinking) r.eyelidsBlink else r.eyesOpen, pose.headMat, 18)
            emitMesh(if (pose.mouthOpenAmt > 0.14f) r.mouthOpenCavity else r.mouthSmile, if (pose.mouthOpenAmt > 0.14f) pose.mouthMat else pose.headMat, 10)
            emitMesh(r.armL, pose.uArmL, 30); emitMesh(r.armR, pose.uArmR, 30)
            emitMesh(r.legL, pose.thighL, 30); emitMesh(r.legR, pose.thighR, 30)
        }

        val active = triPool.subList(0, triCount)
        active.sortByDescending { it.z }
        for (i in 0 until triCount) {
            val tr = active[i]
            scratchPath.reset()
            scratchPath.moveTo(tr.x0, tr.y0)
            scratchPath.lineTo(tr.x1, tr.y1)
            scratchPath.lineTo(tr.x2, tr.y2)
            scratchPath.close()
            drawPath(scratchPath, color = tr.col, style = Fill)
        }
    }
}
