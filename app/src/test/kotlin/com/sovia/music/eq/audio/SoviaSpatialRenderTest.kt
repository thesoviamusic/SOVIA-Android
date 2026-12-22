package com.sovia.music.eq.audio

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SoviaSpatialRenderTest {
    @Test fun crossfeedIsSymmetricAndStable() {
        val a=CrossfeedRenderer(48000,700f,4.5f,null)
        val b=CrossfeedRenderer(48000,700f,4.5f,null)
        repeat(1000) { i ->
            a.render(if(i==0) 1f else 0f,0f)
            b.render(0f,if(i==0) 1f else 0f)
            assertEquals(a.left,b.right,1e-6f)
            assertEquals(a.right,b.left,1e-6f)
            assertTrue(a.left.isFinite()&&a.right.isFinite())
        }
        a.clear();a.render(0f,0f)
        assertEquals(0f,a.left,0f)
        assertEquals(0f,a.right,0f)
    }
    @Test fun mirroredHeadPositionsSwapEars() {
        val left=SphericalHeadRenderer(48000,floatArrayOf(-30f))
        val right=SphericalHeadRenderer(48000,floatArrayOf(30f))
        var energy=0f
        repeat(2048) { i ->
            val frame=floatArrayOf(if(i==0) 1f else 0f)
            left.render(frame);right.render(frame)
            assertEquals(left.left,right.right,1e-5f)
            assertEquals(left.right,right.left,1e-5f)
            energy+=abs(left.left)+abs(left.right)
        }
        assertTrue(energy>0f)
        left.clear();left.render(floatArrayOf(0f))
        assertEquals(0f,left.left,0f)
    }
}
