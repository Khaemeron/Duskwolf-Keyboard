// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TrackpadTest {
  @Test
  public void countsWhatTheCursorStepsOver() {
    assertEquals(0, Trackpad.characters(null));
    assertEquals(0, Trackpad.characters(""));
    assertEquals(3, Trackpad.characters("a\uD83D\uDE00b"));
  }

  @Test
  public void travelBecomesWholeStepsAndKeepsTheRest() {
    Trackpad pad = new Trackpad();
    pad.start(500, 2000);
    pad.move(500 - Trackpad.STEP_X * 2.5f, 2000);
    assertEquals(-2, pad.columns);
    assertEquals(0, pad.lines);
    pad.move(500 - Trackpad.STEP_X * 3, 2000 + Trackpad.STEP_Y);
    assertEquals(-1, pad.columns);
    assertEquals(1, pad.lines);
  }
}
