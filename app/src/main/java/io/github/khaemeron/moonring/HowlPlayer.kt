// SPDX-License-Identifier: GPL-3.0-only
package io.github.khaemeron.moonring

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.SystemClock
import android.util.Log
import java.io.IOException

/** One howl at a time, ducking other audio while it plays. Never blocks the screen. */
class HowlPlayer(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()
    private val cooldown = Cooldown(900)
    private var player: MediaPlayer? = null

    fun play(pack: Pack) {
        // Silent and vibrate modes stay quiet: the howl is loud by design.
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        if (!cooldown.tryStart(SystemClock.elapsedRealtime())) return
        stop()
        val next = MediaPlayer()
        try {
            context.assets.openFd("packs/${pack.id}/${pack.audioClip}").use {
                next.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            next.setAudioAttributes(attributes)
            next.setOnCompletionListener { stop() }
            next.setOnPreparedListener {
                audio.requestAudioFocus(focus)
                it.start()
            }
            player = next
            next.prepareAsync()
        } catch (e: IOException) {
            Log.w("Moonring", "Howl unavailable", e)
            next.release()
        }
    }

    fun stop() {
        player?.release()
        player = null
        audio.abandonAudioFocusRequest(focus)
    }
}
