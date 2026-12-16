package com.limelight.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Shared geometry in the caller’s layout units. */
public final class ArrowSnap {
    private ArrowSnap() {}
    private static float clamp(float v, float lo, float hi) {
        return Math.max(Math.min(lo, hi), Math.min(v, hi));
    }

    public static RectF fit(float cx, float cy, float w, float h, float width, float height) {
        w = Math.min(w, width);
        h = Math.min(h, height);
        float x = clamp(cx - w / 2, 0, width - w);
        float y = clamp(cy - h / 2, 0, height - h);
        return new RectF(x, y, x + w, y + h);
    }

    public static void grid(Canvas canvas, Paint paint, float width, float height, float step, float dp) {
        if (step <= 0) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x70cba6d9);
        for (float x = step; x < width; x += step) {
            for (float y = step; y < height; y += step) canvas.drawCircle(x, y, dp, paint);
        }
    }

}
