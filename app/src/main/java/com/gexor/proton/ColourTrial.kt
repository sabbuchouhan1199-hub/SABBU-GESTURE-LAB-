package com.gexor.proton

class ColourTrial {
    private val targets = listOf(1, 2, 0, 2, 1, 0, 1, 0, 2, 1)
    private val samples = ArrayList<Int>()
    var round = -1
        private set
    var correct = 0
        private set
    val running get() = round in targets.indices
    val finished get() = round == targets.size
    val target get() = targets[round]
    val medianMs: Int? get() {
        if (samples.isEmpty()) return null
        val sorted = samples.sorted()
        return (sorted[(sorted.size - 1) / 2] + sorted[sorted.size / 2]) / 2
    }

    fun start() {
        round = 0
        correct = 0
        samples.clear()
    }

    fun sample(ms: Int) {
        if (running && samples.size < 4096) samples.add(ms)
    }

    fun choose(colour: Int) {
        if (!running) return
        if (colour == target) correct++
        round++
    }
}
