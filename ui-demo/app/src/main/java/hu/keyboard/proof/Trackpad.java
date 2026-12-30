// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

/** Turns a finger's travel into whole cursor steps, keeping the remainder for the next move. */
final class Trackpad {
  /** How far the finger travels, in board units, for one character or one line. */
  static final float STEP_X = 36, STEP_Y = 78;

  private float x, y, acrossX, acrossY;
  float stepY = STEP_Y;
  /** Steps of the last move: negative is left or up. */
  int columns, lines;

  void start(float fingerX, float fingerY) {
    x = fingerX;
    y = fingerY;
    acrossX = acrossY = 0;
    stepY = STEP_Y;
  }

  void move(float fingerX, float fingerY) {
    acrossX += fingerX - x;
    acrossY += fingerY - y;
    x = fingerX;
    y = fingerY;
    columns = (int) (acrossX / STEP_X);
    lines = (int) (acrossY / stepY);
    acrossX -= columns * STEP_X;
    acrossY -= lines * stepY;
  }
}
