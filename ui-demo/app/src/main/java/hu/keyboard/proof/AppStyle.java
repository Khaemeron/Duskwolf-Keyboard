// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The settings app's one look, in the red of Fenrir Glass. */
final class AppStyle {
  static final int INK = 0xfffdf0f1, SECONDARY = 0xffc2989d, ACCENT = 0xffff5c6a,
      TRACK = 0xffc32b3c, CARD = 0xb83a1a21, CARD_LOW = 0x9c220f14, EDGE = 0x40ff8a94,
      BAR = 0xd01a090d, GROUND = 0xff12060a;

  private AppStyle() {}

  /** A little see-through, so the wallpaper still tints it. */
  static Drawable backdrop() {
    return new android.graphics.drawable.ColorDrawable(GROUND & 0x00ffffff | 0xec000000);
  }
}
