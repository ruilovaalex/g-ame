package com.axel.controlmovil;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dibuja el control y traduce los toques a botones y sticks. */
final class PadView extends View {
    // Bits de botones: el mismo orden que usa el receptor.
    private static final int A = 0, B = 1, X = 2, Y = 3, LB = 4, RB = 5, BACK = 6, START = 7,
            L3 = 8, R3 = 9, UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, GUIDE = 14;
    private static final int LT = 20, RT = 21, MENU = 22, COMBO = 24;
    private static final int OWNER_BUTTONS = 0, OWNER_LSTICK = 1, OWNER_RSTICK = 2, OWNER_DPAD = 3;

    private static final class Button {
        final int id;
        final RectF box;
        final boolean round;
        final String label;
        final int color;

        Button(int id, RectF box, boolean round, String label, int color) {
            this.id = id;
            this.box = box;
            this.round = round;
            this.label = label;
            this.color = color;
        }
    }

    private final Link link;
    private final boolean ps;
    private final Theme theme;
    private final Runnable onMenu;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Button> buttons = new ArrayList<>();
    private final Map<Integer, Integer> owners = new HashMap<>();
    private final float[] leftStick = new float[3], rightStick = new float[3], dpad = new float[3];
    private float leftX, leftY, rightX, rightY, unit;
    private int pressed;
    private final SharedPreferences prefs;
    private final Haptics haptics;
    private final boolean floating;
    private final float[] leftHome = new float[2], rightHome = new float[2];
    private final List<List<Integer>> combos = new ArrayList<>();
    private int sequence, step;
    private List<Integer> playing;
    private String status = "Conectando…";

    PadView(Context context, Link link, boolean ps, Theme theme, SharedPreferences prefs, Haptics haptics,
            Runnable onMenu) {
        super(context);
        this.link = link;
        this.ps = ps;
        this.theme = theme;
        this.onMenu = onMenu;
        this.prefs = prefs;
        this.haptics = haptics;
        this.floating = Options.floating(prefs);
        for (int i = 0; i < Options.COMBOS; i++) {
            combos.add(Options.combosOn(prefs) ? Options.combo(prefs, i) : new ArrayList<Integer>());
        }
    }

    void setStatus(String text) {
        if (!text.equals(status)) {
            status = text;
            invalidate();
        }
    }

    private void circle(float[] c, float x, float y, float r) {
        c[0] = x;
        c[1] = y;
        c[2] = r;
    }

