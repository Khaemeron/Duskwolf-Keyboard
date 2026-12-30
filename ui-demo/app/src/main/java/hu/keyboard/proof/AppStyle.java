// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The settings app's one look, in Kiba's charcoal and crimson. */
final class AppStyle {
  static final int INK = 0xfff4f3f7, SECONDARY = 0xffa9a5b0, ACCENT = 0xffff4a5c,
      TRACK = 0xffb81e30, CARD = 0xf0222126, CARD_LOW = 0xc019181d, EDGE = 0x403b3943,
      BAR = 0xe0121115, GROUND = 0xff0e0d10;

  private AppStyle() {}

  /** Plain graded charcoal. */
  static Drawable backdrop() {
    return new android.graphics.drawable.GradientDrawable(
        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
        new int[] {0xff17161b, GROUND, 0xff160c10});
  }
}
