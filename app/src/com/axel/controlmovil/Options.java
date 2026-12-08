package com.axel.controlmovil;

import android.content.SharedPreferences;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** Ajustes guardados y definición de los combos. */
final class Options {
    static final int COMBOS = 4;

    // Números: 0-14 botones, 16-19 direcciones del stick izquierdo, 20 y 21 gatillos.
    static final int STICK_UP = 16, STICK_DOWN = 17, STICK_LEFT = 18, STICK_RIGHT = 19;
    static final int[] IDS = {0, 1, 2, 3, 4, 5, 20, 21, 10, 11, 12, 13, 16, 17, 18, 19};
    private static final String[] XBOX = {"A", "B", "X", "Y", "LB", "RB", "LT", "RT",
            "▲", "▼", "◀", "▶", "S▲", "S▼", "S◀", "S▶"};
    private static final String[] PS = {"✕", "○", "□", "△", "L1", "R1", "L2", "R2",
            "▲", "▼", "◀", "▶", "S▲", "S▼", "S◀", "S▶"};

    static final String[] GESTURES = {"Deslizar arriba", "Deslizar abajo", "Deslizar a la izquierda",
            "Deslizar a la derecha", "Hacer un círculo"};

    static String label(int id, boolean ps) {
        for (int i = 0; i < IDS.length; i++) {
            if (IDS[i] == id) return (ps ? PS : XBOX)[i];
        }
        return "?";
    }

    static String playerName(SharedPreferences p) {
        String name = p.getString("name", "").trim();
        return name.isEmpty() ? Build.MODEL : name;
    }

    static boolean floating(SharedPreferences p) {
        return p.getBoolean("floating", true);
    }

    /** 0 apagada, 1 baja, 2 media, 3 alta. */
    static int vibration(SharedPreferences p) {
        return p.getInt("vibration", 2);
    }

    /** La palanca arcade envia cruceta, o stick izquierdo para juegos que solo leen stick. */
    static boolean leverAsStick(SharedPreferences p) {
        return p.getBoolean("leverStick", false);
    }

    static boolean buzzPerButton(SharedPreferences p) {
        return p.getBoolean("buzzButtons", true);
    }

    /** Futbol: empujar el stick mas alla del borde tambien corre. */
    static boolean autoSprint(SharedPreferences p) {
        return p.getBoolean("autoSprint", true);
    }

    static boolean smartFit(SharedPreferences p) {
        return p.getBoolean("smartFit", true);
    }

    static boolean autoPause(SharedPreferences p) {
        return p.getBoolean("autopause", true);
    }

    /** Botón que se mantiene al agitar el celular, o -1. */
    static int shake(SharedPreferences p) {
        return p.getInt("shake", -1);
    }

    static boolean combosOn(SharedPreferences p) {
        return p.getBoolean("combos", false);
    }

    static boolean gesturesOn(SharedPreferences p) {
        return combosOn(p) && p.getBoolean("gestures", false);
    }

    /** Combo (0-3) que lanza un gesto, o -1. */
    static int gesture(SharedPreferences p, int index) {
        return p.getInt("g" + index, -1);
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
        // Un combo armado a mano reemplaza al grabado.
        p.edit().putString("combo" + index, text.toString()).remove("rec" + index).apply();
    }

    /** Pasos grabados jugando: {botones, milisegundos}. */
    static List<int[]> recording(SharedPreferences p, int index) {
        List<int[]> steps = new ArrayList<>();
        for (String part : p.getString("rec" + index, "").split(";")) {
            String[] two = part.split(":");
            if (two.length == 2) steps.add(new int[]{Integer.parseInt(two[0]), Integer.parseInt(two[1])});
        }
        return steps;
    }

    static void saveRecording(SharedPreferences p, int index, List<int[]> steps) {
        StringBuilder text = new StringBuilder();
        for (int[] s : steps) text.append(s[0]).append(':').append(s[1]).append(';');
        p.edit().putString("rec" + index, text.toString()).remove("combo" + index).apply();
    }

    static boolean empty(SharedPreferences p, int index) {
        return combo(p, index).isEmpty() && recording(p, index).isEmpty();
    }

    /** true: los botones se pulsan uno tras otro. false: todos a la vez. */
    static boolean inOrder(SharedPreferences p, int index) {
        return p.getBoolean("order" + index, false);
    }

    /** Un combo "a la vez" se mantiene mientras se toca su botón. */
    static boolean held(SharedPreferences p, int index) {
        return recording(p, index).isEmpty() && !inOrder(p, index);
    }

    /** El combo convertido en pasos para reproducirlo solo. */
    static List<int[]> steps(SharedPreferences p, int index) {
        List<int[]> steps = recording(p, index);
        if (!steps.isEmpty()) return steps;
        List<Integer> list = combo(p, index);
        if (list.isEmpty()) return steps;
        if (inOrder(p, index)) {
            for (int id : list) {
                steps.add(new int[]{1 << id, 70});
                steps.add(new int[]{0, 50});
            }
        } else {
            int mask = 0;
            for (int id : list) mask |= 1 << id;
            steps.add(new int[]{mask, 150});
        }
        return steps;
    }
}
