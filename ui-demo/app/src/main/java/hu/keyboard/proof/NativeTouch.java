// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

/**
 * Key hit boxes and space-bar trackpad steps, held in C++. Nothing here allocates after
 * construction, so it is safe to call from ACTION_DOWN and ACTION_MOVE. UI thread only.
 */
final class NativeTouch {
  static final int CAPACITY = 96;

  static {
    System.loadLibrary("delta");
  }

  private final long handle = create();

  /** Left, top, right and bottom for each key; the space between keys belongs to the nearest. */
  void setKeys(float[] rects, int count) {
    setKeys(handle, rects, count);
  }

  int find(float x, float y) {
    return find(handle, x, y);
  }

  void start(float x, float y, float stepX, float stepY) {
    start(handle, x, y, stepX, stepY);
  }

  /** Whole cursor steps since the last call, one byte each: left, right, up, down. */
  int move(float x, float y) {
    return move(handle, x, y);
  }

  void close() {
    destroy(handle);
  }

  private static native long create();

  private static native void destroy(long handle);

  private static native void setKeys(long handle, float[] rects, int count);

  private static native int find(long handle, float x, float y);

  private static native void start(long handle, float x, float y, float stepX, float stepY);

  private static native int move(long handle, float x, float y);
}
