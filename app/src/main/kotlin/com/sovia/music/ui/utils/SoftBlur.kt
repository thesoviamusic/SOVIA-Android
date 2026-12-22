package com.sovia.music.ui.utils

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation
import kotlin.math.roundToInt

class SoftBlurTransformation(private val width:Int=96,private val radius:Int=2):Transformation() {
    init {require(width in 1..2048 && radius in 0..2048)}
    override val cacheKey="soft_blur-$width-$radius-v2"
    override suspend fun transform(input:Bitmap,size:Size):Bitmap {
        val h=(input.height.toDouble()*width/input.width).roundToInt().coerceIn(1,4096)
        val bitmap=Bitmap.createScaledBitmap(input,width,h,true)
        val pixels=IntArray(width*h)
        try {bitmap.getPixels(pixels,0,width,0,0,width,h)}
        finally {if(bitmap!==input) bitmap.recycle()}
        val scratch=IntArray(pixels.size)
        repeat(3) {
            pass(pixels,scratch,width,h,radius,true)
            pass(scratch,pixels,width,h,radius,false)
        }
        return Bitmap.createBitmap(pixels,width,h,Bitmap.Config.ARGB_8888)
    }
    override fun equals(other:Any?)=other is SoftBlurTransformation&&other.width==width&&other.radius==radius
    override fun hashCode()=31*width+radius
}
private fun pass(src:IntArray,dst:IntArray,w:Int,h:Int,r:Int,horizontal:Boolean) {
    val lines=if(horizontal) h else w
    val length=if(horizontal) w else h
    val stride=if(horizontal) 1 else w
    val prefix=Array(4){LongArray(length+1)}
    val shifts=intArrayOf(24,16,8,0)
    val count=2L*r+1
    for(line in 0 until lines) {
        val start=if(horizontal) line*w else line
        for(c in 0..3) {
            val sums=prefix[c]
            sums[0]=0
            for(i in 0 until length) sums[i+1]=sums[i]+((src[start+i*stride] ushr shifts[c]) and 255)
        }
        for(i in 0 until length) {
            val left=(i-r).coerceAtLeast(0)
            val right=(i+r+1).coerceAtMost(length)
            val before=(r-i).coerceAtLeast(0)
            val after=(i+r-length+1).coerceAtLeast(0)
            var argb=0
            for(c in 0..3) {
                val sums=prefix[c]
                val sum=sums[right]-sums[left]+before*(sums[1]-sums[0])+after*(sums[length]-sums[length-1])
                argb=argb or ((sum/count).toInt() shl shifts[c])
            }
            dst[start+i*stride]=argb
        }
    }
}
