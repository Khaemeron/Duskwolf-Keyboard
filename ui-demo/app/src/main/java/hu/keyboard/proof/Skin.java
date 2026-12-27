// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.graphics.*;

/** Fenrir in blue: glass caps over a deep blue board with the wolf behind the keys. */
final class Skin {
  final String id = "fenrir";
  final boolean dark = true;
  final int board = 0xff0a0b15, key = 0x2ecad6ff, pressed = 0x706688ff, function = 0x17b8c8ff,
      rim = 0x707597ff, ink = 0xfffff5f5, popup = 0xf21b203a, glow = 0x224e76ff,
      textGlow = 0x50000000;

  private static final Skin FENRIR = new Skin();
  private Bitmap scenery;

  static Skin of(String id) {
    return id.equals("fenrir") ? FENRIR : null;
  }

  int rim(boolean functionKey) {
    return rim;
  }

  /** The background at the board's pixel size, painted once and then reused. */
  Bitmap scenery(Context context, int width, int height) {
    if (scenery == null || scenery.getWidth() != width || scenery.getHeight() != height)
      scenery = render(context, width, height);
    return scenery;
  }

  /** Paints a new background; previews use this so they do not disturb the keyboard's copy. */
  Bitmap render(Context context, int width, int height) {
    Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(picture);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    c.drawColor(board);
    gradient(c, p, 0, 0, width, height, 0x554e76ff, 0x0c4e76ff, 0x50223da8);
    return picture;
  }

  /** The emblem on the space bar. */
  void space(Canvas c, Paint p, float width, float height) {
    float half = Math.min(width * .36f, 210), u = height / 130f;
    p.reset();
    p.setAntiAlias(true);
    wave(c, p, half, u, 0x00456dff, 0xff456dff, 0xffa4b8ff, 0x00a4b8ff);
    p.setShader(null);
  }

  private static void gradient(
      Canvas c, Paint p, float x0, float y0, float x1, float y1, int... colors) {
    p.setShader(new LinearGradient(x0, y0, x1, y1, colors, null, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, c.getWidth(), c.getHeight(), p);
    p.setShader(null);
  }

  private static void wave(Canvas c, Paint p, float half, float u, int... colors) {
    Path wave = new Path();
    wave.moveTo(-half, -2 * u);
    wave.cubicTo(-half * .4f, 40 * u, half * .35f, -40 * u, half, 2 * u);
    p.setStyle(Paint.Style.STROKE);
    p.setShader(new LinearGradient(-half, 0, half, 0, colors, null, Shader.TileMode.CLAMP));
    p.setStrokeWidth(Math.max(4, 12 * u));
    p.setAlpha(80);
    c.drawPath(wave, p);
    p.setStrokeWidth(Math.max(2, 5 * u));
    p.setAlpha(255);
    c.drawPath(wave, p);
  }

  // The wolf mark at size 1, built once: head outline, ears, brow and muzzle, mirrored.
  private static final Path MARK = mark();
  private static final Shader MARK_RED =
      new LinearGradient(0, -1, 0, 1, 0xffd4deff, 0xff456dff, Shader.TileMode.CLAMP);

  private static Path mark() {
    float[][] lines = {
      {0, -.45f, -.35f, -.5f, -.8f, -1, -.72f, -.3f, -1, .15f, -.55f, .35f, 0, 1},
      {-.72f, -.3f, -.35f, -.5f},
      {-.72f, -.3f, -.3f, .05f, 0, -.45f},
      {-.55f, .35f, -.3f, .05f, -.14f, .62f, 0, 1},
      {-1, .15f, -.55f, .1f, -.3f, .05f},
    };
    Path path = new Path();
    for (float[] line : lines)
      for (int side = -1; side <= 1; side += 2) {
        path.moveTo(side * line[0], line[1]);
        for (int i = 2; i < line.length; i += 2) path.lineTo(side * line[i], line[i + 1]);
      }
    return path;
  }

  static void wolf(Canvas c, Paint p, float x, float y, float s) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setShader(MARK_RED);
    c.save();
    c.translate(x, y);
    c.scale(s, s);
    p.setStrokeWidth(.11f);
    p.setAlpha(55);
    c.drawPath(MARK, p);
    p.setStrokeWidth(.032f);
    p.setAlpha(230);
    c.drawPath(MARK, p);
    c.restore();
    p.setShader(null);
    p.setAlpha(255);
    p.setStyle(Paint.Style.FILL);
  }

  /** The mark as a key icon: heavier lines; with no colour given it takes the Fenrir accent. */
  static void keyMark(Canvas c, Paint p, float s, int color) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setShader(color == 0 ? MARK_RED : null);
    p.setColor(color == 0 ? 0xffffffff : color);
    p.setStrokeWidth(.1f);
    c.save();
    c.scale(s, s);
    c.drawPath(MARK, p);
    c.restore();
    p.setShader(null);
    p.setStyle(Paint.Style.FILL);
  }
}
