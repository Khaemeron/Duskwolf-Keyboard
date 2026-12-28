// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HitBiasTest {
  @Test
  public void likelyLettersReachButNeverPastTheCap() {
    assertEquals(0, HitBias.reach(100, .2f, .2f), 0);
    assertEquals(0, HitBias.reach(100, .5f, .01f), 0);
    assertEquals(100 * HitBias.REACH, HitBias.reach(100, 0, .9f), .001f);
    assertTrue(HitBias.reach(100, 0, .1f) < HitBias.reach(100, 0, .2f));
    // The middle of a key is half a width from its edge, so it always types that key.
    assertTrue(HitBias.REACH < .5f);
  }
}
