package com.sovia.music.crossmix

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BarPhaseSolverTest {
    private fun score(path: IntArray, evidence: FloatArray, steps: IntArray, cost: Float): Float {
        var total = 0f
        for (i in path.indices) {
            if (i > 0 && (path[i - 1] + steps[i] % 4) % 4 != path[i]) total -= cost
            total += evidence[i * 4 + path[i]]
        }
        return total
    }

    @Test fun matchesExhaustiveOptimum() {
        val random = Random(712)
        repeat(20) {
            val steps = IntArray(5) { random.nextInt(1,4) }
            val evidence = FloatArray(20) { random.nextInt(-4,5).toFloat() }
            val penalty = random.nextInt(0,9).toFloat()
            val path = BarPhaseSolver.solve(evidence,steps,penalty)
            var best = Float.NEGATIVE_INFINITY
            for (encoded in 0 until (1 shl 10)) {
                val candidate = IntArray(5) { (encoded ushr (2*it)) and 3 }
                best = maxOf(best,score(candidate,evidence,steps,penalty))
            }
            assertEquals(best,score(path,evidence,steps,penalty),0f)
        }
    }

    @Test fun skippedBeatAndTiesAreDeterministic() {
        val steps = intArrayOf(1,1,2,1,1)
        val fit = FloatArray(20)
        fit[0] = 10f
        assertArrayEquals(intArrayOf(0,1,3,0,1),BarPhaseSolver.solve(fit,steps,8f))
        assertTrue(BarPhaseSolver.solve(FloatArray(0),IntArray(0),8f).isEmpty())
    }
}
