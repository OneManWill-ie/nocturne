package dev.nocturne.player.art

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverPoseTest {
    @Test
    fun theMiddleCoverSitsFlat() {
        assertEquals(CoverPose(0f, 0f, 0f, 1f, 1f), coverPose(0f).copy(tilt = 0f, turn = 0f))
        assertEquals(0f, coverPose(0f).tilt, 0f)
    }

    @Test
    fun theTwoSidesMirrorEachOtherAndSink() {
        val left = coverPose(-1f)
        val right = coverPose(1f)

        assertEquals(-right.tilt, left.tilt, 0f)
        assertEquals(-right.turn, left.turn, 0f)
        assertEquals(right.drop, left.drop, 0f)
        assertTrue(left.drop > 0f && left.scale < 1f && left.alpha < 1f)
    }

    @Test
    fun coversFurtherOffGoNoFurther() {
        assertEquals(coverPose(1f), coverPose(3f))
    }
}
