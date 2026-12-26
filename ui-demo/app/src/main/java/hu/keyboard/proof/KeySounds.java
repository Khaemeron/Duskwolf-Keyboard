// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Tiny generated key sounds, built on first use; no audio files. */
final class KeySounds {
  private static final int RATE = 22050;
  private static AudioTrack track;
  private static String loaded = "";

  static void play(String profile, float volume) {
    try {
      if (track == null || !loaded.equals(profile)) {
        if (track != null) track.release();
        short[] data = samples(profile);
        track =
            new AudioTrack.Builder()
                .setAudioAttributes(
                    new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .setAudioFormat(
                    new AudioFormat.Builder()
                        .setSampleRate(RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(data.length * 2)
                .build();
        track.write(data, 0, data.length);
        loaded = profile;
      } else {
        track.stop();
        track.reloadStaticData();
      }
      track.setVolume(volume);
      track.play();
    } catch (RuntimeException unavailable) {
      if (track != null) track.release();
      track = null;
    }
  }

  /** The Fenrir click: a sharp tick over a short low knock. "snap" is its heavier form. */
  private static short[] samples(String profile) {
    boolean heavy = profile.equals("snap");
    short[] data = new short[RATE * (heavy ? 60 : 24) / 1000];
    java.util.Random noise = new java.util.Random(7);
    double phase = 0;
    for (int i = 0; i < data.length; i++) {
      double t = i / (double) data.length;
      phase += 2 * Math.PI * (260 - 130 * t) / RATE;
      double value = .7 * Math.sin(phase) * Math.exp(-5 * t)
          + .55 * (noise.nextDouble() * 2 - 1) * Math.exp(-(heavy ? 40 : 28) * t);
      data[i] = (short) (Math.max(-1, Math.min(1, value)) * 22000 * Math.min(1, i / 12.0));
    }
    return data;
  }
}
