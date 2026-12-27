package com.thebigschabowski.gluecksrad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class WheelPhysicsTest {

    @Test
    fun segmentAtRotation_positiveAndNegativeMultiples() {
        // Rotating clockwise by +45° moves index 7 (SCRATCHING, at 315°) under 12 o'clock.
        assertEquals(WheelSegment.SLAPPING, WheelPhysics.segmentAtRotation(0f))
        assertEquals(WheelSegment.SCRATCHING, WheelPhysics.segmentAtRotation(45f))
        assertEquals(WheelSegment.SQUEEZING, WheelPhysics.segmentAtRotation(90f))
        assertEquals(WheelSegment.TWISTING, WheelPhysics.segmentAtRotation(135f))
        assertEquals(WheelSegment.BITING, WheelPhysics.segmentAtRotation(180f))
        assertEquals(WheelSegment.BLINDFOLDED, WheelPhysics.segmentAtRotation(225f))
        assertEquals(WheelSegment.KISS, WheelPhysics.segmentAtRotation(270f))
        assertEquals(WheelSegment.SPANK, WheelPhysics.segmentAtRotation(315f))

        // Counter-clockwise (-45°) moves index 1 (SPANK, at 45°) under 12 o'clock.
        assertEquals(WheelSegment.SPANK, WheelPhysics.segmentAtRotation(-45f))
        assertEquals(WheelSegment.KISS, WheelPhysics.segmentAtRotation(-90f))
        assertEquals(WheelSegment.BLINDFOLDED, WheelPhysics.segmentAtRotation(-135f))
        assertEquals(WheelSegment.BITING, WheelPhysics.segmentAtRotation(-180f))
        assertEquals(WheelSegment.TWISTING, WheelPhysics.segmentAtRotation(-225f))
        assertEquals(WheelSegment.SQUEEZING, WheelPhysics.segmentAtRotation(-270f))
        assertEquals(WheelSegment.SCRATCHING, WheelPhysics.segmentAtRotation(-315f))
    }

    @Test
    fun segmentAtRotation_wrapsAndHandlesBoundaries() {
        // Full turns wrap identically
        assertEquals(WheelSegment.SCRATCHING, WheelPhysics.segmentAtRotation(765f))
        assertEquals(WheelSegment.SPANK, WheelPhysics.segmentAtRotation(-765f))
        // Inside segment 0 within +/- 22°
        assertEquals(WheelSegment.SLAPPING, WheelPhysics.segmentAtRotation(22f))
        assertEquals(WheelSegment.SLAPPING, WheelPhysics.segmentAtRotation(-22f))
        // Just past boundary into neighbors
        assertEquals(WheelSegment.SCRATCHING, WheelPhysics.segmentAtRotation(23f))
        assertEquals(WheelSegment.SPANK, WheelPhysics.segmentAtRotation(-23f))
    }

    @Test
    fun computeRandomSpinTarget_matchesSegmentAndReachesAllEight() {
        val random = Random(42L)
        val seenClockwise = mutableSetOf<WheelSegment>()
        val seenCounter = mutableSetOf<WheelSegment>()

        var angle = 13.7f
        repeat(500) {
            val planCw = WheelPhysics.computeRandomSpinTarget(angle, direction = 1, speedFactor = 0.6f, random = random)
            assertEquals(planCw.targetSegment, WheelPhysics.segmentAtRotation(planCw.targetAngle))
            assertTrue("Clockwise spin must rotate at least 5 full turns", planCw.targetAngle - angle >= 5f * 360f)
            assertTrue(planCw.durationMillis in 4200..5600)
            seenClockwise.add(planCw.targetSegment)
            angle = planCw.targetAngle

            val planCcw = WheelPhysics.computeRandomSpinTarget(angle, direction = -1, speedFactor = 0.2f, random = random)
            assertEquals(planCcw.targetSegment, WheelPhysics.segmentAtRotation(planCcw.targetAngle))
            assertTrue("CCW spin must rotate at least 5 full turns", angle - planCcw.targetAngle >= 5f * 360f)
            assertTrue(planCcw.durationMillis in 4200..5600)
            seenCounter.add(planCcw.targetSegment)
            angle = planCcw.targetAngle
        }

        assertEquals(WheelSegment.COUNT, seenClockwise.size)
        assertEquals(WheelSegment.COUNT, seenCounter.size)
    }

    @Test
    fun computeAngularDelta_handlesWrapAround() {
        // Right -> Bottom around (0,0) = +90° clockwise
        assertEquals(90f, WheelPhysics.computeAngularDelta(0f, 0f, 100f, 0f, 0f, 100f), 0.01f)
        // Crossing -180/+180 seam: (-100, -1) -> (-100, +1) = small CCW step (approx -1.15°)
        val cross = WheelPhysics.computeAngularDelta(0f, 0f, -100f, -1f, -100f, 1f)
        assertTrue("Expected small negative angle crossing seam, got $cross", cross < 0f && cross > -5f)
    }

    @Test
    fun segmentIndexAtPoint_allEightAtZeroRotation() {
        val cx = 500f
        val cy = 500f
        val r = 300f
        val tapDist = 180f
        for (idx in 0 until WheelSegment.COUNT) {
            val rad = Math.toRadians((idx * 45.0))
            val x = cx + (tapDist * Math.sin(rad)).toFloat()
            val y = cy - (tapDist * Math.cos(rad)).toFloat()
            assertEquals(
                "Expected segment $idx at ${idx * 45}°",
                idx,
                WheelPhysics.segmentIndexAtPoint(x, y, cx, cy, r, discScaleY = 1f, rotationDegrees = 0f),
            )
        }
    }

    @Test
    fun segmentIndexAtPoint_accountsForRotationAndScaleY() {
        val cx = 500f
        val cy = 500f
        val r = 300f
        // Tapping at 12 o'clock (0°) with +45° clockwise wheel rotation hits segment 7 (rotated under 12 o'clock)
        assertEquals(7, WheelPhysics.segmentIndexAtPoint(cx, cy - 200f, cx, cy, r, 1f, 45f))
        // Tapping at 12 o'clock with -90° rotation hits segment 2
        assertEquals(2, WheelPhysics.segmentIndexAtPoint(cx, cy - 200f, cx, cy, r, 1f, -90f))
        // Tapping at 6 o'clock (180°) with +180° rotation hits segment 0
        assertEquals(0, WheelPhysics.segmentIndexAtPoint(cx, cy + 200f, cx, cy, r, 1f, 180f))
        // Wrapped rotation +765° behaves identically to +45°
        assertEquals(7, WheelPhysics.segmentIndexAtPoint(cx, cy - 200f, cx, cy, r, 1f, 765f))
        // With discScaleY = 1.02f, a point at dy = -304f is still inside the stretched vertical radius (300*1.02 = 306)
        assertEquals(0, WheelPhysics.segmentIndexAtPoint(cx, cy - 304f, cx, cy, r, 1.02f, 0f))
    }

    @Test
    fun segmentIndexAtPoint_returnsNullInDeadzoneAndOutside() {
        val cx = 500f
        val cy = 500f
        val r = 300f
        // Inside center hub deadzone (r < 0.20 * 300 = 60)
        assertEquals(null, WheelPhysics.segmentIndexAtPoint(cx, cy, cx, cy, r, 1f, 0f))
        assertEquals(null, WheelPhysics.segmentIndexAtPoint(cx + 30f, cy - 30f, cx, cy, r, 1f, 0f))
        // Outside disc radius
        assertEquals(null, WheelPhysics.segmentIndexAtPoint(cx, cy - 305f, cx, cy, r, 1f, 0f))
        assertEquals(null, WheelPhysics.segmentIndexAtPoint(cx + 320f, cy, cx, cy, r, 1f, 0f))
        // Invalid radius/scale
        assertEquals(null, WheelPhysics.segmentIndexAtPoint(cx, cy - 100f, cx, cy, 0f, 1f, 0f))
        assertEquals(null, WheelPhysics.segmentIndexAtPoint(cx, cy - 100f, cx, cy, r, 0f, 0f))
    }

    @Test
    fun splitLabelForResult_handlesSingleMultiAndParenthesized() {
        assertEquals("SLAPPING" to null, splitLabelForResult("SLAPPING"))
        assertEquals("BLINDFOLDED" to "(2 MIN)", splitLabelForResult("BLINDFOLDED\n(2 MIN)"))
        assertEquals(
            "SLOW SQUEEZING" to "(30 SEC)",
            splitLabelForResult("SLOW\nSQUEEZING\n(30 SEC)"),
        )
        assertEquals("LIGHT\nSCRATCHING" to null, splitLabelForResult("  LIGHT  \n\n  SCRATCHING  "))
        assertEquals("" to null, splitLabelForResult("   \n  "))
    }

    @Test
    fun wheelTheme_cyclesAndResolvesIds() {
        assertEquals(WheelTheme.TAROT_DARK_GOLD, WheelTheme.TAROT_CLASSIC.next())
        assertEquals(WheelTheme.MATCHBOOK, WheelTheme.TAROT_DARK_GOLD.next())
        assertEquals(WheelTheme.TAROT_CLASSIC, WheelTheme.MATCHBOOK.next())

        assertEquals(WheelTheme.MATCHBOOK, WheelTheme.TAROT_CLASSIC.previous())
        assertEquals(WheelTheme.TAROT_DARK_GOLD, WheelTheme.MATCHBOOK.previous())
        assertEquals(WheelTheme.TAROT_CLASSIC, WheelTheme.TAROT_DARK_GOLD.previous())

        assertEquals(WheelTheme.TAROT_DARK_GOLD, WheelTheme.fromId("tarot_dark_gold"))
        assertEquals(WheelTheme.MATCHBOOK, WheelTheme.fromId("matchbook"))
        assertEquals(WheelTheme.TAROT_CLASSIC, WheelTheme.fromId("unknown_id"))
        assertEquals(WheelTheme.TAROT_CLASSIC, WheelTheme.fromId(null))
        assertEquals(WheelSegment.COUNT, WheelSegment.defaultLabels().size)
    }
}
