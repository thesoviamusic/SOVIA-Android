package com.sovia.music.crossmix

/**
 * Maximum-score path through four metrical phases. Evidence is row-major;
 * maintaining the expected beat count costs zero and a phase correction costs
 * the supplied penalty. Equal-score transitions prefer the expected count.
 */
internal object BarPhaseSolver {
    fun solve(evidence: FloatArray, steps: IntArray, correctionCost: Float): IntArray {
        require(evidence.size.toLong() == steps.size.toLong() * 4)
        require(correctionCost.isFinite() && correctionCost >= 0f)
        if (steps.isEmpty()) return IntArray(0)
        require(evidence.all { it.isFinite() } && steps.all { it > 0 })
        val parents = ByteArray(evidence.size)
        var previous = evidence.copyOfRange(0, 4)
        var current = FloatArray(4)
        for (beat in 1 until steps.size) {
            val shift = steps[beat] % 4
            for (phase in 0..3) {
                val expected = (phase + 4 - shift) % 4
                var winner = expected
                var best = previous[expected]
                for (from in 0..3) {
                    if (from == expected) continue
                    val candidate = previous[from] - correctionCost
                    if (candidate > best) {
                        best = candidate
                        winner = from
                    }
                }
                parents[beat * 4 + phase] = winner.toByte()
                current[phase] = best + evidence[beat * 4 + phase]
            }
            val tmp = previous
            previous = current
            current = tmp
        }
        var phase = 0
        for (k in 1..3) if (previous[k] > previous[phase]) phase = k
        return IntArray(steps.size).also { path ->
            for (beat in path.lastIndex downTo 0) {
                path[beat] = phase
                if (beat != 0) phase = parents[beat * 4 + phase].toInt()
            }
        }
    }
}
