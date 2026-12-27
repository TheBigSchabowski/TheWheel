package com.thebigschabowski.gluecksrad

import java.security.SecureRandom
import java.util.Random
import kotlin.math.atan2

data class SpinPlan(
    val targetSegment: WheelSegment,
    val targetAngle: Float,
    val durationMillis: Int,
    val direction: Int,
)

/**
 * Pure Kotlin math & uniform random spin planner for the 8-segment wheel.
 * Rotation convention matches Compose's `graphicsLayer { rotationZ = R }`:
 * positive R rotates the wheel clockwise.
 */
object WheelPhysics {
    private const val HALF_SEGMENT = WheelSegment.DEGREES_PER_SEGMENT / 2f // 22.5°
    private const val MAX_INNER_OFFSET = 15f // keeps >= 7.5° away from any spoke line

    /**
     * Returns the segment currently positioned under the 12 o'clock pointer
     * for a wheel rotated clockwise by [rotationDegrees].
     */
    fun segmentAtRotation(rotationDegrees: Float): WheelSegment {
        val theta = normalizeDegrees(-rotationDegrees)
        val shifted = normalizeDegrees(theta + HALF_SEGMENT)
        val idx = (shifted / WheelSegment.DEGREES_PER_SEGMENT).toInt()
            .coerceIn(0, WheelSegment.COUNT - 1)
        return WheelSegment.fromIndex(idx)
    }

    /**
     * Returns a continuous integer index identifying which 45° sector (between spoke dividers)
     * is currently under the 12 o'clock pointer. Whenever this integer changes between frames,
     * a spoke line has crossed the pointer.
     */
    fun spokeSectorIndex(rotationDegrees: Float): Int {
        // Spoke lines sit at theta = 22.5° + k * 45°  <=>  rotationDegrees = -22.5° - k * 45°
        return kotlin.math.floor((rotationDegrees + HALF_SEGMENT) / WheelSegment.DEGREES_PER_SEGMENT).toInt()
    }

    /**
     * Picks a uniformly random segment (1/8 each) and computes a smooth target rotation angle
     * moving in [direction] (+1 clockwise, -1 counter-clockwise) with 5 to 9 full turns.
     */
    fun computeRandomSpinTarget(
        currentAngle: Float,
        direction: Int,
        speedFactor: Float,
        random: Random = SecureRandom(),
    ): SpinPlan {
        val dir = if (direction >= 0) 1 else -1
        val clampedSpeed = speedFactor.coerceIn(0f, 1f)

        val targetSegment = WheelSegment.fromIndex(random.nextInt(WheelSegment.COUNT))
        val innerOffset = (random.nextFloat() * 2f - 1f) * MAX_INNER_OFFSET

        // Desired wheel angle mod 360 so that targetSegment center + innerOffset sits under 12 o'clock
        val desiredTheta = targetSegment.index * WheelSegment.DEGREES_PER_SEGMENT + innerOffset
        val desiredMod = normalizeDegrees(-desiredTheta)
        val currentMod = normalizeDegrees(currentAngle)

        val deltaToMod = if (dir > 0) {
            normalizeDegrees(desiredMod - currentMod)
        } else {
            -normalizeDegrees(currentMod - desiredMod)
        }

        val extraTurns = 5 + (clampedSpeed * 4f).toInt() // 5..9 full rotations
        val targetAngle = currentAngle + dir * (extraTurns * 360f) + deltaToMod
        val durationMillis = (4200 + (clampedSpeed * 1400f).toInt()).coerceIn(4200, 5600)

        return SpinPlan(
            targetSegment = targetSegment,
            targetAngle = targetAngle,
            durationMillis = durationMillis,
            direction = dir,
        )
    }

    /**
     * Signed angular delta in degrees ([-180, 180]) when dragging around (centerX, centerY).
     * Positive = clockwise in Android screen coordinates (y points down).
     */
    fun computeAngularDelta(
        centerX: Float,
        centerY: Float,
        prevX: Float,
        prevY: Float,
        currX: Float,
        currY: Float,
    ): Float {
        val prevAngle = atan2((prevY - centerY).toDouble(), (prevX - centerX).toDouble())
        val currAngle = atan2((currY - centerY).toDouble(), (currX - centerX).toDouble())
        var delta = Math.toDegrees(currAngle - prevAngle).toFloat()
        while (delta > 180f) delta -= 360f
        while (delta < -180f) delta += 360f
        return delta
    }

    /**
     * Returns the index (0..7) of the segment located at screen point ([tapX], [tapY]),
     * taking into account the disc's vertical scale ([discScaleY]) and current clockwise
     * [rotationDegrees]. Returns null when tapping inside the center hub deadzone or
     * outside the disc radius.
     */
    fun segmentIndexAtPoint(
        tapX: Float,
        tapY: Float,
        centerX: Float,
        centerY: Float,
        discRadius: Float,
        discScaleY: Float,
        rotationDegrees: Float,
        innerDeadzoneFraction: Float = 0.20f,
    ): Int? {
        if (discRadius <= 0f || discScaleY <= 0f) return null
        val dx = tapX - centerX
        val dy = (tapY - centerY) / discScaleY
        val dist = kotlin.math.hypot(dx, dy)
        if (dist < discRadius * innerDeadzoneFraction || dist > discRadius) return null

        // Clockwise angle from 12 o'clock (0° = top, 90° = right, 180° = bottom, 270° = left)
        val tapAngleFromTop = normalizeDegrees(
            Math.toDegrees(atan2(dx.toDouble(), (-dy).toDouble())).toFloat(),
        )
        val wheelLocalAngle = normalizeDegrees(tapAngleFromTop - rotationDegrees)
        val shifted = normalizeDegrees(wheelLocalAngle + HALF_SEGMENT)
        return (shifted / WheelSegment.DEGREES_PER_SEGMENT).toInt()
            .coerceIn(0, WheelSegment.COUNT - 1)
    }

    fun normalizeDegrees(deg: Float): Float {
        val m = deg % 360f
        return if (m < 0f) m + 360f else m
    }
}
