// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

/** Turns a finger's travel into whole cursor steps, keeping the remainder for the next move. */
final class Trackpad {
  /** How far the finger travels, in board units, for one character or one line. */
  static final float STEP_X = 36, STEP_Y = 78;

  private float x, y, acrossX, acrossY;
  /** Steps of the last move: negative is left or up. */
  int columns, lines;

  /** How many characters, as the cursor counts them, are in a stretch of text. */
  static int characters(CharSequence text) {
    if (text == null || text.length() == 0) return 0;
    java.text.BreakIterator breaks = java.text.BreakIterator.getCharacterInstance();
    breaks.setText(text.toString());
    int count = 0;
    while (breaks.next() != java.text.BreakIterator.DONE) count++;
    return count;
  }

  void start(float fingerX, float fingerY) {
    x = fingerX;
    y = fingerY;
    acrossX = acrossY = 0;
  }

  void move(float fingerX, float fingerY) {
    acrossX += fingerX - x;
    acrossY += fingerY - y;
    x = fingerX;
    y = fingerY;
    columns = (int) (acrossX / STEP_X);
    lines = (int) (acrossY / STEP_Y);
    acrossX -= columns * STEP_X;
    acrossY -= lines * STEP_Y;
  }
}
