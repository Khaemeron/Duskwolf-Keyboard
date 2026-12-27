// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import static org.junit.Assert.*;

import java.io.File;
import org.junit.Test;

public final class NativeDictionaryTest {
  @Test
  public void opensTheBundledEnglishDictionary() {
    try (var dictionary = new NativeDictionary(new File("src/main/assets/fdict/en.fdict"))) {
      assertTrue(dictionary.contains("hello"));
      assertFalse(dictionary.contains("helol"));
      assertEquals("hello", dictionary.suggest("helol", new int[5], new int[5], "").get(0).text());
      assertFalse(dictionary.suggest("", new int[0], new int[0], "the").isEmpty());
    }
  }
}
