// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The settings app's one look, in a blue take on Fenrir. */
final class AppStyle {
  static final int INK = 0xfff1f4fd, SECONDARY = 0xff9da5c2, ACCENT = 0xff6a8dff,
      TRACK = 0xff3c59c3, CARD = 0xb821243a, CARD_LOW = 0x9c141522, EDGE = 0x4094adff,
      BAR = 0xd00d0e1a, GROUND = 0xff0a0a12;

  private AppStyle() {}

  /** Plain graded dark blue, no picture behind it. */
  static Drawable backdrop() {
    return new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {0xff0f1125, GROUND, 0xff0c0d1b});
  }
}
