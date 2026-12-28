// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout

/** The sworn pack's menu, including the way back. */
class PackHomeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pack = Moonring.store(this).active(Moonring.packs(this))
        if (pack == null) {
            startActivity(Intent(this, ThroneRoomActivity::class.java))
            finish()
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Moonring.BACKGROUND)
        }
        Moonring.inset(root)
        root.addView(Moonring.text(this, getString(R.string.active_pack, pack.name), 26f, Color.parseColor(pack.color)))
        root.addView(Moonring.text(this, "${pack.moonName} · ${pack.wolfRank}", 14f))
        pack.traits.forEach { root.addView(Moonring.text(this, "• $it", 14f)) }
        root.addView(button(R.string.enable) { open(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) })
        root.addView(button(R.string.purge_reoath, ::openAppInfo))
        root.addView(Moonring.text(this, getString(R.string.purge_explain), 12f, 0xFFB7AEDB.toInt()))
        root.addView(button(R.string.reset_pack) {
            Moonring.store(this).reset()
            startActivity(Intent(this, ThroneRoomActivity::class.java))
            finish()
        })
        root.addView(Moonring.text(this, getString(R.string.reset_explain), 12f, 0xFFB7AEDB.toInt()))
        setContentView(root)
        Moonring.whatsNew(this)
    }

    private fun button(label: Int, action: () -> Unit) = Button(this).apply {
        setText(label)
        setOnClickListener { action() }
    }

    private fun openAppInfo() {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        details.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!open(details)) {
            open(Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun open(intent: Intent) = try {
        startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
