// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingTest {
    @Test fun turnsTheShortWayToTheFront() {
        val ring = Ring(4)
        assertEquals(90f, ring.turnFor(3), 0f)
        ring.turn = ring.turnFor(3)
        assertEquals(3, ring.front())
        assertEquals(90f, Math.floorMod(ring.angle(3).toInt(), 360).toFloat(), 0f)
    }

    @Test fun howlsDoNotStack() {
        val cooldown = Cooldown(900)
        assertTrue(cooldown.tryStart(0))
        assertFalse(cooldown.tryStart(899))
        assertTrue(cooldown.tryStart(900))
    }
}
