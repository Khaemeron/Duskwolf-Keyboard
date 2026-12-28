// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.LinearLayout

/**
 * The one keyboard entry point. Each pack's keys will plug in here; until then it says so and
 * offers the way out, so nobody is left without a keyboard.
 */
class ShellImeService : InputMethodService() {
    override fun onCreateInputView(): View = panel()

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        setInputView(panel())
    }

    private fun panel(): View {
        val sworn = Moonring.store(this).active(Moonring.packs(this))
        val pad = (16 * resources.displayMetrics.density).toInt()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Moonring.BACKGROUND)
            setPadding(pad, pad, pad, pad * 3)
            val message = if (sworn == null) getString(R.string.shell_unsworn)
            else getString(R.string.shell_notice, sworn.name)
            addView(Moonring.text(this@ShellImeService, message, 16f))
            addView(Button(this@ShellImeService).apply {
                setText(R.string.switch_keyboard)
                setOnClickListener { getSystemService(InputMethodManager::class.java).showInputMethodPicker() }
            })
        }
    }
}
