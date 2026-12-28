// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/** Routes to the Throne Room until a pack is sworn, then to that pack. */
class LauncherActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sworn = Moonring.store(this).active(Moonring.packs(this))
        val next = if (sworn == null) ThroneRoomActivity::class.java else PackHomeActivity::class.java
        startActivity(Intent(this, next))
        finish()
    }
}
