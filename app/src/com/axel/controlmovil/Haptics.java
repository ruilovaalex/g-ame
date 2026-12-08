package com.axel.controlmovil;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * Vibración con intensidad. La fuerza se logra con la duración y las pausas,
 * porque muchos celulares no permiten regular la potencia del motor.
 */
final class Haptics {
    private final Vibrator vibrator;
    static final int SHORT = 0, LONG = 1, DOUBLE = 2, TRIPLE = 3, SOFT = 4;
    int level = 2;
    private boolean rumbling;

    Haptics(Context context) {
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }

    /** Toque corto al presionar un botón. */
    void tap() {
        if (level == 0 || rumbling) return;
        long ms = level == 1 ? 8 : level == 2 ? 18 : 35;
        if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        else vibrator.vibrate(ms);
    }

    /** Toque con "firma" propia para reconocer el botón sin mirar. */
    void tap(int style) {
        if (level == 0 || rumbling) return;
        long base = level == 1 ? 10 : level == 2 ? 22 : 38;
        if (style == LONG) pulse(new long[]{0, base * 4});
        else if (style == DOUBLE) pulse(new long[]{0, base, 60, base});
        else if (style == TRIPLE) pulse(new long[]{0, base, 45, base, 45, base});
        else if (style == SOFT) pulse(new long[]{0, base / 2 + 3});
        else pulse(new long[]{0, base});
    }

    private void pulse(long[] pattern) {
        if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1));
        else vibrator.vibrate(pattern, -1);
    }

    /** Vibración que pide el juego; dura hasta que el juego la apague. */
    void rumble(boolean on) {
        if (!on || level == 0) {
            if (rumbling) vibrator.cancel();
            rumbling = false;
            return;
        }
        if (rumbling) return;
        rumbling = true;
        long[] pattern = level == 1 ? new long[]{0, 12, 28} : level == 2 ? new long[]{0, 25, 15} : new long[]{0, 1000, 0};
        if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
        else vibrator.vibrate(pattern, 0);
    }
}
