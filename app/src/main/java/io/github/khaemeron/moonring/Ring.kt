// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

/** Angle math for the moon ring. 90 degrees is the front of the ring, nearest the viewer. */
class Ring(private val count: Int) {
    private val step = 360f / count

    /** How far the ring has turned. */
    var turn = 0f

    fun angle(index: Int): Float = 90f + index * step + turn

    fun front(): Int = Math.floorMod(Math.round(-turn / step), count)

    /** The turn that brings a moon to the front by the shortest way round. */
    fun turnFor(index: Int): Float {
        var delta = (-index * step - turn) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return turn + delta
    }
}

/** Lets one howl start at a time, so quick swipes do not stack clips. */
class Cooldown(private val millis: Long) {
    private var last: Long? = null

    fun tryStart(now: Long): Boolean {
        val previous = last
        if (previous != null && now - previous < millis) return false
        last = now
        return true
    }
}
