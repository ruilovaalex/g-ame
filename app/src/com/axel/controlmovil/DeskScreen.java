package com.axel.controlmovil;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pantalla de mouse (panel táctil) y teclado. */
final class DeskScreen extends LinearLayout {
    private static final int VK_BACK = 0x08, VK_TAB = 0x09, VK_RETURN = 0x0D, VK_ESCAPE = 0x1B,
            VK_LEFT = 0x25, VK_UP = 0x26, VK_RIGHT = 0x27, VK_DOWN = 0x28, VK_WIN = 0x5B;

    private final DeskLink link;
    private final Theme theme;
    private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
    private final TextView pad;
    private float lastX, lastY, startX, startY, restX, restY, scrollRest;
    private long downAt;
    private int fingers;
    private boolean moved;

    DeskScreen(Context context, DeskLink link, Theme theme, Runnable onMenu) {
        super(context);
        this.link = link;
        this.theme = theme;
        setOrientation(VERTICAL);
        setWillNotDraw(false);

        // Fila de arriba: queda visible aunque se abra el teclado del celular.
        LinearLayout top = row();
        EditText text = new EditText(context);
        text.setHint("Toca aquí para escribir");
        text.setSingleLine();
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        text.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_SEND);
        text.setTextColor(theme.text);
        text.setHintTextColor(theme.soft);
        watch(text);
        top.addView(text, new LayoutParams(0, -2, 3));
        top.addView(key("Borrar", VK_BACK), cell());
        top.addView(key("Enter", VK_RETURN), cell());
        top.addView(key("Esc", VK_ESCAPE), cell());
        top.addView(key("Tab", VK_TAB), cell());
        top.addView(key("Win", VK_WIN), cell());
        Button menu = button("MENÚ");
        menu.setOnClickListener(v -> {
            ((InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(getWindowToken(), 0);
            onMenu.run();
        });
        top.addView(menu, cell());
        addView(top);

        LinearLayout middle = row();
        pad = new TextView(context);
        pad.setGravity(Gravity.CENTER);
        pad.setTextColor(theme.soft);
        pad.setBackgroundColor(theme.card);
        pad.setText("Un dedo: mover · tocar: clic\nDos dedos: desplazar · tocar: clic derecho");
        pad.setOnTouchListener((v, e) -> touch(v, e));
        middle.addView(pad, new LayoutParams(0, -1, 1));
        LinearLayout arrows = new LinearLayout(context);
        arrows.setOrientation(VERTICAL);
        int[] codes = {VK_UP, VK_LEFT, VK_RIGHT, VK_DOWN};
        String[] labels = {"▲", "◀", "▶", "▼"};
        for (int i = 0; i < codes.length; i++) arrows.addView(key(labels[i], codes[i]), new LayoutParams(-1, 0, 1));
        int width = Math.round(70 * getResources().getDisplayMetrics().density);
        middle.addView(arrows, new LayoutParams(width, -1));
        addView(middle, new LayoutParams(-1, 0, 1));

        LinearLayout bottom = row();
        bottom.addView(mouseButton("Clic izquierdo", 0), cell());
        bottom.addView(mouseButton("Clic derecho", 1), cell());
        addView(bottom, new LayoutParams(-1, Math.round(64 * getResources().getDisplayMetrics().density)));
    }

    void setStatus(String status) {
        String help = "Un dedo: mover · tocar: clic\nDos dedos: desplazar · tocar: clic derecho";
        pad.setText(status + "\n\n" + help);
    }

    @Override
    protected void onDraw(android.graphics.Canvas canvas) {
        theme.backdrop(canvas, paint, getWidth(), getHeight(), 3);
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(HORIZONTAL);
        return row;
    }

    private static LayoutParams cell() {
        return new LayoutParams(0, -1, 1);
    }

    private Button button(String label) {
        Button b = new Button(getContext());
        b.setText(label);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        b.setTextColor(theme.text);
        android.graphics.drawable.GradientDrawable shape = theme.pill(false, getResources().getDisplayMetrics().density);
        shape.setCornerRadius(12 * getResources().getDisplayMetrics().density);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(theme.accent), shape, null));
        return b;
    }

    private Button key(String label, int code) {
        Button b = button(label);
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            link.send(DeskLink.KEY, code, 0, 0);
        });
        return b;
    }

    /** Se puede mantener apretado mientras se mueve el dedo en el panel, para arrastrar. */
    private Button mouseButton(String label, int which) {
        Button b = button(label);
        b.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                v.setPressed(true);
                link.send(DeskLink.BUTTON, which, 1, 0);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                v.setPressed(false);
                link.send(DeskLink.BUTTON, which, 0, 0);
            }
            return true;
        });
        return b;
    }

    private void watch(EditText text) {
        text.addTextChangedListener(new TextWatcher() {
            private String before = "";

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // Compara con lo anterior: borra lo que sobra y escribe lo nuevo.
                String now = s.toString();
                int same = 0;
                while (same < now.length() && same < before.length() && now.charAt(same) == before.charAt(same)) same++;
                for (int i = same; i < before.length(); i++) link.send(DeskLink.KEY, VK_BACK, 0, 0);
                for (int i = same; i < now.length(); i++) link.send(DeskLink.CHAR, 0, now.charAt(i), 0);
                before = now;
            }
        });
        text.setOnEditorActionListener((v, action, event) -> {
            link.send(DeskLink.KEY, VK_RETURN, 0, 0);
            return true;
        });
        text.setOnKeyListener((v, code, event) -> {
            if (code == KeyEvent.KEYCODE_DEL && event.getAction() == KeyEvent.ACTION_DOWN && text.length() == 0) {
                link.send(DeskLink.KEY, VK_BACK, 0, 0);
            }
            return false;
        });
    }

    private boolean touch(View view, MotionEvent e) {
        float x = 0, y = 0;
        for (int i = 0; i < e.getPointerCount(); i++) {
            x += e.getX(i);
            y += e.getY(i);
        }
        x /= e.getPointerCount();
        y /= e.getPointerCount();
        float slop = 10 * getResources().getDisplayMetrics().density;

        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downAt = e.getEventTime();
                fingers = 1;
                moved = false;
                startX = lastX = x;
                startY = lastY = y;
                restX = restY = scrollRest = 0;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_POINTER_UP:
                fingers = Math.max(fingers, e.getPointerCount());
                // El centro salta al cambiar el número de dedos: se reinicia la referencia.
                int skip = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1;
                float sx = 0, sy = 0;
                int n = 0;
                for (int i = 0; i < e.getPointerCount(); i++) {
                    if (i == skip) continue;
                    sx += e.getX(i);
                    sy += e.getY(i);
                    n++;
                }
                startX = lastX = sx / n;
                startY = lastY = sy / n;
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = x - lastX, dy = y - lastY;
                lastX = x;
                lastY = y;
                if (Math.hypot(x - startX, y - startY) > slop) moved = true;
                if (!moved) break;
                if (e.getPointerCount() >= 2) {
                    scrollRest += dy * 3;
                    int wheel = (int) scrollRest;
                    if (Math.abs(wheel) >= 20) {
                        link.send(DeskLink.WHEEL, 0, wheel, 0);
                        scrollRest -= wheel;
                    }
                } else {
                    // Más rápido el dedo, más lejos va el puntero.
                    float speed = 1.2f + Math.min(1.8f, (float) Math.hypot(dx, dy) / 25f);
                    restX += dx * speed;
                    restY += dy * speed;
                    int mx = (int) restX, my = (int) restY;
                    if (mx != 0 || my != 0) {
                        link.send(DeskLink.MOVE, 0, mx, my);
                        restX -= mx;
                        restY -= my;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
                if (!moved && e.getEventTime() - downAt < 300) {
                    int which = fingers >= 2 ? 1 : 0;
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    link.send(DeskLink.BUTTON, which, 1, 0);
                    link.send(DeskLink.BUTTON, which, 0, 0);
                }
                break;
            default:
                break;
        }
        return true;
    }
}
