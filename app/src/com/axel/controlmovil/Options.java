package com.axel.controlmovil;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Ajustes guardados: stick flotante, vibración y botones combo. */
final class Options {
    static final int COMBOS = 4;

    // Botones que se pueden meter en un combo, con el número que usa el control.
    static final int[] IDS = {0, 1, 2, 3, 4, 5, 20, 21, 10, 11, 12, 13};
    private static final String[] XBOX = {"A", "B", "X", "Y", "LB", "RB", "LT", "RT", "▲", "▼", "◀", "▶"};
    private static final String[] PS = {"✕", "○", "□", "△", "L1", "R1", "L2", "R2", "▲", "▼", "◀", "▶"};

    static String label(int id, boolean ps) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i] == id) return (ps ? PS : XBOX)[i];
        }
        return "?";
    }

    static boolean floating(SharedPreferences p) {
        return p.getBoolean("floating", true);
    }

    /** 0 apagada, 1 baja, 2 media, 3 alta. */
    static int vibration(SharedPreferences p) {
        return p.getInt("vibration", 2);
    }

    static boolean combosOn(SharedPreferences p) {
        return p.getBoolean("combos", false);
    }

    static List<Integer> combo(SharedPreferences p, int index) {
        List<Integer> list = new ArrayList<>();
        for (String part : p.getString("combo" + index, "").split(",")) {
            if (!part.isEmpty()) list.add(Integer.parseInt(part));
        }
        return list;
    }

    static void saveCombo(SharedPreferences p, int index, List<Integer> list) {
        StringBuilder text = new StringBuilder();
        for (int id : list) text.append(id).append(',');
        p.edit().putString("combo" + index, text.toString()).apply();
    }

    /** true: los botones se pulsan uno tras otro. false: todos a la vez. */
    static boolean inOrder(SharedPreferences p, int index) {
        return p.getBoolean("order" + index, false);
    }
}
