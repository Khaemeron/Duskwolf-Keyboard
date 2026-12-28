// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.content.Context
import android.graphics.Insets
import android.view.View
import android.view.WindowInsets
import android.widget.TextView

/** The pieces every screen shares. */
object Moonring {
    const val BACKGROUND = 0xFF0B0A14.toInt()

    fun packs(context: Context): List<Pack> =
        Pack.parseAll(context.assets.open("packs/manifest.json").bufferedReader().use { it.readText() })

    fun store(context: Context): PackStore {
        val prefs = context.getSharedPreferences("moonring", Context.MODE_PRIVATE)
        val lock = object : LockState {
            override val activePack: String?
                get() = if (prefs.getBoolean("pack_locked", false)) prefs.getString("active_pack", null) else null

            override fun swear(id: String) =
                prefs.edit().putBoolean("pack_locked", true).putString("active_pack", id).commit()

            override fun clear() = prefs.edit().remove("pack_locked").remove("active_pack").commit()
        }
        return PackStore(context.filesDir, { context.assets.open(it) }, lock)
    }

    fun text(context: Context, value: CharSequence, size: Float, color: Int = 0xFFEDEAFB.toInt()) =
        TextView(context).apply {
            text = value
            textSize = size
            setTextColor(color)
            val pad = (6 * resources.displayMetrics.density).toInt()
            setPadding(0, pad, 0, pad)
        }

    /** Keeps content clear of the system bars. */
    fun inset(view: View) {
        val side = (20 * view.resources.displayMetrics.density).toInt()
        view.setOnApplyWindowInsetsListener { v, insets ->
            val bars: Insets = insets.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(side + bars.left, bars.top, side + bars.right, bars.bottom)
            insets
        }
    }
}
