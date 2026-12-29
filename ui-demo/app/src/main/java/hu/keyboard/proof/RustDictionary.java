// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** A memory-mapped Rust dictionary. Use on one background executor; no editor text is kept. */
public final class RustDictionary implements AutoCloseable {
  static {
    System.loadLibrary("lycan");
  }

  private static final int LIMIT = 24, LONGEST = 48;
  private long handle;

  public record Candidate(String text, int score, float confidence) {}

  public RustDictionary(File dictionary) {
    handle = openNative(dictionary.getAbsolutePath());
    if (handle == 0) throw new IllegalStateException("Unable to open dictionary");
  }

  /** Key codes and, for each, its left, top, width and height. */
  public synchronized void setLayout(int[] codes, int[] rectangles) {
    requireOpen();
    if (codes.length == 0 || codes.length > 64 || rectangles.length != codes.length * 4)
      throw new IllegalArgumentException("Invalid keyboard geometry");
    layoutNative(handle, codes, rectangles);
  }

  public synchronized List<Candidate> suggest(String word, int[] x, int[] y, String previous) {
    requireOpen();
    int length = word.codePointCount(0, word.length());
    if (length >= LONGEST || previous.length() >= LONGEST * 2
        || x.length != length || y.length != length) return List.of();
    float[] confidence = new float[LIMIT];
    int[] score = new int[LIMIT];
    String[] words = suggestNative(handle, word, x, y, previous, confidence, score);
    if (words == null) return List.of();
    List<Candidate> result = new ArrayList<>(words.length);
    for (int i = 0; i < words.length; i++)
      result.add(new Candidate(words[i], score[i], confidence[i]));
    return List.copyOf(result);
  }

  public synchronized boolean contains(String word) {
    requireOpen();
    return !word.isEmpty() && containsNative(handle, word);
  }

  /** How likely each letter from a to z is to follow the typed prefix. */
  public synchronized float[] nextLetters(String prefix) {
    requireOpen();
    float[] chances = new float[26];
    if (!prefix.isEmpty() && prefix.length() < LONGEST) nextLettersNative(handle, prefix, chances);
    return chances;
  }

  /** Up to {@code limit} words for swipe typing and completion, most frequent first. */
  public synchronized List<String> swipeWords(int limit) {
    requireOpen();
    String words = swipeWordsNative(handle, limit);
    return words == null || words.isEmpty() ? List.of() : List.of(words.split("\n"));
  }

  private void requireOpen() {
    if (handle == 0) throw new IllegalStateException("Dictionary is closed");
  }

  @Override
  public synchronized void close() {
    if (handle != 0) {
      closeNative(handle);
      handle = 0;
    }
  }

  private static native long openNative(String path);

  private static native void closeNative(long handle);

  private static native void layoutNative(long handle, int[] codes, int[] rectangles);

  private static native boolean containsNative(long handle, String word);

  private static native void nextLettersNative(long handle, String word, float[] chances);

  private static native String swipeWordsNative(long handle, int limit);

  private static native String[] suggestNative(long handle, String word, int[] x, int[] y,
      String previous, float[] confidence, int[] score);
}
