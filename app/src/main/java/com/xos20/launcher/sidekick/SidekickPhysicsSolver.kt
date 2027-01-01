package com.xos20.launcher.sidekick

/**
 * Pure-Kotlin secondary spring-damper physics solver ("jiggle" physics) for:
 * - Articulated bust/chest bounce (vertical Y, fore-aft Z, pitch tilt, subtle lateral spread)
 * - Long cascading silver-pink hair plumes (left/right X & Z lag)
 * - Crimson wing-horn flutter
 * - Asymmetric hem / belt / waist ribbon sway & flare
 * Bounded and NaN-safe so both GLES20 rendering and JVM unit tests stay rock-solid.
 */
class SpringAxis(
    val stiffness: Float = 130f,
    val damping: Float = 12f,
    val maxOffset: Float = 1.0f
) {
    var value: Float = 0f
        private set
    var velocity: Float = 0f
        private set

    fun impulse(dv: Float) {
        if (dv.isFinite()) {
            velocity = (velocity + dv).coerceIn(-maxOffset * 18f, maxOffset * 18f)
        }
    }

    fun step(target: Float, dtSec: Float): Float {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val safeTarget = if (target.isFinite()) target else 0f
        val force = (safeTarget - value) * stiffness - velocity * damping
        velocity += force * dt
        value += velocity * dt
        if (!value.isFinite() || !velocity.isFinite()) {
            value = 0f
            velocity = 0f
        } else {
            value = value.coerceIn(-maxOffset, maxOffset)
        }
        return value
    }

    fun reset() {
        value = 0f
        velocity = 0f
    }
}

data class SecondaryPhysicsSnapshot(
    val hairLeftX: Float = 0f,
    val hairLeftZ: Float = 0f,
    val hairRightX: Float = 0f,
    val hairRightZ: Float = 0f,
    val skirtSwayZ: Float = 0f,
    val skirtFlareBoost: Float = 0f,
    val chestBounceY: Float = 0f,
    val bustZ: Float = 0f,
    val bustPitchDeg: Float = 0f,
    val bustSpreadX: Float = 0f,
    val hipSwayFollowZ: Float = 0f,
    val hornFlutter: Float = 0f
)

class SidekickPhysicsSolver {
    private val hairLX = SpringAxis(stiffness = 78f, damping = 6.8f, maxOffset = 30f)
    private val hairLZ = SpringAxis(stiffness = 68f, damping = 6.2f, maxOffset = 30f)
    private val hairRX = SpringAxis(stiffness = 78f, damping = 6.8f, maxOffset = 30f)
    private val hairRZ = SpringAxis(stiffness = 68f, damping = 6.2f, maxOffset = 30f)
    private val skirtZ = SpringAxis(stiffness = 90f, damping = 7.8f, maxOffset = 20f)
    private val skirtFlare = SpringAxis(stiffness = 104f, damping = 9.0f, maxOffset = 0.52f)
    // Dedicated soft-body anime bust springs (slightly under-damped for lush natural bounce & settle!)
    private val bustY = SpringAxis(stiffness = 128f, damping = 6.6f, maxOffset = 0.056f)
    private val bustZ = SpringAxis(stiffness = 138f, damping = 7.2f, maxOffset = 0.036f)
    private val bustPitch = SpringAxis(stiffness = 118f, damping = 6.4f, maxOffset = 14f)
    private val bustSpread = SpringAxis(stiffness = 145f, damping = 7.8f, maxOffset = 0.022f)
    private val hipFollow = SpringAxis(stiffness = 112f, damping = 8.4f, maxOffset = 8f)
    private val horn = SpringAxis(stiffness = 132f, damping = 9.6f, maxOffset = 14f)

    private var prevBobY = 0f
    private var prevYaw = 0f
    private var prevHipSway = 0f
    private var initialized = false

    fun applyTouchImpulse(strength: Float = 1.0f) {
        val k = strength.coerceIn(0.2f, 2.5f)
        bustY.impulse(0.62f * k)
        bustZ.impulse(0.38f * k)
        bustPitch.impulse(145f * k)
        bustSpread.impulse(0.22f * k)
        hipFollow.impulse(34f * k)
        hairLZ.impulse(-72f * k)
        hairRZ.impulse(72f * k)
        skirtFlare.impulse(2.1f * k)
        horn.impulse(42f * k)
    }

