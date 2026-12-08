package com.axel.controlmovil;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dibuja el control y traduce toques, gestos y sacudidas a botones y sticks. */
final class PadView extends View implements SensorEventListener {
    // Bits de botones: el mismo orden que usa el receptor.
    private static final int A = 0, B = 1, X = 2, Y = 3, LB = 4, RB = 5, BACK = 6, START = 7,
            L3 = 8, R3 = 9, UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, GUIDE = 14;
    private static final int LT = 20, RT = 21, MENU = 22, REC = 23, COMBO = 24;
    private static final int OWNER_BUTTONS = 0, OWNER_LSTICK = 1, OWNER_RSTICK = 2, OWNER_DPAD = 3,
            OWNER_GESTURE = 4;

    private static final class Button {
        final int id;
        final RectF box;
        final boolean round;
        final String label;
        final int color;
        String sub; // lo que hace al defender
        int buzz = Haptics.SOFT;

        Button(int id, RectF box, boolean round, String label, int color) {
            this.id = id;
            this.box = box;
            this.round = round;
            this.label = label;
            this.color = color;
        }
    }

    private final Link link;
    private final boolean ps, arcade, leverAsStick, buzzPerButton, autoSprint;
    private final int football; // 0 no, 1 FIFA / EA FC, 2 eFootball
    private final String name;
    private long welcomeUntil;
    private final Theme theme;
    // Palanca arcade: donde esta la bola (-1 a 1) y su sitio de reposo.
    private final float[] leverHome = new float[2];
    private float leverX, leverY;
    private final SharedPreferences prefs;
    private final Haptics haptics;
    private final Runnable onMenu;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Button> buttons = new ArrayList<>();
    private final Map<Integer, Integer> owners = new HashMap<>();
    private final float[] leftStick = new float[3], rightStick = new float[3], dpad = new float[3];
    private final float[] leftHome = new float[2], rightHome = new float[2];
    private final boolean floating;
    private float leftX, leftY, rightX, rightY, unit;
    private int pressed;
    private String status = "Conectando…";
    private int player;

    // Combos que se reproducen solos, y grabación.
    private List<int[]> playing;
    private int step, sequence;
    private List<int[]> recorded;
    private int recordMask;
    private long recordAt, recordStart;

    // Gestos.
    private final RectF gestureBox = new RectF();
    private final Path trail = new Path();
    private float gestureX, gestureY, gesturePrevX, gesturePrevY, gestureLength;

    // Agitar.
    private SensorManager sensors;
    private int shakeMask;

    PadView(Context context, Link link, int mode, Theme theme, SharedPreferences prefs, Haptics haptics,
            Runnable onMenu) {
        super(context);
        this.link = link;
        this.ps = mode == HomeScreen.PLAYSTATION;
        this.arcade = mode == HomeScreen.ARCADE;
        this.football = mode == HomeScreen.FIFA ? 1 : mode == HomeScreen.EFOOTBALL ? 2 : 0;
        this.buzzPerButton = Options.buzzPerButton(prefs);
        this.autoSprint = Options.autoSprint(prefs);
        this.name = Options.playerName(prefs);
        this.leverAsStick = Options.leverAsStick(prefs);
        this.theme = theme;
        this.onMenu = onMenu;
        this.prefs = prefs;
        this.haptics = haptics;
        this.floating = Options.floating(prefs);
    }

    void setStatus(String text) {
        if (text.equals(status)) return;
        status = text;
        if (text.startsWith("Jugador ")) {
            player = text.charAt(text.length() - 1) - '0';
            if (!link.welcomed) {
                link.welcomed = true;
                welcomeUntil = SystemClock.uptimeMillis() + 2200;
                postDelayed(this::invalidate, 2250);
            }
        }
        invalidate();
    }

    /** Color del jugador: 1 azul, 2 rojo. */
    private int playerColor() {
        return player == 1 ? 0xff3d8bff : player == 2 ? 0xffff4d5e : theme.accent;
    }

