// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The settings app's one look, in the plum of the Lycan theme. */
final class AppStyle {
  static final int INK = 0xfffbeef8, SECONDARY = 0xffbf98b4, ACCENT = 0xffe8569f,
      TRACK = 0xffb0307a, CARD = 0xb8361634, CARD_LOW = 0x9c200c22, EDGE = 0x40e880c8,
      BAR = 0xd0180818, GROUND = 0xff100410;

  private AppStyle() {}

  /** Plain graded plum, no picture behind it. */
  static Drawable backdrop() {
    return new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {0xff22082a, GROUND, 0xff1e061a});
  }
}
