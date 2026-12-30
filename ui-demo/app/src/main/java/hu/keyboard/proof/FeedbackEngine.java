// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/**
 * Key sounds and haptics. The sounds are decoded and the effects built once, so a press only
 * hands existing ones to the system. Callers fire this as the finger lands, never as it lifts.
 */
final class FeedbackEngine {
  enum Kind { LETTER, SPACE, DELETE, MODIFIER, ENTER }

  private static FeedbackEngine instance;

  private final SoundPool pool;
  private final int[] sounds;
  private final int wheel;
  private long wheelAt;
  private final VibrationEffect[] effects = new VibrationEffect[Kind.values().length];
  private final Vibrator vibrator;
  private final VibrationAttributes usage =
      VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH);
  private final AudioManager audio;
  private long ringerCheckedAt;
  private boolean ringerOn;

  static synchronized FeedbackEngine get(Context context) {
    if (instance == null) instance = new FeedbackEngine(context.getApplicationContext());
    return instance;
  }

  private FeedbackEngine(Context context) {
    pool = new SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build())
        .build();
    // In the order of Kind.
    sounds = new int[] {
      pool.load(context, R.raw.key_letter, 1),
      pool.load(context, R.raw.key_space, 1),
      pool.load(context, R.raw.key_delete, 1),
      pool.load(context, R.raw.key_modifier, 1),
      pool.load(context, R.raw.key_enter, 1),
    };
    wheel = pool.load(context, R.raw.cursor_wheel, 1);
    audio = context.getSystemService(AudioManager.class);
    VibratorManager manager = context.getSystemService(VibratorManager.class);
    Vibrator found = manager == null ? null : manager.getDefaultVibrator();
    vibrator = found != null && found.hasVibrator() ? found : null;
    if (vibrator == null) return;
    // One sharp primitive at low strength reads as a snap; anything longer reads as a buzz.
    boolean crisp = vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK);
    int strength = vibrator.hasAmplitudeControl() ? 48 : VibrationEffect.DEFAULT_AMPLITUDE;
    // In the order of Kind.
    float[] scales = {.15f, .2f, .2f, .15f, .25f};
    int[] milliseconds = {3, 4, 4, 3, 5};
    for (int i = 0; i < effects.length; i++)
      effects[i] = crisp
          ? VibrationEffect.startComposition()
              .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, scales[i])
              .compose()
          : VibrationEffect.createOneShot(milliseconds[i], strength);
  }

  static Kind kind(String label) {
    switch (label) {
      case "space": return Kind.SPACE;
      case "delete": return Kind.DELETE;
      case "return": return Kind.ENTER;
      case "shift": case "123": case "ABC": case "#+=": case "mic": case "emoji":
        return Kind.MODIFIER;
      default: return Kind.LETTER;
    }
  }

  void haptic(Kind kind) {
    VibrationEffect effect = effects[kind.ordinal()];
    if (effect != null) vibrator.vibrate(effect, usage);
  }

  /** {@code repeats} counts a held Backspace, whose click drops a little in pitch each time. */
  void sound(String label, float volume, int repeats) {
    if (!audible()) return;
    Kind kind = kind(label);
    float rate = pitch(label);
    if (kind == Kind.DELETE) rate = Math.max(.78f, 1 - .015f * repeats);
    pool.play(sounds[kind.ordinal()], volume, volume, 1, 0, rate);
  }

  private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};

  /**
   * Each key has its own click, a hair apart: rows step down from the top one, keys rise from left
   * to right, and Shift sits above the symbol keys.
   */
  static float pitch(String label) {
    switch (label) {
      case "shift": return 1.14f;
      case "123": case "ABC": case "#+=": return .86f;
    }
    if (label.length() != 1) return 1;
    char key = Character.toLowerCase(label.charAt(0));
    for (int row = 0; row < ROWS.length; row++) {
      int at = ROWS[row].indexOf(key);
      if (at >= 0) return 1.035f - .035f * row + .004f * (at - (ROWS[row].length() - 1) / 2f);
    }
    return 1 + .006f * (key % 7 - 3);
  }

  /** The click-wheel tick as the cursor moves; a fast drag is held to one every 25 ms. */
  void wheel(float volume) {
    long now = SystemClock.uptimeMillis();
    if (now - wheelAt < 25 || !audible()) return;
    wheelAt = now;
    pool.play(wheel, volume, volume, 1, 0, 1);
  }

  /** False in silent and vibrate modes; re-read at most twice a second. */
  private boolean audible() {
    long now = SystemClock.uptimeMillis();
    if (ringerCheckedAt == 0 || now - ringerCheckedAt > 500) {
      ringerCheckedAt = now;
      ringerOn = audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }
    return ringerOn;
  }
}
