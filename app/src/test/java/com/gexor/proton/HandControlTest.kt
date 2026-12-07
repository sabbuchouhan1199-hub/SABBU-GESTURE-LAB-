package com.gexor.proton

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HandControlTest {
    private val controls = HandControl()
    private fun aim(ms: Long, target: Int = 1) = controls.update(.5f, .7f, ms) { _, _ -> target }

    @Test fun stableHoldFiresOnceAndLeavingRearms() {
        for (t in 0L..300L step 50) assertNull(aim(t))
        assertEquals(1, aim(350))
        assertNull(aim(420))
        assertNull(aim(470, -1))
        for (t in 500L..800L step 50) assertNull(aim(t))
        assertEquals(1, aim(850))
    }

    @Test fun lostHandOrStaleFrameCannotCompleteAHold() {
        aim(0); aim(170); controls.clear()
        assertNull(aim(360))
        assertNull(aim(700))
        assertNull(aim(690))
        assertNull(aim(850))
    }

    @Test fun crossingTargetsRestartsDwell() {
        aim(0); aim(170); aim(240, 2)
        assertNull(aim(350, 2))
        assertNull(aim(500, 2))
        assertEquals(2, aim(590, 2))
    }
}
