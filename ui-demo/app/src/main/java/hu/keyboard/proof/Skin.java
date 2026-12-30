// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.*;

/** Kiba's look, which follows the phone: charcoal and crimson, or frost and blue. */
final class Skin {
  final boolean dark;
  final int board, boardEnd, key, function, pressed, rim, ink, popup, accent, accentEnd,
      enter, enterRim, lip, shadow;

  private Skin(boolean dark, int... c) {
    this.dark = dark;
    board = c[0];
    boardEnd = c[1];
    key = c[2];
    function = c[3];
    pressed = c[4];
    rim = c[5];
    ink = c[6];
    popup = c[7];
    accent = c[8];
    accentEnd = c[9];
    enter = c[10];
    enterRim = c[11];
    lip = c[12];
    shadow = c[13];
  }

  private static final Skin DARK = new Skin(true,
      0xff141318, 0xff0e0d10, 0xff222126, 0xff19181d, 0xff3a353c, 0xff3b3943, 0xfff4f3f7,
      0xff34323a, 0xfff0283c, 0xffff5a68, 0xff32151c, 0xff702532, 0xff6b1a24, 0x66000000);
  private static final Skin LIGHT = new Skin(false,
      0xffdfe3ea, 0xffd8dde5, 0xfff5f7fa, 0xfff5f7fa, 0xffd3dbe6, 0xffffffff, 0xff1a212e,
      0xffffffff, 0xff0c8fee, 0xff21c4f4, 0xffcfe4f7, 0xff1b8fe8, 0xff7fb8e6, 0x2e22324a);

  static Skin of(Context context) {
    int night = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
    return night == Configuration.UI_MODE_NIGHT_YES ? DARK : LIGHT;
  }

  private Bitmap scenery;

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
    Paint p = new Paint();
    p.setShader(new LinearGradient(0, 0, 0, height, board, boardEnd, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, width, height, p);
    return picture;
  }

  /** The space bar's wave: its ends, and the two control points, for a unit of height. */
  static float waveHalf(float width) {
    return Math.min(width * .36f, 210);
  }

  static void wavePath(Path path, float half, float u) {
    path.rewind();
    path.moveTo(-half, 8 * u);
    path.cubicTo(-half * .35f, 34 * u, half * .35f, -34 * u, half, -2 * u);
  }

  /** The emblem on the space bar, drawn around the origin. */
  void space(Canvas c, Paint p, float width, float height) {
    float half = waveHalf(width), u = height / 130f;
    Path wave = new Path();
    wavePath(wave, half, u);
    strokeWave(c, p, wave, half, u);
  }

  void strokeWave(Canvas c, Paint p, Path wave, float half, float u) {
    p.reset();
    p.setAntiAlias(true);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setShader(new LinearGradient(-half, 0, half, 0,
        new int[] {accent & 0xffffff, accent, accentEnd, accentEnd & 0xffffff},
        new float[] {0, .3f, .72f, 1}, Shader.TileMode.CLAMP));
    p.setStrokeWidth(Math.max(4, 14 * u));
    p.setAlpha(60);
    c.drawPath(wave, p);
    p.setStrokeWidth(Math.max(2, 5 * u));
    p.setAlpha(255);
    c.drawPath(wave, p);
    p.setShader(null);
    p.setStyle(Paint.Style.FILL);
  }

  // The fox mark at size 1, built once: head outline, ears, brow and muzzle, mirrored.
  private static final Path MARK = mark();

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

  /** A vertical accent gradient over a mark of the given half height, around the origin. */
  Shader accentShader(float size) {
    return new LinearGradient(0, -size, 0, size, accentEnd, accent, Shader.TileMode.CLAMP);
  }

  /** The fox mark as a key icon, in the theme's accent. */
  void keyMark(Canvas c, Paint p, float s) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setShader(accentShader(1));
    p.setColor(0xff000000);
    p.setStrokeWidth(.095f);
    c.save();
    c.scale(s, s);
    c.drawPath(MARK, p);
    c.restore();
    p.setShader(null);
    p.setStyle(Paint.Style.FILL);
  }
}
