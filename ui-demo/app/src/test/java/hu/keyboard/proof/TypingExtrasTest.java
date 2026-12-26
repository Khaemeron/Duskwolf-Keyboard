// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class TypingExtrasTest {
  @Test
  public void wordsAreLearnedAfterThreeUses() {
    String stored = "";
    for (int i = 0; i < 2; i++) stored = LearnedWords.add(stored, "duskwolf");
    assertEquals(List.of(), LearnedWords.known(stored));
    stored = LearnedWords.add(stored, "duskwolf");
    assertEquals(List.of("duskwolf"), LearnedWords.known(stored));
  }

  @Test
  public void clipboardHistoryExpiresAndStaysShort() {
    String stored = "";
    for (int i = 0; i < 8; i++) stored = ClipHistory.add(stored, "clip\n" + i, 1000 + i);
    assertEquals(6, ClipHistory.texts(stored, 2000).size());
    assertEquals("clip\n7", ClipHistory.texts(stored, 2000).get(0));
    assertEquals(List.of(), ClipHistory.texts(stored, 2000 + ClipHistory.LIFETIME_MS));
  }
}
