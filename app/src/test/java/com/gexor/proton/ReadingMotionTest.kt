package com.gexor.proton

import org.junit.Assert.*
import org.junit.Test

class ReadingMotionTest {
    @Test fun movementStopsWithoutInertia() {
        val m = ReadingMotion()
        m.move(.5f,.6f,0)
        assertEquals(ReadingMotion.Action.SCROLL,m.move(.5f,.5f,180))
        assertTrue(m.delta > 0)
        assertEquals(ReadingMotion.Action.NONE,m.move(.5f,.5f,360))
        assertEquals(0f,m.delta,0f)
    }
    @Test fun swipesAreDirectionalAndLossClearsAnchor() {
        val m = ReadingMotion()
        m.move(.1f,.5f,0)
        assertEquals(ReadingMotion.Action.BACK,m.move(.5f,.52f,175))
        assertEquals(ReadingMotion.Action.NONE,m.move(.9f,.52f,350))
        m.reset()
        assertEquals(ReadingMotion.Action.NONE,m.move(.8f,.5f,900))
        assertEquals(ReadingMotion.Action.FORWARD,m.move(.4f,.51f,1075))
    }
}
