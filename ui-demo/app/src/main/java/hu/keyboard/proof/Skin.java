// SPDX-License-Identifier: GPL-3.0-only
package hu.keyboard.proof;

import android.content.Context;
import android.graphics.*;

/** Fenrir Glass: red glass caps over a deep red board with the wolf behind the keys. */
final class Skin {
  final String id = "fenrir";
  final boolean dark = true;
  final int board = 0xff15070a, key = 0x2effc4ca, pressed = 0x70ff5566, function = 0x17ffb0b8,
      rim = 0x70ff6a75, ink = 0xfffff5f5, popup = 0xf23a151b, glow = 0x22ff3b4e,
      textGlow = 0x50000000;

  private static final Skin FENRIR = new Skin();
  private Bitmap scenery;
  private float sceneryWolf;

  static Skin of(String id) {
    return id.equals("fenrir") ? FENRIR : null;
  }

  int rim(boolean functionKey) {
    return rim;
  }

  /** The background at the board's pixel size, painted once and then reused. */
  Bitmap scenery(Context context, int width, int height, float widestWolf) {
    if (scenery == null || scenery.getWidth() != width || scenery.getHeight() != height
        || sceneryWolf != widestWolf) {
      scenery = render(context, width, height, widestWolf);
      sceneryWolf = widestWolf;
    }
    return scenery;
  }

  /** Paints a new background; previews use this so they do not disturb the keyboard's copy. */
  Bitmap render(Context context, int width, int height) {
    return render(context, width, height, Float.MAX_VALUE);
  }

  private Bitmap render(Context context, int width, int height, float widestWolf) {
    Bitmap picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(picture);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    c.drawColor(board);
    gradient(c, p, 0, 0, width, height, 0x55ff3b4e, 0x0cff3b4e, 0x50a80f22);
    wolf(c, p, width / 2f, height * .47f, Math.min(widestWolf, Math.min(width * .2f, height * .34f)));
    return picture;
  }

  /** The emblem on the space bar. */
  void space(Canvas c, Paint p, float width, float height) {
    float half = Math.min(width * .36f, 210), u = height / 130f;
    p.reset();
    p.setAntiAlias(true);
    wave(c, p, half, u, 0x00ff2e45, 0xffff2e45, 0xffff9aa4, 0x00ff9aa4);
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

  static void wolf(Canvas c, Paint p, float x, float y, float s) {
    float[][] lines = {
      // head outline, ears, brow and muzzle of one side, mirrored below
      {0, -.45f, -.35f, -.5f, -.8f, -1, -.72f, -.3f, -1, .15f, -.55f, .35f, 0, 1},
      {-.72f, -.3f, -.35f, -.5f},
      {-.72f, -.3f, -.3f, .05f, 0, -.45f},
      {-.55f, .35f, -.3f, .05f, -.14f, .62f, 0, 1},
      {-1, .15f, -.55f, .1f, -.3f, .05f},
    };
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setShader(new LinearGradient(x, y - s, x, y + s, 0xffffd0d4, 0xffff2e45,
        Shader.TileMode.CLAMP));
    for (int pass = 0; pass < 2; pass++) {
      p.setStrokeWidth(pass == 0 ? s * .11f : s * .032f);
      p.setAlpha(pass == 0 ? 55 : 230);
      for (float[] line : lines)
        for (int side = -1; side <= 1; side += 2) {
          Path path = new Path();
          path.moveTo(x + side * line[0] * s, y + line[1] * s);
          for (int i = 2; i < line.length; i += 2)
            path.lineTo(x + side * line[i] * s, y + line[i + 1] * s);
          c.drawPath(path, p);
        }
    }
    p.setShader(null);
    p.setAlpha(255);
    p.setStyle(Paint.Style.FILL);
  }

}
