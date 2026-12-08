package com.axel.controlmovil;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;

/** Los tres temas (los mismos del receptor) y sus fondos. */
final class Theme {
    static final Theme[] ALL = {
            new Theme("Ondas", 0xff0a2a6b, 0xff04102e, 0xff4fc3ff, 0xfff2f8ff, 0xff9fbbe6, 0x1cffffff, 0x55ffffff),
            new Theme("Cristal", 0xff05050f, 0xff141044, 0xff8b7bff, 0xffeeeaff, 0xffa39ccc, 0x17ffffff, 0x4cffffff),
            new Theme("Plata", 0xffeef2f7, 0xffa9b6c8, 0xff1653d6, 0xff0f1b33, 0xff44546e, 0x99ffffff, 0xffffffff),
    };

    final String name;
    final int top, bottom, accent, text, soft, card, edge;

    private Theme(String name, int top, int bottom, int accent, int text, int soft, int card, int edge) {
        this.name = name;
        this.top = top;
        this.bottom = bottom;
        this.accent = accent;
        this.text = text;
        this.soft = soft;
        this.card = card;
        this.edge = edge;
    }

    boolean light() {
        return name.equals("Plata");
    }

    /** Color del texto que va encima del color de acento. */
    int onAccent() {
        return light() ? 0xffffffff : bottom;
    }

    /** Píldora de cristal para los botones. */
    GradientDrawable pill(boolean strong, float density) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                strong ? new int[]{blend(accent, 0xffffffff, 0.35f), accent, accent} : new int[]{card, card, card});
        d.setCornerRadius(100 * density);
        d.setStroke(Math.max(1, Math.round(density)), edge);
        return d;
    }

    private static int blend(int a, int b, float f) {
        int r = Math.round(((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int g = Math.round(((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bl = Math.round((a & 255) * (1 - f) + (b & 255) * f);
        return 0xff000000 | (r << 16) | (g << 8) | bl;
    }

    private static int alpha(int color, int a) {
        return (color & 0xffffff) | (a << 24);
    }

    void backdrop(Canvas canvas, Paint paint, int w, int h, float time) {
        float u = h / 100f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff000000);
        paint.setShader(new LinearGradient(0, 0, 0, h, top, bottom, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        if (name.equals("Ondas")) {
            paint.setColor(alpha(accent, 22));
            for (int k = 0; k < 3; k++) {
                Path wave = new Path();
                wave.moveTo(0, h);
                for (float x = 0; x <= w + 2 * u; x += 2 * u) {
                    double y = h * 0.62f + k * 4 * u + Math.sin(x / (16 * u) + time * (0.5 + k * 0.2) + k * 2) * (7 - k * 1.5) * u;
                    wave.lineTo(x, (float) y);
                }
                wave.lineTo(w, h);
                wave.close();
                canvas.drawPath(wave, paint);
            }
        } else if (name.equals("Cristal")) {
            for (int i = 0; i * 9 * u < w; i++) {
                float height = (12 + i * 11 % 32) * u;
                float x = i * 9 * u + u;
                paint.setColor(0xff000000);
                paint.setShader(new LinearGradient(0, h - height, 0, h, alpha(accent, 70), alpha(accent, 5), Shader.TileMode.CLAMP));
                canvas.drawRect(x, h - height, x + 4 * u, h, paint);
            }
            paint.setShader(null);
            paint.setColor(alpha(accent, 120));
            for (int i = 0; i < 26; i++) {
                float x = (i * 97 % 460) / 460f * w;
                float y = h - ((i * 9 + time * (2 + i % 5)) % 100) * u;
                canvas.drawCircle(x, y, 0.35f * u, paint);
            }
        } else {
            paint.setColor(0x23ffffff);
            for (float y = 0; y < h; y += u * 0.6f) canvas.drawRect(0, y, w, y + 1, paint);
            float sx = (time * 12 * u) % (w + 80 * u) - 20 * u;
            Path shine = new Path();
            shine.moveTo(sx, 0);
            shine.lineTo(sx + 14 * u, 0);
            shine.lineTo(sx - 18 * u, h);
            shine.lineTo(sx - 32 * u, h);
            shine.close();
            paint.setColor(0x37ffffff);
            canvas.drawPath(shine, paint);
            paint.setColor(0xffffffff);
            star(canvas, paint, w * 0.93f, 10 * u, 3.5f * u);
            star(canvas, paint, w * 0.89f, 15 * u, 1.7f * u);
            star(canvas, paint, w * 0.06f, 90 * u, 2.4f * u);
        }
    }

    private static void star(Canvas canvas, Paint paint, float x, float y, float r) {
        float s = r * 0.18f;
        Path p = new Path();
        p.moveTo(x, y - r);
        p.lineTo(x + s, y - s);
        p.lineTo(x + r, y);
        p.lineTo(x + s, y + s);
        p.lineTo(x, y + r);
        p.lineTo(x - s, y + s);
        p.lineTo(x - r, y);
        p.lineTo(x - s, y - s);
        p.close();
        canvas.drawPath(p, paint);
    }
}
