package com.sovia.music.ui.player

import androidx.compose.ui.unit.dp
import com.sovia.music.ui.player.ipod.deviceGeometry
import com.sovia.music.ui.player.ipod.phoneGeometry
import com.sovia.music.ui.player.video.VideoFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R45LayoutBoundsTest {
    @Test
    fun landscapePaneNeverExceedsFrameWidth() {
        val frame = VideoFrame(200.dp, 100.dp)
        assertEquals(200.dp, frame.paneWidth)
    }

    @Test
    fun shortPhoneNeverGetsNegativeWheelDiameter() {
        val geometry = phoneGeometry(400f, 100f, 20f, 20f, false)
        assertTrue(geometry.wheel.width >= 0f)
        assertTrue(geometry.wheel.height >= 0f)
    }

    @Test
    fun deviceWithNoRemainingRoomHasNonNegativeSize() {
        val geometry = deviceGeometry(400f, 100f, 60f, 60f, false)
        assertTrue(geometry.body.width >= 0f)
        assertTrue(geometry.body.height >= 0f)
    }
}
