package com.axel.controlmovil;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Ajustes repartidos en cuatro pestanas para no abrumar. */
final class SettingsScreen extends ScrollView {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SharedPreferences prefs;
    private final Theme theme;
    private final Haptics haptics;
    private final Runnable onBack;
    private final float density;
    private final LinearLayout box;

    SettingsScreen(Context context, SharedPreferences prefs, Haptics haptics, Runnable onBack) {
        super(context);
        this.prefs = prefs;
        this.haptics = haptics;
        this.onBack = onBack;
        theme = Theme.ALL[prefs.getInt("theme", 0)];
        density = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(16), dp(28), dp(28));
        addView(box);
        build();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.translate(0, getScrollY());
        theme.backdrop(canvas, paint, getWidth(), getHeight(), 3);
        canvas.restore();
    }

    private static final String[] TABS = {"General", "Control", "Vibración", "Combos"};
    private int tab;

    private void build() {
        box.removeAllViews();
        // Una sola barra: volver y las cuatro pestañas.
        LinearLayout top = row();
        Button back = pill("◀  Volver", false);
        back.setOnClickListener(v -> onBack.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(40), 1);
        p.rightMargin = dp(20);
        top.addView(back, p);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            Button b = pill(TABS[i], tab == i);
            b.setOnClickListener(v -> {
                tab = index;
                build();
                scrollTo(0, 0);
            });
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, dp(40), 1);
            q.rightMargin = dp(6);
            top.addView(b, q);
        }
        if (tab == 0) general();
        else if (tab == 1) controlTab();
        else if (tab == 2) vibrationTab();
        else combosTab();
    }

    private void general() {
        section("Tu nombre", "Así te verá la PC. Se aplica al volver a conectar.", "app");
        EditText name = new EditText(getContext());
        name.setSingleLine();
        name.setText(prefs.getString("name", ""));
        name.setHint(android.os.Build.MODEL);
        name.setTextColor(theme.text);
        name.setHintTextColor(theme.soft);
        name.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        name.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                prefs.edit().putString("name", s.toString()).apply();
            }
        });
        box.addView(name);

        section("Pausa automática", "Si te llaman, sales de la app o se corta la señal, se pulsa Start en el juego.", "jugadores");
        boolean pause = Options.autoPause(prefs);
        LinearLayout pauses = row();
        chip(pauses, "Activada", pause, () -> prefs.edit().putBoolean("autopause", true).apply());
        chip(pauses, "Apagada", !pause, () -> prefs.edit().putBoolean("autopause", false).apply());

        boolean psNames = prefs.getInt("mode", HomeScreen.XBOX) == HomeScreen.PLAYSTATION;
        section("Agitar", "Sacude el celular para mantener un botón (por ejemplo, cargar energía).", "vibracion");
        LinearLayout shakes = row();
        int shake = Options.shake(prefs);
        chip(shakes, "No", shake < 0, () -> prefs.edit().putInt("shake", -1).apply());
        for (int id : new int[]{0, 1, 2, 3, 4, 5, 20, 21}) {
            chip(shakes, Options.label(id, psNames), shake == id, () -> prefs.edit().putInt("shake", id).apply());
        }
    }

    private void controlTab() {
        section("Stick flotante", "El stick aparece donde pones el dedo.", "stick");
        boolean floating = Options.floating(prefs);
        LinearLayout row = row();
        chip(row, "Activado", floating, () -> prefs.edit().putBoolean("floating", true).apply());
        chip(row, "Fijo", !floating, () -> prefs.edit().putBoolean("floating", false).apply());

        if (prefs.getInt("mode", HomeScreen.XBOX) == HomeScreen.ARCADE) {
            section("Palanca arcade", "Si el juego no responde a la palanca, cambia a Stick.", "stick");
            boolean asStick = Options.leverAsStick(prefs);
            LinearLayout levers = row();
            chip(levers, "Cruceta", !asStick, () -> prefs.edit().putBoolean("leverStick", false).apply());
            chip(levers, "Stick", asStick, () -> prefs.edit().putBoolean("leverStick", true).apply());
        }

        int control = prefs.getInt("mode", HomeScreen.XBOX);
        if (control == HomeScreen.FIFA || control == HomeScreen.EFOOTBALL) {
            section("Correr con el stick", "Empuja el stick más allá del borde para correr.", "stick");
            boolean sprint = Options.autoSprint(prefs);
            LinearLayout sprints = row();
            chip(sprints, "Activado", sprint, () -> prefs.edit().putBoolean("autoSprint", true).apply());
            chip(sprints, "Solo con CORRER", !sprint, () -> prefs.edit().putBoolean("autoSprint", false).apply());
        }

        section("Control inteligente", "Aprende dónde caen tus dedos y acomoda un poco los botones la próxima vez.", "ajustes");
        boolean smart = Options.smartFit(prefs);
        LinearLayout smarts = row();
        chip(smarts, "Activado", smart, () -> prefs.edit().putBoolean("smartFit", true).apply());
        chip(smarts, "Apagado", !smart, () -> prefs.edit().putBoolean("smartFit", false).apply());
        chip(smarts, "Volver a lo original", false, () -> SmartFit.reset(prefs));
    }

    private void vibrationTab() {
        section("Vibración", "Al tocar los botones y cuando lo pide el juego.", "vibracion");
        LinearLayout row = row();
        String[] levels = {"Apagada", "Baja", "Media", "Alta"};
        for (int i = 0; i < levels.length; i++) {
            int level = i;
            chip(row, levels[i], Options.vibration(prefs) == i, () -> {
                prefs.edit().putInt("vibration", level).apply();
                haptics.level = level;
                haptics.tap();
            });
        }

        section("Vibración por botón", "Cada botón se siente distinto: corto, largo, doble o triple.", "vibracion");
        boolean perButton = Options.buzzPerButton(prefs);
        LinearLayout buzzes = row();
        chip(buzzes, "Distinta", perButton, () -> prefs.edit().putBoolean("buzzButtons", true).apply());
        chip(buzzes, "Igual en todos", !perButton, () -> prefs.edit().putBoolean("buzzButtons", false).apply());
    }

    private void combosTab() {
        section("Botones combo", "Un toque pulsa varios botones. Algunos juegos en línea los prohíben.", "combo");
        boolean on = Options.combosOn(prefs);
        LinearLayout row = row();
        chip(row, "Apagados", !on, () -> prefs.edit().putBoolean("combos", false).apply());
        chip(row, "Activados", on, () -> prefs.edit().putBoolean("combos", true).apply());
        if (!on) return;
        for (int i = 0; i < Options.COMBOS; i++) comboEditor(i);

        section("Gestos", "Desliza en el centro del control para lanzar un combo.", "stick");
        boolean gestures = Options.gesturesOn(prefs);
        LinearLayout choice = row();
        chip(choice, "Apagados", !gestures, () -> prefs.edit().putBoolean("gestures", false).apply());
        chip(choice, "Activados", gestures, () -> prefs.edit().putBoolean("gestures", true).apply());
        if (!gestures) return;
        for (int g = 0; g < Options.GESTURES.length; g++) {
            int index = g;
            box.addView(label(Options.GESTURES[g], 14, theme.text, false));
            LinearLayout options = row();
            int current = Options.gesture(prefs, g);
            chip(options, "Nada", current < 0, () -> prefs.edit().putInt("g" + index, -1).apply());
            for (int c = 0; c < Options.COMBOS; c++) {
                int combo = c;
                chip(options, "C" + (c + 1), current == c, () -> prefs.edit().putInt("g" + index, combo).apply());
            }
        }
    }

    private void comboEditor(int index) {
        boolean ps = prefs.getInt("mode", HomeScreen.XBOX) == HomeScreen.PLAYSTATION;
        List<Integer> combo = Options.combo(prefs, index);
        boolean order = Options.inOrder(prefs, index);
        StringBuilder text = new StringBuilder();
        for (int id : combo) {
            if (text.length() > 0) text.append(order ? "  →  " : "  +  ");
            text.append(Options.label(id, ps));
        }
        int steps = Options.recording(prefs, index).size();
        if (steps > 0) text.append("Grabado jugando (").append(steps).append(" pasos). Tocar un botón de abajo lo reemplaza.");
        section("Combo " + (index + 1), text.length() > 0 ? text.toString() : "Vacío: toca los botones que quieras, en orden.", "combo");

        // Dos filas: botones y cruceta, y direcciones del stick (S).
        LinearLayout keys = row();
        for (int k = 0; k < Options.IDS.length; k++) {
            if (k == 8) keys = row();
            int id = Options.IDS[k];
            chip(keys, Options.label(id, ps), false, () -> {
                List<Integer> list = Options.combo(prefs, index);
                if (list.size() < 8) list.add(id);
                Options.saveCombo(prefs, index, list);
            });
        }        LinearLayout row = row();
        chip(row, "A la vez", !order, () -> prefs.edit().putBoolean("order" + index, false).apply());
        chip(row, "Uno tras otro", order, () -> prefs.edit().putBoolean("order" + index, true).apply());
        chip(row, "Vaciar", false, () -> Options.saveCombo(prefs, index, new java.util.ArrayList<>()));
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private void section(String title, String help, String icon) {
        TextView t = label(title, 17, theme.text, true);
        Icons.put(t, icon, 36);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(0, dp(16), 0, 0);
        box.addView(t);
        box.addView(label(help, 13, theme.soft, false));
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(6);
        box.addView(row, p);
        return row;
    }

    private void chip(LinearLayout row, String text, boolean strong, Runnable action) {
        Button b = pill(text, strong);
        b.setOnClickListener((View v) -> {
            action.run();
            int y = getScrollY();
            build();
            post(() -> scrollTo(0, y));
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(40), 1);
        p.rightMargin = dp(6);
        row.addView(b, p);
    }

    private Button pill(String text, boolean strong) {
        Button b = new Button(getContext());
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(strong ? theme.onAccent() : theme.text);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(theme.pill(strong, density));
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setGravity(Gravity.CENTER);
        return b;
    }
}
