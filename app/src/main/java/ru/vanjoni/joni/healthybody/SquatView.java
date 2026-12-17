package ru.vanjoni.joni.healthybody;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

final class SquatView extends View {
    private static final int[] SIDES = {-1, 1};
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path heart = new Path();
    private long last;
    private double phase;
    boolean paused, slow;

    SquatView(Context context) {
        super(context);
        setContentDescription("Приседание с гантелями. Персонаж опускается и возвращается в исходное положение.");
        brush.setStrokeCap(Paint.Cap.ROUND);
        heart.moveTo(0, 7);
        heart.cubicTo(-17, -4, -5, -12, 0, -6);
        heart.cubicTo(5, -12, 17, -4, 0, 7);
    }

    private void oval(Canvas c, float x, float y, float rx, float ry, int color) {
        brush.setColor(color);
        rect.set(x-rx, y-ry, x+rx, y+ry);
        c.drawOval(rect, brush);
    }

    private void limb(Canvas c, float x, float y, float endX, float endY, float width, int color) {
        brush.setColor(color);
        brush.setStrokeWidth(width);
        c.drawLine(x, y, endX, endY, brush);
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (!paused && last != 0) phase += Math.min(60, now - last) * Math.PI * 2 / (slow ? 8000 : 4000);
        last = now;
        float depth = (float) ((1 - Math.cos(phase)) / 2);
        float scale = Math.min(getWidth() / 305f, getHeight() / 260f);
        c.drawColor(0xffe6f0fc);
        c.translate(getWidth() / 2f, (getHeight() - 260 * scale) / 2);
        c.scale(scale, scale);
        oval(c, 0, 242, 89, 8, 0xffc7d9ed);
        int white = 0xfffcfdff, shade = 0xffb7cde3, blue = 0xff20518c, ink = 0xff173452;
        float hip = 139 + 48 * depth;
        for (int side : SIDES) {
            float ankle = side * 33, knee = side * (28 + depth * 14);
            float level = 188 + depth * 4;
            limb(c, ankle, 229, knee, level, 24, shade);
            limb(c, ankle, 228, knee, level, 19, white);
            limb(c, knee, level, side * 17, hip, 28, white);
            limb(c, side * 17, hip, knee, (hip + level) / 2, 31, blue);
            oval(c, ankle + side * 4, 234, 19, 9, shade);
            oval(c, ankle + side * 4, 232, 18, 8, white);
        }
        oval(c, 0, hip, 32, 18, blue);
        float shoulder = hip - 62 + 9 * depth;
        oval(c, 0, (shoulder + hip) / 2, 32, (hip - shoulder) / 2 + 5, shade);
        oval(c, 0, (shoulder + hip) / 2 - 2, 30, (hip - shoulder) / 2 + 4, white);
        c.save();
        c.translate(13, shoulder + 16);
        brush.setColor(0xffce3440);
        c.drawPath(heart, brush);
        c.restore();
        for (int side : SIDES) {
            float x = side * (53 + depth * 15);
            float hand = shoulder + 71 - depth * 6;
            limb(c, side * 25, shoulder + 10, x, hand, 20, shade);
            limb(c, side * 26, shoulder + 10, x, hand, 16, white);
            limb(c, x - 13, hand, x + 13, hand, 6, ink);
            oval(c, x, hand, 9, 9, white);
            for (int edge : SIDES) {
                oval(c, x + edge * 13, hand, 7, 13, ink);
                oval(c, x + edge * 13, hand - 2, 4, 8, blue);
            }
        }
        c.translate(0, shoulder - 24);
        oval(c, 0, 0, 34, 36, shade);
        oval(c, 0, -2, 32, 34, white);
        for (int side : SIDES) {
            oval(c, side * 12, -4, 6, 8, ink);
            oval(c, side * 12 - 2, -7, 2, 2, white);
            limb(c, side * 8, -17, side * 16, -18, 3, ink);
        }
        brush.setStyle(Paint.Style.STROKE);
        rect.set(-11, 4, 11, 18);
        c.drawArc(rect, 15, 150, false, brush);
        brush.setStyle(Paint.Style.FILL);
        if (!paused && isShown()) postInvalidateDelayed(24);
    }
}
