// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * Two weights of key tap. The motor is asked what it can do once; effects are built then, so a
 * key press only hands an existing one to the system.
 */
final class Haptics {
  private final Vibrator vibrator;
  private final VibrationEffect light, firm;
  private final VibrationAttributes usage =
      VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH);

  Haptics(Context context) {
    VibratorManager manager = context.getSystemService(VibratorManager.class);
    Vibrator found = manager == null ? null : manager.getDefaultVibrator();
    vibrator = found != null && found.hasVibrator() ? found : null;
    VibrationEffect tick = null, click = null;
    if (vibrator != null) {
      int[] supported = vibrator.areEffectsSupported(
          VibrationEffect.EFFECT_TICK, VibrationEffect.EFFECT_CLICK);
      boolean amplitude = vibrator.hasAmplitudeControl();
      if (supported[0] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES)
        tick = VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK);
      else if (amplitude) tick = VibrationEffect.createOneShot(8, 70);
      if (supported[1] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES)
        click = VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK);
      else if (amplitude) click = VibrationEffect.createOneShot(12, 140);
    }
    light = tick;
    firm = click;
  }

  /** A null effect means the motor is too plain for it, so the system picks the feel. */
  void tap(View view, boolean heavy) {
    VibrationEffect effect = heavy ? firm : light;
    if (effect != null) vibrator.vibrate(effect, usage);
    else
      view.performHapticFeedback(heavy
          ? HapticFeedbackConstants.KEYBOARD_PRESS : HapticFeedbackConstants.CLOCK_TICK);
  }
}