    private void circle(float[] c, float x, float y, float r) {
        c[0] = x;
        c[1] = y;
        c[2] = r;
    }

    private void add(int id, float x, float y, float halfW, float halfH, boolean round, String label, int color) {
        Button b = new Button(id, new RectF(x - halfW, y - halfH, x + halfW, y + halfH), round, label, color);
        b.buzz = id == A ? Haptics.SHORT : id == B ? Haptics.LONG : id == X ? Haptics.DOUBLE
                : id == Y ? Haptics.TRIPLE : Haptics.SOFT;
        buttons.add(b);
    }

    /** Botón de fútbol: nombre de la jugada, su firma de vibración y lo que hace al defender. */
    private void action(int id, float x, float y, float r, String label, String sub, int buzz, int color) {
        add(id, x, y, r, r, true, label, color);
        Button b = buttons.get(buttons.size() - 1);
        b.sub = sub;
        b.buzz = buzz;
    }

    /** Xbox y PlayStation. */
    private void layoutClassic(int w, float top, float u) {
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
    }

    /** Fútbol como en el celular: stick a la izquierda y jugadas grandes bajo el pulgar derecho. */
    private void layoutFootball(int w, float top, float u) {
        circle(leftStick, 3.5f * u, top + 6.6f * u, 2.1f * u);
        circle(rightStick, w - 9.9f * u, top + 6f * u, 1.3f * u); // regates
        circle(dpad, 7.6f * u, top + 8.6f * u, 1.2f * u); // tácticas

        // FIFA tira con B y centra con X; eFootball al revés.
        int shoot = football == 1 ? B : X, cross = football == 1 ? X : B;
        int green = 0xff5ec46a, red = 0xffe4575f, blue = 0xff5a8dee, yellow = 0xfff2c84b;
        action(shoot, w - 4.3f * u, top + 7.9f * u, 1.5f * u, "TIRO",
                football == 1 ? "entrada" : null, Haptics.LONG, red);
        action(A, w - 7.3f * u, top + 8.1f * u, 1.25f * u, "PASE",
                football == 1 ? "contener" : "presionar", Haptics.SHORT, green);
        action(Y, w - 4.6f * u, top + 4.9f * u, 1.2f * u, "HUECO", "portero", Haptics.DOUBLE, yellow);
        action(cross, w - 1.7f * u, top + 6.1f * u, 1.2f * u, "CENTRO", "barrida", Haptics.TRIPLE, blue);
        action(RT, w - 1.4f * u, top + 8.6f * u, 1.25f * u, "CORRER", null, Haptics.SOFT, theme.text);

        int white = theme.text;
        add(LT, 1.9f * u, top + u, 1.6f * u, 0.7f * u, false, football == 1 ? "CUBRIR" : "MARCAR", white);
        add(LB, 1.9f * u, top + 2.6f * u, 1.6f * u, 0.65f * u, false, "CAMBIAR", white);
        add(RB, w - 1.9f * u, top + 2.6f * u, 1.6f * u, 0.65f * u, false, football == 1 ? "EFECTO" : "APOYO", white);
        add(START, w - 1.7f * u, top + u, 1.3f * u, 0.6f * u, false, "START", white);
        add(BACK, w - 4.8f * u, top + u, 1f * u, 0.55f * u, false, "BACK", white);
    }