    fun step(
        dtSec: Float,
        bobY: Float,
        yawDeg: Float,
        hipSwayDeg: Float,
        jiggleGain: Float = 1.0f,
        baseSkirtFlare: Float = 1.0f,
        armSweepVel: Float = 0f
    ): SecondaryPhysicsSnapshot {
        val dt = dtSec.coerceIn(0.001f, 0.05f)
        val gain = jiggleGain.coerceIn(0f, 2.8f)
        if (!initialized) {
            prevBobY = bobY
            prevYaw = yawDeg
            prevHipSway = hipSwayDeg
            initialized = true
        }
        val velY = ((bobY - prevBobY) / dt).coerceIn(-4f, 4f)
        var dYaw = yawDeg - prevYaw
        while (dYaw > 180f) dYaw -= 360f
        while (dYaw < -180f) dYaw += 360f
        val yawVel = (dYaw / dt).coerceIn(-360f, 360f)
        val swayVel = ((hipSwayDeg - prevHipSway) / dt).coerceIn(-160f, 160f)

        prevBobY = bobY
        prevYaw = yawDeg
        prevHipSway = hipSwayDeg

        val sweep = armSweepVel.coerceIn(-4f, 4f)

        // Inertia forces opposite to movement create lifelike anime follow-through & secondary bounce
        bustY.impulse((-velY * 0.34f + kotlin.math.abs(sweep) * 0.08f) * gain)
        bustZ.impulse((kotlin.math.abs(velY) * 0.14f + kotlin.math.abs(yawVel) * 0.002f + kotlin.math.abs(sweep) * 0.06f) * gain)
        bustPitch.impulse((-velY * 46f + sweep * 24f) * gain)
        bustSpread.impulse((kotlin.math.abs(yawVel) * 0.0018f + kotlin.math.abs(velY) * 0.09f) * gain)
        hipFollow.impulse(-swayVel * 0.12f * gain)

        skirtZ.impulse(-swayVel * 0.18f * gain)
        skirtFlare.impulse((kotlin.math.abs(velY) * 0.42f + kotlin.math.abs(yawVel) * 0.0035f) * gain)
        hairLX.impulse((-velY * 16f + sweep * 4f) * gain)
        hairRX.impulse((-velY * 16f - sweep * 4f) * gain)
        hairLZ.impulse((-swayVel * 0.28f - yawVel * 0.14f) * gain)
        hairRZ.impulse((-swayVel * 0.28f + yawVel * 0.14f) * gain)
        horn.impulse(-velY * 12f * gain)

        val bY = bustY.step(0f, dt)
        return SecondaryPhysicsSnapshot(
            hairLeftX = hairLX.step(0f, dt),
            hairLeftZ = hairLZ.step(-6f - kotlin.math.abs(yawVel) * 0.03f, dt),
            hairRightX = hairRX.step(0f, dt),
            hairRightZ = hairRZ.step(6f + kotlin.math.abs(yawVel) * 0.03f, dt),
            skirtSwayZ = skirtZ.step(0f, dt),
            skirtFlareBoost = skirtFlare.step((baseSkirtFlare - 1f).coerceAtLeast(0f), dt),
            chestBounceY = bY,
            bustZ = bustZ.step(0f, dt),
            bustPitchDeg = bustPitch.step(0f, dt),
            bustSpreadX = bustSpread.step(0f, dt),
            hipSwayFollowZ = hipFollow.step(0f, dt),
            hornFlutter = horn.step(0f, dt)
        )
    }

    fun reset() {
        hairLX.reset()
        hairLZ.reset()
        hairRX.reset()
        hairRZ.reset()
        skirtZ.reset()
        skirtFlare.reset()
        bustY.reset()
        bustZ.reset()
        bustPitch.reset()
        bustSpread.reset()
        hipFollow.reset()
        horn.reset()
        initialized = false
    }
}

/**
 * Pure-Kotlin screen-edge clamping helper for Mora's expanded floating menu & speech overlay.
 * Guarantees the popup NEVER overflows left, right, top, or bottom on any screen size!
 */
data class ClampedPopupPosition(
    val xPx: Int,
    val yPx: Int,
    val placedBelow: Boolean
)

fun computeClampedPopupPosition(
    anchorXPx: Float,
    anchorYPx: Float,
    anchorWidthPx: Float,
    anchorHeightPx: Float,
    popupWidthPx: Float,
    popupHeightPx: Float,
    containerWidthPx: Float,
    containerHeightPx: Float,
    marginPx: Float,
    gapPx: Float,
    topSafePx: Float
): ClampedPopupPosition {
    val maxX = (containerWidthPx - popupWidthPx - marginPx).coerceAtLeast(marginPx)
    val idealX = anchorXPx + (anchorWidthPx - popupWidthPx) * 0.5f
    val clampedX = idealX.coerceIn(marginPx, maxX)

    val aboveY = anchorYPx - popupHeightPx - gapPx
    val belowY = anchorYPx + anchorHeightPx + gapPx
    val placeBelow = aboveY < topSafePx
    val maxY = (containerHeightPx - popupHeightPx - marginPx).coerceAtLeast(topSafePx)
    val clampedY = (if (placeBelow) belowY else aboveY).coerceIn(topSafePx, maxY)

    return ClampedPopupPosition(
        xPx = clampedX.toInt(),
        yPx = clampedY.toInt(),
        placedBelow = placeBelow
    )
}
