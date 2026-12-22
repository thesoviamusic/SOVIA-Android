package com.sovia.music.ui.player

import org.junit.Assert.*
import org.junit.Test

class SoviaVideoCropGeometryTest {
    @Test fun centersImageAndRespectsLossLimit() {
        for (aspect in listOf(0.5f,1f,1.7777778f,2.4f)) {
            for (inset in listOf(0f,0.1f,0.25f)) {
                val t = videoCropTransform(1200f,800f,aspect,inset,0.12f,0.2f)
                assertEquals(1200f,2f*t.translationX+1200f*t.scaleX,0.002f)
                assertEquals(800f,2f*t.translationY+800f*t.scaleY,0.002f)
                assertTrue(1200f*t.scaleX*(1f-2f*inset) <= 1200f/0.8f+0.01f)
                assertTrue(800f*t.scaleY*0.76f <= 800f/0.8f+0.01f)
                assertEquals(aspect,1200f*t.scaleX/(800f*t.scaleY),0.00001f)
            }
        }
    }

    @Test fun invalidDimensionsAndInsetsDoNotReachRenderer() {
        assertEquals(VideoTransform.Identity,videoCropTransform(Float.NaN,800f,1f,0f,0f))
        val t = videoCropTransform(800f,800f,1f,Float.NaN,Float.NaN)
        assertEquals(VideoTransform.Identity,t)
    }
}