    /** Maquinita: palanca a la izquierda y 8 botones grandes en dos filas. */
    private void layoutArcade(int w, float top, float u) {
        // Sin sticks: quedan fuera de la pantalla.
        circle(leftStick, -100 * u, -100 * u, 0);
        circle(rightStick, -100 * u, -100 * u, 0);
        circle(dpad, 3.9f * u, top + 6.6f * u, 2.3f * u);

        int green = 0xff5ec46a, red = 0xffe4575f, blue = 0xff5a8dee, yellow = 0xfff2c84b;
        int white = theme.text;
        // Orden habitual de los mandos de pelea: arriba X Y RB LB, abajo A B RT LT.
        int[] upper = {X, Y, RB, LB}, lower = {A, B, RT, LT};
        String[] upperText = {"X", "Y", "RB", "LB"}, lowerText = {"A", "B", "RT", "LT"};
        int[] upperColor = {blue, yellow, white, white}, lowerColor = {green, red, white, white};
        float[] drop = {0.5f, 0, 0, 0.35f};
        for (int i = 0; i < 4; i++) {
            float x = w - 1.6f * u - (3 - i) * 2.55f * u;
            float r = 1.15f * u;
            add(upper[i], x, top + (5f + drop[i]) * u, r, r, true, upperText[i], upperColor[i]);
            add(lower[i], x, top + (7.65f + drop[i]) * u, r, r, true, lowerText[i], lowerColor[i]);
        }
        add(BACK, 1.9f * u, top + u, 1.4f * u, 0.65f * u, false, "BACK", white);
        add(GUIDE, 1.9f * u, top + 2.6f * u, 0.65f * u, 0.65f * u, true, "◎", white);
        add(START, w - 1.9f * u, top + u, 1.4f * u, 0.65f * u, false, "START", white);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        float u = unit = Math.min(h / 10f, w / 19f);
        float top = (h - 10 * u) / 2;
        buttons.clear();

        float cx = w / 2f;
        if (arcade) layoutArcade(w, top, u);
        else if (football > 0) layoutFootball(w, top, u);
        else layoutClassic(w, top, u);

        // Botones combo arriba; solo los que tienen algo guardado.
        if (Options.combosOn(prefs)) {
            float[] at = {-4.2f, -2.5f, 2.5f, 4.2f};
            for (int i = 0; i < Options.COMBOS; i++) {
                if (Options.empty(prefs, i)) continue;
                add(COMBO + i, cx + at[i] * u, top + 2.4f * u, 0.65f * u, 0.65f * u, true,
                        "C" + (i + 1), theme.accent);
            }
            add(REC, cx + 2.5f * u, top + 0.8f * u, 0.9f * u, 0.5f * u, false, "REC", 0xffff4d5e);
        }
        float half = Math.max(1.2f * u, Math.min(2.6f * u, cx - 8.15f * u));
        if (!Options.gesturesOn(prefs) || football > 0) gestureBox.setEmpty();
        else if (arcade) gestureBox.set(6.5f * u, top + 4.4f * u, Math.max(7.9f * u, w - 10.7f * u), top + 9.6f * u);
        else gestureBox.set(cx - half, top + 5f * u, cx + half, top + 9.8f * u);

        leftHome[0] = leftStick[0];
        leftHome[1] = leftStick[1];
        rightHome[0] = rightStick[0];
        rightHome[1] = rightStick[1];
        leverHome[0] = dpad[0];
        leverHome[1] = dpad[1];
        add(MENU, cx, top + 0.8f * u, 1.1f * u, 0.5f * u, false, "MENÚ", theme.text);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        theme.backdrop(canvas, paint, getWidth(), getHeight(), 3);
        paint.setTextAlign(Paint.Align.CENTER);
        if (player > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor((playerColor() & 0xffffff) | 0x1c000000);
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(unit * 0.18f);
            paint.setColor(playerColor());
            canvas.drawRect(0, 0, getWidth(), getHeight(), paint);
        }

        if (!gestureBox.isEmpty()) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(unit * 0.06f);
            paint.setColor(theme.edge);
            paint.setPathEffect(new DashPathEffect(new float[]{unit * 0.3f, unit * 0.2f}, 0));
            canvas.drawRoundRect(gestureBox, unit * 0.4f, unit * 0.4f, paint);
            paint.setPathEffect(null);
            paint.setStrokeWidth(unit * 0.14f);
            paint.setColor(playerColor());
            canvas.drawPath(trail, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.soft);
            paint.setTextSize(unit * 0.4f);
            canvas.drawText("GESTOS", gestureBox.centerX(), gestureBox.bottom - unit * 0.3f, paint);
        }

