// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

/** The Rust side of {@link SwipeDecoder}. The library ships in every Lycan APK. */
final class NativeSwipe {
  static {
    System.loadLibrary("lycan");
  }

  static native long create(String words, int[] letters, int[] counts, int[] accented, int[] plain);

  static native int[] complete(long handle, String prefix, int limit);

  static native int[] decode(
      long handle, float[] trace, int[] codes, float[] centers, float keyWidth, int limit);

  private NativeSwipe() {}
}
