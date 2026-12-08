package com.axel.controlmovil;

import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/**
 * Control inteligente: aprende dónde caen tus dedos y, la próxima vez que se abre
 * el control, acerca un poco los botones y sticks a ese sitio.
 * Las distancias van en "unidades" de la pantalla, medidas desde la posición original.
 */
final class SmartFit {
    static final int LEFT_STICK = 40, RIGHT_STICK = 41, LEVER = 42;
    private static final int ENOUGH = 25; // toques antes de mover algo

    private final SharedPreferences prefs;
    private final String prefix;
    private final boolean on;
    // Lo aprendido hasta ahora, y la foto con la que se acomodó este control.
    private final Map<Integer, float[]> learned = new HashMap<>();
    private final Map<Integer, float[]> applied = new HashMap<>();

    SmartFit(SharedPreferences prefs, int mode) {
        this.prefs = prefs;
        this.prefix = "fit" + mode + "_";
        this.on = Options.smartFit(prefs);
    }

    private float[] data(int id) {
        float[] v = learned.get(id);
        if (v == null) {
            v = new float[3]; // x, y, toques
            String[] parts = prefs.getString(prefix + id, "").split(",");
            if (parts.length == 3) {
                for (int i = 0; i < 3; i++) v[i] = Float.parseFloat(parts[i]);
            }
            learned.put(id, v);
            applied.put(id, v.clone());
        }
        return v;
    }

    void touch(int id, float dx, float dy) {
        if (!on) return;
        float[] v = data(id);
        v[2] = Math.min(v[2] + 1, 200);
        // Promedio que sigue adaptándose si cambias de forma de agarrar.
        float step = 1f / Math.min(v[2], 40);
        v[0] += (dx - v[0]) * step;
        v[1] += (dy - v[1]) * step;
    }

    /** Cuánto mover, sin pasarse del límite. */
    float[] offset(int id, float limit) {
        data(id);
        float[] v = applied.get(id);
        if (!on || v[2] < ENOUGH) return new float[]{0, 0};
        return new float[]{Math.max(-limit, Math.min(limit, v[0])), Math.max(-limit, Math.min(limit, v[1]))};
    }

    void save() {
        if (!on) return;
        SharedPreferences.Editor editor = prefs.edit();
        for (Map.Entry<Integer, float[]> e : learned.entrySet()) {
            float[] v = e.getValue();
            editor.putString(prefix + e.getKey(), v[0] + "," + v[1] + "," + v[2]);
        }
        editor.apply();
    }

    /** Olvida lo aprendido en todos los controles. */
    static void reset(SharedPreferences prefs) {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.matches("fit\\d+_\\d+")) editor.remove(key);
        }
        editor.apply();
    }
}
