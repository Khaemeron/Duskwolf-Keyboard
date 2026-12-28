// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import java.io.IOException
import kotlin.concurrent.thread

/** The first launch: turn the ring, inspect a pack, swear to it. */
class ThroneRoomActivity : Activity() {
    private lateinit var howl: HowlPlayer
    private lateinit var card: LinearLayout
    private lateinit var footer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        howl = HowlPlayer(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Moonring.BACKGROUND)
        }
        Moonring.inset(root)
        root.addView(Moonring.text(this, getString(R.string.title), 28f).apply { gravity = Gravity.CENTER })
        root.addView(Moonring.text(this, getString(R.string.subtitle), 16f, 0xFFB7AEDB.toInt()).apply { gravity = Gravity.CENTER })
        val ring = MoonRingView(this, Moonring.packs(this), ::inspect)
        root.addView(ring, LinearLayout.LayoutParams(-1, 0, 1f))
        card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(Moonring.text(this, getString(R.string.hint), 14f, 0xFFB7AEDB.toInt()))
        root.addView(ScrollView(this).apply { addView(card) }, LinearLayout.LayoutParams(-1, 0, 1.1f))
        // Pinned below the card, so the choice never hides under the fold.
        footer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(footer)
        setContentView(root)
        Moonring.whatsNew(this)
    }

    private fun inspect(pack: Pack) {
        howl.play(pack)
        val color = Color.parseColor(pack.color)
        card.removeAllViews()
        footer.removeAllViews()
        card.addView(Moonring.text(this, "${pack.name} · ${pack.moonName}", 20f, color))
        card.addView(Moonring.text(this, "Rank: ${pack.wolfRank} · ${pack.engineFamily}", 13f, 0xFFB7AEDB.toInt()))
        card.addView(Moonring.text(this, pack.lore, 14f))
        pack.stats.forEach { stat ->
            card.addView(Moonring.text(this, "${stat.name}: ${stat.rating}", 13f))
            card.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 5
                progress = stat.bar
                progressTintList = ColorStateList.valueOf(color)
            })
        }
        footer.addView(Moonring.text(this, getString(R.string.purge_notice), 12f, 0xFFB7AEDB.toInt()))
        footer.addView(Button(this).apply {
            text = getString(R.string.confirm)
            setOnClickListener { confirm(it, pack) }
        })
    }

    private fun confirm(button: View, pack: Pack) {
        button.isEnabled = false
        val app = applicationContext
        thread {
            val failure = try {
                Moonring.store(app).install(pack)
                null
            } catch (e: IOException) {
                e.message
            }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (failure == null) {
                    startActivity(Intent(this, PackHomeActivity::class.java))
                    finish()
                } else {
                    button.isEnabled = true
                    footer.addView(Moonring.text(this, getString(R.string.purge_failed, failure), 14f, Color.RED))
                }
            }
        }
    }

    override fun onStop() {
        howl.stop()
        super.onStop()
    }
}
