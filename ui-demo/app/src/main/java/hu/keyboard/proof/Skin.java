// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.graphics.*;

/** Lycan: plum glass caps over a crimson-to-indigo board. */
final class Skin {
  final String id = "lycan";
  final boolean dark = true;
  // Fenrir's crimson and Delta's midnight indigo, mixed into plum.
  final int board = 0xff14030f, key = 0x2cf08ad0, pressed = 0x80e0409a, function = 0x16e070c0,
      rim = 0x80c8468f, ink = 0xfffbeaf7, popup = 0xf2381232, glow = 0x22e0409a,
      textGlow = 0x50000000;

  private static final Skin LYCAN = new Skin();
  private Bitmap scenery;
  private boolean sceneryGlass;

  static Skin of(String id) {
    return id.equals("lycan") ? LYCAN : null;
  }

  int rim(boolean functionKey) {
    return rim;
  }

  /** The background at the board's pixel size, painted once and then reused. */
  Bitmap scenery(Context context, int width, int height, boolean glass) {
    if (scenery == null || glass != sceneryGlass
        || scenery.getWidth() != width || scenery.getHeight() != height) {
      scenery = render(context, width, height, glass);
      sceneryGlass = glass;
    }
    return scenery;
  }

  /** Paints a new background; previews use this so they do not disturb the keyboard's copy. */
  Bitmap render(Context context, int width, int height) {
    return render(context, width, height, false);
  }

  /** Glass lets the blurred app show through; otherwise the board is solid. */
  private Bitmap render(Context context, int width, int height, boolean glass) {
    Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(picture);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    c.drawColor(glass ? board & 0x00ffffff | 0x60000000 : board);
    if (glass) gradient(c, p, 0, 0, width, height, 0x48c02878, 0x10401060, 0x40902078);
    else gradient(c, p, 0, 0, width, height, 0x70a0185a, 0x08401060, 0x70781058);
    return picture;
  }

  /** The emblem on the space bar. */
  void space(Canvas c, Paint p, float width, float height) {
    float half = Math.min(width * .36f, 210), u = height / 130f;
    p.reset();
    p.setAntiAlias(true);
    wave(c, p, half, u, 0x00e0409a, 0xffe0409a, 0xffffa0d8, 0x00ffa0d8);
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
  private static final Shader MARK_PINK =
      new LinearGradient(0, -1, 0, 1, 0xfff4a8dc, 0xffd63a92, Shader.TileMode.CLAMP);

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
    p.setShader(MARK_PINK);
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

  /** The mark as a key icon: heavier lines; with no colour given it takes the Lycan pink. */
  static void keyMark(Canvas c, Paint p, float s, int color) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setShader(color == 0 ? MARK_PINK : null);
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
