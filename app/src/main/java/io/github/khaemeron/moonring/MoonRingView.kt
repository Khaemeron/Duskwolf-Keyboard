// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Moons orbiting on a tilted ring, drawn with plain angle math. */
class MoonRingView(
    context: Context,
    private val packs: List<Pack>,
    private val onSelected: (Pack) -> Unit,
) : View(context) {
    private val ring = Ring(packs.size)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val spots = Array(packs.size) { floatArrayOf(0f, 0f, 0f) }
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var animator: ValueAnimator? = null
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height * .48f
        val rx = width * .34f
        val ry = height * .24f
        val base = minOf(width, height) * .13f
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = resources.displayMetrics.density
        paint.color = 0x558E7BC4
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, paint)
        paint.style = Paint.Style.FILL
        for (i in packs.indices) {
            val a = Math.toRadians(ring.angle(i).toDouble())
            val depth = (sin(a).toFloat() + 1f) / 2f
            spots[i][0] = cx + rx * cos(a).toFloat()
            spots[i][1] = cy + ry * sin(a).toFloat()
            spots[i][2] = base * (.65f + .55f * depth)
        }
        // Far moons first, so near ones overlap them.
        for (i in packs.indices.sortedBy { spots[it][1] }) {
            val (x, y, r) = spots[i]
            val color = Color.parseColor(packs[i].color)
            paint.shader = RadialGradient(x, y, r * 1.7f, color and 0x00ffffff or 0x66000000, 0, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r * 1.7f, paint)
            paint.shader = RadialGradient(x - r * .35f, y - r * .35f, r * 1.6f, Color.WHITE, color, Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r, paint)
            paint.shader = null
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = r * .38f
            canvas.drawText(packs[i].name, x, y + r + paint.textSize * 1.3f, paint)
        }
    }

    fun select(index: Int) {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(ring.turn, ring.turnFor(index)).apply {
            duration = 450
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                ring.turn = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        onSelected(packs[index])
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                animator?.cancel()
                downX = event.x
                lastX = event.x
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(event.x - downX) > slop) dragging = true
                if (dragging) {
                    // A drag across the whole view turns the ring half way round.
                    ring.turn -= (event.x - lastX) / width * 180f
                    invalidate()
                }
                lastX = event.x
            }
            MotionEvent.ACTION_UP -> {
                if (dragging) {
                    select(ring.front())
                } else {
                    val hit = packs.indices.filter {
                        hypot(event.x - spots[it][0], event.y - spots[it][1]) <= spots[it][2] * 1.3f
                    }.maxByOrNull { spots[it][1] }
                    if (hit != null) {
                        performClick()
                        select(hit)
                    } else {
                        select(ring.front())
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> select(ring.front())
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()
}
