// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The theme's click and the split keyboard's snap, generated in code and held decoded in a
 * SoundPool. The temporary files are deleted as soon as they are loaded.
 */
final class KeySounds {
  private static final int RATE = 48000;
  private static SoundPool pool;
  private static int click, snap;

  static void prepare(Context context) {
    if (pool != null) return;
    pool = new SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
        .build();
    File[] files = new File[2];
    pool.setOnLoadCompleteListener((p, id, status) -> {
      File file = files[id == click ? 0 : 1];
      if (file != null) file.delete();
    });
    click = load(context, files, 0, false);
    snap = load(context, files, 1, true);
  }

  static void click(float volume, float rate) {
    if (pool != null && click != 0) pool.play(click, volume, volume, 1, 0, rate);
  }

  static void snap(float volume) {
    if (pool != null && snap != 0) pool.play(snap, volume, volume, 2, 0, 1f);
  }

  private static int load(Context context, File[] files, int slot, boolean heavy) {
    File file = new File(context.getCacheDir(), heavy ? "snap.wav" : "click.wav");
    try (FileOutputStream out = new FileOutputStream(file)) {
      out.write(wav(samples(heavy)));
    } catch (IOException unavailable) {
      return 0;
    }
    files[slot] = file;
    return pool.load(file.getAbsolutePath(), 1);
  }

  private static byte[] wav(short[] data) {
    ByteBuffer b = ByteBuffer.allocate(44 + data.length * 2).order(ByteOrder.LITTLE_ENDIAN);
    b.put(new byte[] {'R', 'I', 'F', 'F'}).putInt(36 + data.length * 2);
    b.put(new byte[] {'W', 'A', 'V', 'E', 'f', 'm', 't', ' '}).putInt(16);
    b.putShort((short) 1).putShort((short) 1).putInt(RATE).putInt(RATE * 2);
    b.putShort((short) 2).putShort((short) 16);
    b.put(new byte[] {'d', 'a', 't', 'a'}).putInt(data.length * 2);
    for (short sample : data) b.putShort(sample);
    return b.array();
  }

  /** A sharp tick over a short low knock; the snap is its heavier form. */
  private static short[] samples(boolean heavy) {
    short[] data = new short[RATE * (heavy ? 60 : 24) / 1000];
    java.util.Random noise = new java.util.Random(7);
    double phase = 0;
    for (int i = 0; i < data.length; i++) {
      double t = i / (double) data.length;
      phase += 2 * Math.PI * (260 - 130 * t) / RATE;
      double value = .7 * Math.sin(phase) * Math.exp(-5 * t)
          + .55 * (noise.nextDouble() * 2 - 1) * Math.exp(-(heavy ? 40 : 28) * t);
      data[i] = (short) (Math.max(-1, Math.min(1, value)) * 22000 * Math.min(1, i / 26.0));
    }
    return data;
  }
}