        for (Button b : buttons) {
            boolean recording = b.id == REC && recorded != null;
            boolean on = recording || (pressed & (1 << b.id)) != 0;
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
            float middle = b.box.centerY() - (paint.ascent() + paint.descent()) / 2;
            if (b.sub != null) middle -= unit * 0.22f;
            canvas.drawText(recording ? "PARAR" : b.label, b.box.centerX(), middle, paint);
            if (b.sub != null) {
                paint.setColor(on ? theme.onAccent() : theme.soft);
                paint.setTextSize(unit * 0.34f);
                canvas.drawText(b.sub, b.box.centerX(), middle + unit * 0.5f, paint);
            }
        }

        if (arcade) {
            drawLever(canvas);
        } else {
            drawStick(canvas, leftStick, leftX, leftY);
            drawStick(canvas, rightStick, rightX, rightY);
            drawDpad(canvas);
        }
        if (football > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.soft);
            paint.setTextSize(unit * 0.36f);
            canvas.drawText("REGATE", rightStick[0], rightStick[1] - rightStick[2] - unit * 0.2f, paint);
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(player > 0 ? theme.text : theme.soft);
        paint.setTextSize(unit * 0.45f);
        canvas.drawText(recorded != null ? "Grabando…" : status, getWidth() / 2f,
                (getHeight() - 10 * unit) / 2 + 1.68f * unit, paint);
        if (SystemClock.uptimeMillis() < welcomeUntil) drawWelcome(canvas);
    }

    /** Saludo con tu nombre y tu color; no bloquea los toques. */
    private void drawWelcome(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        RectF card = new RectF(cx - 6 * unit, cy - 2.2f * unit, cx + 6 * unit, cy + 2.2f * unit);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((playerColor() & 0xffffff) | 0xee000000);
        canvas.drawRoundRect(card, unit * 0.6f, unit * 0.6f, paint);
        paint.setColor(0xffffffff);
        paint.setTextSize(unit * 0.6f);
        canvas.drawText("¡Hola!", cx, cy - 1.1f * unit, paint);
        paint.setTextSize(unit * 1.3f);
        paint.setFakeBoldText(true);
        canvas.drawText(name, cx, cy + 0.35f * unit, paint);
        paint.setFakeBoldText(false);
        paint.setTextSize(unit * 0.6f);
        canvas.drawText("Jugador " + player, cx, cy + 1.55f * unit, paint);
    }

    private void drawStick(Canvas canvas, float[] c, float x, float y) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.card);
        canvas.drawCircle(c[0], c[1], c[2], paint);
        paint.setColor(playerColor());
        canvas.drawCircle(c[0] + x * c[2] * 0.55f, c[1] - y * c[2] * 0.55f, c[2] * 0.48f, paint);
    }

    private void drawLever(Canvas canvas) {
        float x = dpad[0], y = dpad[1], r = dpad[2];
        float bx = x + leverX * r * 0.45f, by = y - leverY * r * 0.45f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.card);
        canvas.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(unit * 0.06f);
        paint.setColor(theme.edge);
        canvas.drawCircle(x, y, r, paint);
        paint.setStrokeWidth(unit * 0.5f);
        paint.setColor(theme.light() ? 0xff8793a8 : 0xff9aa6bd);
        canvas.drawLine(x, y, bx, by, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(playerColor());
        canvas.drawCircle(bx, by, r * 0.46f, paint);
        paint.setColor(0x66ffffff);
        canvas.drawCircle(bx - r * 0.14f, by - r * 0.16f, r * 0.13f, paint);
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
        paint.setColor(playerColor());
        int[] ids = {UP, DOWN, LEFT, RIGHT};
        float[][] at = {{0, -0.68f}, {0, 0.68f}, {-0.68f, 0}, {0.68f, 0}};
        for (int i = 0; i < 4; i++) {
            if ((pressed & (1 << ids[i])) != 0) canvas.drawCircle(x + at[i][0] * r, y + at[i][1] * r, t * 0.8f, paint);
        }
    }

    private static boolean near(float[] c, float x, float y) {
        return Math.hypot(x - c[0], y - c[1]) <= c[2] * 1.2f;
    }

    private boolean touches(Button b, float x, float y) {
        float slack = unit * 0.15f;
        return x >= b.box.left - slack && x <= b.box.right + slack
                && y >= b.box.top - slack && y <= b.box.bottom + slack;
    }

    private boolean onButton(float x, float y) {
        for (Button b : buttons) {
            if (touches(b, x, y)) return true;
        }
        return false;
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
                if (b.id == REC && b.box.contains(x, y)) {
                    toggleRecording();
                    return true;
                }
            }
            int owner = near(leftStick, x, y) ? OWNER_LSTICK
                    : near(rightStick, x, y) ? OWNER_RSTICK
                    : near(dpad, x, y) ? OWNER_DPAD : OWNER_BUTTONS;
            if (owner == OWNER_BUTTONS && gestureBox.contains(x, y) && !onButton(x, y)
                    && !owners.containsValue(OWNER_GESTURE)) {
                owner = OWNER_GESTURE;
                gestureX = gesturePrevX = x;
                gestureY = gesturePrevY = y;
                gestureLength = 0;
                removeCallbacks(clearTrail);
                trail.reset();
                trail.moveTo(x, y);
            } else if (arcade) {
                // La palanca flotante se centra donde cae el dedo, en el lado izquierdo.
                if (floating && !onButton(x, y) && x < 6.5f * unit && y > getHeight() * 0.34f
                        && !owners.containsValue(OWNER_DPAD)) {
                    owner = OWNER_DPAD;
                    dpad[0] = x;
                    dpad[1] = y;
                }
            } else if (floating && owner != OWNER_DPAD && !onButton(x, y) && y > getHeight() * 0.34f) {
                // El stick se centra donde cae el dedo, si ese lado no lo está usando otro.
                if (x < getWidth() * 0.4f && !owners.containsValue(OWNER_LSTICK)) {
                    owner = OWNER_LSTICK;
                    leftStick[0] = x;
                    leftStick[1] = y;
                } else if (football == 0 && x > getWidth() * 0.6f && !owners.containsValue(OWNER_RSTICK)) {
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
            Integer owner = owners.remove(lifted);
            if (owner != null && owner == OWNER_GESTURE) endGesture(e.getX(index), e.getY(index));
        }

        // Se recalcula todo el estado a partir de los dedos que siguen en pantalla.
        int now = 0;
        leftX = leftY = rightX = rightY = leverX = leverY = 0;
        for (int i = 0; i < e.getPointerCount(); i++) {
            Integer owner = owners.get(e.getPointerId(i));
            if (owner == null || e.getPointerId(i) == lifted) continue;
            float x = e.getX(i), y = e.getY(i);
            if (owner == OWNER_GESTURE) {
                gestureLength += (float) Math.hypot(x - gesturePrevX, y - gesturePrevY);
                gesturePrevX = x;
                gesturePrevY = y;
                trail.lineTo(x, y);
            } else if (owner == OWNER_LSTICK || owner == OWNER_RSTICK) {
                float[] c = owner == OWNER_LSTICK ? leftStick : rightStick;
                float dx = (x - c[0]) / c[2], dy = (c[1] - y) / c[2];
                float length = (float) Math.hypot(dx, dy);
                if (football > 0 && autoSprint && owner == OWNER_LSTICK && length > 1.35f) now |= 1 << RT;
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
                    // 8 direcciones: las diagonales activan dos.
                    boolean up = -dy > Math.abs(dx) * 0.41f, down = dy > Math.abs(dx) * 0.41f;
                    boolean left = -dx > Math.abs(dy) * 0.41f, right = dx > Math.abs(dy) * 0.41f;
                    leverX = right ? 1 : left ? -1 : 0;
                    leverY = up ? 1 : down ? -1 : 0;
                    if (arcade && leverAsStick) {
                        leftX = leverX;
                        leftY = leverY;
                    } else {
                        if (up) now |= 1 << UP;
                        if (down) now |= 1 << DOWN;
                        if (left) now |= 1 << LEFT;
                        if (right) now |= 1 << RIGHT;
                    }
                }
            } else {
                for (Button b : buttons) {
                    if (b.id != MENU && b.id != REC && touches(b, x, y)) now |= 1 << b.id;
                }
            }
        }

        int fresh = now & ~pressed;
        if (fresh != 0) buzz(fresh);
        pressed = now;
        for (int i = 0; i < Options.COMBOS; i++) {
            if ((fresh & (1 << (COMBO + i))) != 0 && !Options.held(prefs, i)) play(i);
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
        if (!owners.containsValue(OWNER_DPAD)) {
            dpad[0] = leverHome[0];
            dpad[1] = leverHome[1];
        }
        publish();
        invalidate();
        return true;
    }

    private void buzz(int fresh) {
        if (buzzPerButton) {
            for (Button b : buttons) {
                if ((fresh & (1 << b.id)) != 0) {
                    haptics.tap(b.buzz);
                    return;
                }
            }
        }
        haptics.tap();
    }

    // ---- Gestos ----

    private final Runnable clearTrail = () -> {
        trail.reset();
        invalidate();
    };

    private void endGesture(float x, float y) {
        float dx = x - gestureX, dy = y - gestureY;
        float straight = (float) Math.hypot(dx, dy);
        int gesture = -1;
        if (gestureLength > unit * 3 && straight < gestureLength * 0.3f) {
            gesture = 4; // círculo: mucho recorrido y termina donde empezó
        } else if (straight > unit * 0.9f) {
            if (Math.abs(dy) > Math.abs(dx)) gesture = dy < 0 ? 0 : 1;
            else gesture = dx < 0 ? 2 : 3;
        }
        postDelayed(clearTrail, 250);
        if (gesture < 0) return;
        int combo = Options.gesture(prefs, gesture);
        if (combo >= 0 && !Options.empty(prefs, combo)) {
            haptics.tap();
            play(combo);
        }
    }

    // ---- Reproducir y grabar combos ----

    private void play(int combo) {
        if (playing != null) return;
        playing = Options.steps(prefs, combo);
        step = 0;
        playStep.run();
    }

    private final Runnable playStep = new Runnable() {
        @Override
        public void run() {
            if (playing == null) return;
            if (step >= playing.size()) {
                playing = null;
                sequence = 0;
            } else {
                int[] s = playing.get(step++);
                sequence = s[0];
                postDelayed(this, s[1]);
            }
            publish();
            invalidate();
        }
    };

    private void toggleRecording() {
        haptics.tap();
        if (recorded == null) {
            recorded = new ArrayList<>();
            recordMask = 0;
            recordStart = recordAt = SystemClock.uptimeMillis();
            invalidate();
            return;
        }
        List<int[]> steps = recorded;
        if (recordMask != 0) steps.add(new int[]{recordMask, duration(SystemClock.uptimeMillis())});
        recorded = null;
        release();
        if (steps.isEmpty()) return;
        String[] slots = new String[Options.COMBOS];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = "Guardar en C" + (i + 1) + (Options.empty(prefs, i) ? "" : " (reemplaza)");
        }
        new AlertDialog.Builder(getContext())
                .setTitle("Combo grabado")
                .setItems(slots, (dialog, which) -> {
                    Options.saveRecording(prefs, which, steps);
                    onSizeChanged(getWidth(), getHeight(), getWidth(), getHeight());
                    invalidate();
                })
                .setNegativeButton("Descartar", null)
                .show();
    }

    private int duration(long now) {
        return (int) Math.max(16, Math.min(1500, now - recordAt));
    }

    private void record(int mask) {
        long now = SystemClock.uptimeMillis();
        if (mask == recordMask) return;
        // La espera antes del primer botón no se guarda. Máximo 10 segundos o 60 pasos.
        if (!(recorded.isEmpty() && recordMask == 0) && recorded.size() < 60 && now - recordStart < 10000) {
            recorded.add(new int[]{recordMask, duration(now)});
        }
        recordMask = mask;
        recordAt = now;
    }

    // ---- Agitar ----

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (Options.shake(prefs) < 0) return;
        sensors = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
        Sensor accelerometer = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer != null) sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (sensors != null) sensors.unregisterListener(this);
        release();
        super.onDetachedFromWindow();
    }

    private final Runnable stopShake = () -> {
        shakeMask = 0;
        publish();
    };

    @Override
    public void onSensorChanged(SensorEvent e) {
        double force = Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1]
                + e.values[2] * e.values[2]);
        if (Math.abs(force - SensorManager.GRAVITY_EARTH) < 9) return;
        shakeMask = 1 << Options.shake(prefs);
        publish();
        // Se mantiene apretado mientras sigas agitando.
        removeCallbacks(stopShake);
        postDelayed(stopShake, 350);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // ---- Estado hacia la PC ----

    void release() {
        removeCallbacks(playStep);
        removeCallbacks(stopShake);
        playing = null;
        sequence = 0;
        shakeMask = 0;
        owners.clear();
        pressed = 0;
        leftX = leftY = rightX = rightY = leverX = leverY = 0;
        dpad[0] = leverHome[0];
        dpad[1] = leverHome[1];
        leftStick[0] = leftHome[0];
        leftStick[1] = leftHome[1];
        rightStick[0] = rightHome[0];
        rightStick[1] = rightHome[1];
        publish();
        invalidate();
    }

    private void publish() {
        int all = pressed | sequence | shakeMask;
        // Los combos "a la vez" aprietan sus botones mientras se mantienen tocados.
        for (int i = 0; i < Options.COMBOS; i++) {
            if ((pressed & (1 << (COMBO + i))) != 0 && Options.held(prefs, i)) {
                for (int id : Options.combo(prefs, i)) all |= 1 << id;
            }
        }
        float lx = leftX, ly = leftY;
        if ((all & (1 << Options.STICK_UP)) != 0) ly = 1;
        if ((all & (1 << Options.STICK_DOWN)) != 0) ly = -1;
        if ((all & (1 << Options.STICK_LEFT)) != 0) lx = -1;
        if ((all & (1 << Options.STICK_RIGHT)) != 0) lx = 1;

        if (recorded != null) {
            int mask = all & (0x7fff | (1 << LT) | (1 << RT));
            if (ly > 0.5f) mask |= 1 << Options.STICK_UP;
            if (ly < -0.5f) mask |= 1 << Options.STICK_DOWN;
            if (lx < -0.5f) mask |= 1 << Options.STICK_LEFT;
            if (lx > 0.5f) mask |= 1 << Options.STICK_RIGHT;
            record(mask);
        }

        link.buttons = all & 0x7fff;
        link.lt = (all & (1 << LT)) != 0 ? 255 : 0;
        link.rt = (all & (1 << RT)) != 0 ? 255 : 0;
        link.lx = Math.round(lx * 32767);
        link.ly = Math.round(ly * 32767);
        link.rx = Math.round(rightX * 32767);
        link.ry = Math.round(rightY * 32767);
    }
}
