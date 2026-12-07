package com.gexor.proton

import org.junit.Assert.*
import org.junit.Test

class ColourTrialTest {
    @Test fun scoresTenPromptsAndReportsMedian() {
        val trial = ColourTrial()
        trial.start()
        for (round in 0..9) {
            trial.sample(30 + round)
            trial.choose(if (round == 0) (trial.target + 1) % 3 else trial.target)
        }
        assertTrue(trial.finished)
        assertEquals(9, trial.correct)
        assertEquals(34, trial.medianMs)
        trial.choose(0)
        assertEquals(9, trial.correct)
        trial.start()
        assertTrue(trial.running)
        assertEquals(0, trial.correct)
        assertNull(trial.medianMs)
    }
}