    private void add(int id, float x, float y, float halfW, float halfH, boolean round, String label, int color) {
        buttons.add(new Button(id, new RectF(x - halfW, y - halfH, x + halfW, y + halfH), round, label, color));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float u = unit = Math.min(h / 10f, w / 19f);
        float top = (h - 10 * u) / 2;
        buttons.clear();

        // Xbox: stick arriba y cruceta abajo. PlayStation: al revés.
        float upperX = 2.5f * u, upperY = top + 5.5f * u, lowerX = 6.2f * u, lowerY = top + 7.9f * u;
        if (ps) {
            circle(dpad, upperX, upperY, 1.7f * u);
            circle(leftStick, lowerX, lowerY, 1.6f * u);
        } else {
            circle(leftStick, upperX, upperY, 1.7f * u);
            circle(dpad, lowerX, lowerY, 1.6f * u);
        }
        circle(rightStick, w - lowerX, lowerY, 1.6f * u);

        int green = 0xff5ec46a, red = 0xffe4575f, blue = 0xff5a8dee, yellow = 0xfff2c84b;
        int pink = 0xffe58ac6, teal = 0xff4fc9b0, white = theme.text;
        float fx = w - upperX, fy = upperY, d = 1.25f * u, r = 0.72f * u;
        add(A, fx, fy + d, r, r, true, ps ? "✕" : "A", ps ? blue : green);
        add(B, fx + d, fy, r, r, true, ps ? "○" : "B", red);
        add(X, fx - d, fy, r, r, true, ps ? "□" : "X", ps ? pink : blue);
        add(Y, fx, fy - d, r, r, true, ps ? "△" : "Y", ps ? teal : yellow);

        add(LT, 1.9f * u, top + u, 1.6f * u, 0.7f * u, false, ps ? "L2" : "LT", white);
        add(LB, 1.9f * u, top + 2.6f * u, 1.6f * u, 0.65f * u, false, ps ? "L1" : "LB", white);
        add(RT, w - 1.9f * u, top + u, 1.6f * u, 0.7f * u, false, ps ? "R2" : "RT", white);
        add(RB, w - 1.9f * u, top + 2.6f * u, 1.6f * u, 0.65f * u, false, ps ? "R1" : "RB", white);

        float cx = w / 2f;
        add(BACK, cx - 2.4f * u, top + 3.8f * u, u, 0.55f * u, false, ps ? "SHARE" : "BACK", white);
        add(GUIDE, cx, top + 3.8f * u, 0.7f * u, 0.7f * u, true, ps ? "PS" : "◎", white);
        add(START, cx + 2.4f * u, top + 3.8f * u, u, 0.55f * u, false, ps ? "OPTIONS" : "START", white);
        add(L3, 5.6f * u, top + 5.2f * u, 0.6f * u, 0.6f * u, true, "L3", white);
        add(R3, w - 5.6f * u, top + 5.2f * u, 0.6f * u, 0.6f * u, true, "R3", white);
        // Botones combo en el hueco del centro; solo los que tienen algo.
        for (int i = 0; i < Options.COMBOS; i++) {
            if (combos.get(i).isEmpty()) continue;
            add(COMBO + i, cx + (i % 2 == 0 ? -0.95f : 0.95f) * u, top + (i < 2 ? 6f : 7.8f) * u,
                    0.72f * u, 0.72f * u, true, "C" + (i + 1), theme.accent);
        }
        leftHome[0] = leftStick[0];
        leftHome[1] = leftStick[1];
        rightHome[0] = rightStick[0];
        rightHome[1] = rightStick[1];
        add(MENU, cx, top + 0.8f * u, 1.1f * u, 0.5f * u, false, "MENÚ", white);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        theme.backdrop(canvas, paint, getWidth(), getHeight(), 3);
        paint.setTextAlign(Paint.Align.CENTER);

        for (Button b : buttons) {
            boolean on = b.id < 31 && (pressed & (1 << b.id)) != 0;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? b.color : theme.card);
            if (b.round) canvas.drawOval(b.box, paint);
            else canvas.drawRoundRect(b.box, unit * 0.35f, unit * 0.35f, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(unit * 0.06f);
            paint.setColor(theme.edge);
            if (b.round) canvas.drawOval(b.box, paint);
            else canvas.drawRoundRect(b.box, unit * 0.35f, unit * 0.35f, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(on ? theme.onAccent() : b.color);
            paint.setTextSize(b.label.length() > 2 ? unit * 0.45f : unit * 0.7f);
            canvas.drawText(b.label, b.box.centerX(), b.box.centerY() - (paint.ascent() + paint.descent()) / 2, paint);
        }

        drawStick(canvas, leftStick, leftX, leftY);
        drawStick(canvas, rightStick, rightX, rightY);
        drawDpad(canvas);

        paint.setColor(theme.soft);
        paint.setTextSize(unit * 0.5f);
        canvas.drawText(status, getWidth() / 2f, (getHeight() - 10 * unit) / 2 + 2.3f * unit, paint);
    }

    private void drawStick(Canvas canvas, float[] c, float x, float y) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.card);
        canvas.drawCircle(c[0], c[1], c[2], paint);
        paint.setColor(theme.accent);
        canvas.drawCircle(c[0] + x * c[2] * 0.55f, c[1] - y * c[2] * 0.55f, c[2] * 0.48f, paint);
    }

    private void drawDpad(Canvas canvas) {
        float x = dpad[0], y = dpad[1], r = dpad[2], t = r * 0.34f;
        Path cross = new Path();
        cross.addRoundRect(new RectF(x - t, y - r, x + t, y + r), t * 0.4f, t * 0.4f, Path.Direction.CW);
        Path bar = new Path();
        bar.addRoundRect(new RectF(x - r, y - t, x + r, y + t), t * 0.4f, t * 0.4f, Path.Direction.CW);
        cross.op(bar, Path.Op.UNION);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.light() ? 0xaa44546e : 0x44ffffff);
        canvas.drawPath(cross, paint);
        paint.setColor(theme.accent);
        int[] ids = {UP, DOWN, LEFT, RIGHT};
        float[][] at = {{0, -0.68f}, {0, 0.68f}, {-0.68f, 0}, {0.68f, 0}};
        for (int i = 0; i < 4; i++) {
            if ((pressed & (1 << ids[i])) != 0) canvas.drawCircle(x + at[i][0] * r, y + at[i][1] * r, t * 0.8f, paint);
        }
    }

    private static boolean near(float[] c, float x, float y) {
        return Math.hypot(x - c[0], y - c[1]) <= c[2] * 1.2f;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex();

        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            float x = e.getX(index), y = e.getY(index);
            for (Button b : buttons) {
                if (b.id == MENU && b.box.contains(x, y)) {
                    release();
                    onMenu.run();
                    return true;
                }
            }
            int owner = near(leftStick, x, y) ? OWNER_LSTICK
                    : near(rightStick, x, y) ? OWNER_RSTICK
                    : near(dpad, x, y) ? OWNER_DPAD : OWNER_BUTTONS;
            if (floating && owner != OWNER_DPAD && !onButton(x, y) && y > getHeight() * 0.34f) {
                // El stick se centra donde cae el dedo, si ese lado no lo está usando otro.
                if (x < getWidth() * 0.4f && !owners.containsValue(OWNER_LSTICK)) {
                    owner = OWNER_LSTICK;
                    leftStick[0] = x;
                    leftStick[1] = y;
                } else if (x > getWidth() * 0.6f && !owners.containsValue(OWNER_RSTICK)) {
                    owner = OWNER_RSTICK;
                    rightStick[0] = x;
                    rightStick[1] = y;
                }
            }
            owners.put(e.getPointerId(index), owner);
        }
        if (action == MotionEvent.ACTION_CANCEL) {
            release();
            return true;
        }

        int lifted = -1;
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            lifted = e.getPointerId(index);
            owners.remove(lifted);
        }

        // Se recalcula todo el estado a partir de los dedos que siguen en pantalla.
        int now = 0;
        leftX = leftY = rightX = rightY = 0;
        for (int i = 0; i < e.getPointerCount(); i++) {
            Integer owner = owners.get(e.getPointerId(i));
            if (owner == null || e.getPointerId(i) == lifted) continue;
            float x = e.getX(i), y = e.getY(i);
            if (owner == OWNER_LSTICK || owner == OWNER_RSTICK) {
                float[] c = owner == OWNER_LSTICK ? leftStick : rightStick;
                float dx = (x - c[0]) / c[2], dy = (c[1] - y) / c[2];
                float length = (float) Math.hypot(dx, dy);
                if (length > 1) {
                    dx /= length;
                    dy /= length;
                }
                if (owner == OWNER_LSTICK) {
                    leftX = dx;
                    leftY = dy;
                } else {
                    rightX = dx;
                    rightY = dy;
                }
            } else if (owner == OWNER_DPAD) {
                float dx = x - dpad[0], dy = y - dpad[1];
                if (Math.hypot(dx, dy) > dpad[2] * 0.2f) {
                    // 8 direcciones: las diagonales activan dos botones.
                    if (-dy > Math.abs(dx) * 0.41f) now |= 1 << UP;
                    if (dy > Math.abs(dx) * 0.41f) now |= 1 << DOWN;
                    if (-dx > Math.abs(dy) * 0.41f) now |= 1 << LEFT;
                    if (dx > Math.abs(dy) * 0.41f) now |= 1 << RIGHT;
                }
            } else {
                float slack = unit * 0.15f;
                for (Button b : buttons) {
                    if (b.id != MENU && x >= b.box.left - slack && x <= b.box.right + slack
                            && y >= b.box.top - slack && y <= b.box.bottom + slack) {
                        now |= 1 << b.id;
                    }
                }
            }
        }

        int fresh = now & ~pressed;
        if (fresh != 0) haptics.tap();
        pressed = now;
        for (int i = 0; i < Options.COMBOS; i++) {
            if ((fresh & (1 << (COMBO + i))) != 0 && Options.inOrder(prefs, i) && playing == null) {
                playing = combos.get(i);
                step = 0;
                playStep.run();
            }
        }
        // Un stick libre vuelve a su sitio.
        if (!owners.containsValue(OWNER_LSTICK)) {
            leftStick[0] = leftHome[0];
            leftStick[1] = leftHome[1];
        }
        if (!owners.containsValue(OWNER_RSTICK)) {
            rightStick[0] = rightHome[0];
            rightStick[1] = rightHome[1];
        }
        publish();
        invalidate();
        return true;
    }

    private boolean onButton(float x, float y) {
        float slack = unit * 0.15f;
        for (Button b : buttons) {
            if (x >= b.box.left - slack && x <= b.box.right + slack
                    && y >= b.box.top - slack && y <= b.box.bottom + slack) return true;
        }
        return false;
    }

    /** Combo "uno tras otro": cada botón se aprieta 70 ms y se suelta 50 ms. */
    private final Runnable playStep = new Runnable() {
        @Override
        public void run() {
            if (playing == null) return;
            if (step >= playing.size() * 2) {
                playing = null;
                sequence = 0;
            } else {
                sequence = step % 2 == 0 ? 1 << playing.get(step / 2) : 0;
                postDelayed(this, step % 2 == 0 ? 70 : 50);
                step++;
            }
            publish();
            invalidate();
        }
    };

    void release() {
        removeCallbacks(playStep);
        playing = null;
        sequence = 0;
        owners.clear();
        pressed = 0;
        leftX = leftY = rightX = rightY = 0;
        leftStick[0] = leftHome[0];
        leftStick[1] = leftHome[1];
        rightStick[0] = rightHome[0];
        rightStick[1] = rightHome[1];
        publish();
        invalidate();
    }

    private void publish() {
        int all = pressed | sequence;
        // Los combos "a la vez" aprietan sus botones mientras se mantienen tocados.
        for (int i = 0; i < Options.COMBOS; i++) {
            if ((pressed & (1 << (COMBO + i))) != 0 && !Options.inOrder(prefs, i)) {
                for (int id : combos.get(i)) all |= 1 << id;
            }
        }
        link.buttons = all & 0x7fff;
        link.lt = (all & (1 << LT)) != 0 ? 255 : 0;
        link.rt = (all & (1 << RT)) != 0 ? 255 : 0;
        link.lx = Math.round(leftX * 32767);
        link.ly = Math.round(leftY * 32767);
        link.rx = Math.round(rightX * 32767);
        link.ry = Math.round(rightY * 32767);
    }
}
