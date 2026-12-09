package com.axel.controlmovil;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Pantalla de inicio: busca la PC y se conecta con un toque. */
final class HomeScreen extends LinearLayout {
    static final int XBOX = 0, PLAYSTATION = 1, MOUSE = 2, ARCADE = 3, FIFA = 4, EFOOTBALL = 5;
    // Controles de la lista: para uno nuevo se agrega aqui su numero, nombre e icono.
    static final int[] PADS = {XBOX, PLAYSTATION, ARCADE, FIFA, EFOOTBALL};
    static final String[] PAD_NAMES = {"Xbox", "PlayStation", "Arcade (maquinita)",
            "Fútbol: FIFA / EA FC", "Fútbol: eFootball"};
    private static final String[] PAD_ICONS = {"modo_a", "modo_b", "stick", "jugadores", "jugadores"};

    interface Connector {
        void connect(String name, String ip);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SharedPreferences prefs;
    private final Theme theme;
    private final Connector connector;
    private final float density;
    private final LinearLayout found;
    private final TextView status;
    private boolean attached;
    private int emptyRounds; // busquedas seguidas sin encontrar la PC
    private final String connectedTo;
    private final Runnable disconnect, back;

    HomeScreen(Context context, SharedPreferences prefs, Connector connector, Runnable restyle,
            Runnable settings, String connectedTo, Runnable disconnect, Runnable back) {
        super(context);
        this.connectedTo = connectedTo;
        this.disconnect = disconnect;
        this.back = back;
        this.prefs = prefs;
        this.connector = connector;
        this.theme = Theme.ALL[prefs.getInt("theme", 0)];
        this.density = getResources().getDisplayMetrics().density;
        setWillNotDraw(false);
        setOrientation(HORIZONTAL);
        setPadding(dp(28), dp(16), dp(28), dp(16));

        LinearLayout left = column();
        TextView title = label("G-AME", 32, theme.text, true);
        Icons.put(title, "app", 52);
        left.addView(title);
        status = label("Buscando tu PC…", 14, theme.soft, false);
        left.addView(status);
        found = column();
        ScrollView scroll = new ScrollView(context);
        scroll.addView(found);
        left.addView(scroll, new LayoutParams(-1, 0, 1));
        Button manual = pill("Escribir la IP a mano", false);
        manual.setOnClickListener(v -> askIp());
        if (connectedTo == null) left.addView(manual, spaced(40));
        addView(left, new LayoutParams(0, -1, 1.2f));

        LinearLayout right = column();
        right.setPadding(dp(28), 0, 0, 0);
        right.addView(label("USAR COMO", 12, theme.soft, true));
        int current = prefs.getInt("mode", XBOX);
        int chosen = -1;
        for (int i = 0; i < PADS.length; i++) {
            if (PADS[i] == current) chosen = i;
        }
        Button control = pill(chosen < 0 ? "Elegir control  ▾" : PAD_NAMES[chosen] + "  ▾", chosen >= 0);
        Icons.put(control, PAD_ICONS[Math.max(chosen, 0)], 34);
        control.setPadding(dp(12), 0, dp(12), 0);
        control.setOnClickListener(v -> new AlertDialog.Builder(context)
                .setTitle("Elige tu control")
                .setItems(PAD_NAMES, (dialog, which) -> {
                    prefs.edit().putInt("mode", PADS[which]).apply();
                    restyle.run();
                })
                .show());
        right.addView(control, spaced(48));
        Button mouse = pill("Mouse y teclado", current == MOUSE);
        Icons.put(mouse, "mouse", 34);
        mouse.setPadding(dp(12), 0, dp(12), 0);
        mouse.setOnClickListener(v -> {
            prefs.edit().putInt("mode", MOUSE).apply();
            restyle.run();
        });
        right.addView(mouse, spaced(40));
        right.addView(label("TEMA", 12, theme.soft, true), spaced(-2));
        LinearLayout themes = new LinearLayout(context);
        for (int i = 0; i < Theme.ALL.length; i++) {
            int index = i;
            Button b = pill(Theme.ALL[i].name, prefs.getInt("theme", 0) == i);
            b.setOnClickListener(v -> {
                prefs.edit().putInt("theme", index).apply();
                restyle.run();
            });
            LayoutParams p = new LayoutParams(0, dp(40), 1);
            p.rightMargin = dp(6);
            themes.addView(b, p);
        }
        right.addView(themes);
        Button gear = pill("Ajustes", false);
        gear.setOnClickListener(v -> settings.run());
        Icons.put(gear, "ajustes", 30);
        gear.setPadding(dp(12), 0, dp(12), 0);
        right.addView(gear, spaced(40));
        ScrollView options = new ScrollView(context);
        options.addView(right);
        addView(options, new LayoutParams(0, -1, 1));
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(getContext());
        c.setOrientation(VERTICAL);
        return c;
    }

    private LayoutParams spaced(int height) {
        LayoutParams p = new LayoutParams(-1, height > 0 ? dp(height) : -2);
        p.topMargin = dp(8);
        return p;
    }

    private TextView label(String text, int size, int color, boolean bold) {
        TextView t = new TextView(getContext());
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button pill(String text, boolean strong) {
        Button b = new Button(getContext());
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(strong ? theme.onAccent() : theme.text);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(theme.pill(strong, density));
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(8), 0, dp(8), 0);
        b.setGravity(Gravity.CENTER);
        return b;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        theme.backdrop(canvas, paint, getWidth(), getHeight(), (SystemClock.uptimeMillis() % 600000) / 1000f);
        if (attached) postInvalidateDelayed(40);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        if (connectedTo == null) search();
        else showSession();
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        super.onDetachedFromWindow();
    }

    /** Repite la búsqueda mientras esta pantalla esté abierta. */
    private void search() {
        new Thread(() -> {
            List<String[]> pcs = Link.discover();
            String via = Link.via();
            post(() -> {
                if (!attached) return;
                show(pcs, via);
                postDelayed(this::search, pcs.isEmpty() ? 800 : 4000);
            });
        }).start();
    }

    /** Ya hay conexión: volver al juego o desconectar. */
    private void showSession() {
        found.removeAllViews();
        status.setText("Conectado a " + connectedTo);
        Button play = pill("Volver al juego", true);
        play.setTextSize(18);
        Icons.put(play, "jugadores", 48);
        play.setPadding(dp(16), 0, dp(16), 0);
        play.setOnClickListener(v -> back.run());
        found.addView(play, spaced(64));
        Button leave = pill("Desconectar", false);
        leave.setOnClickListener(v -> disconnect.run());
        found.addView(leave, spaced(44));
    }

    /** Pista cuando la búsqueda no encuentra nada, según cómo esté conectado el celular. */
    private static String tip(String via) {
        switch (via) {
            case "cable":
                return "Cable detectado. Abre el receptor en la PC y espera unos segundos.\n"
                        + "Si no aparece, escribe la IP que muestra el receptor "
                        + "o prueba el punto de acceso del celular.";
            case "punto":
                return "Punto de acceso activo. Conecta la PC al Wi-Fi de este celular y abre el receptor.";
            case "wifi":
                return "No la encuentro en este Wi-Fi (algunas redes no dejan ver otros equipos).\n"
                        + "Prueba sin Wi-Fi: cable USB con «Compartir internet por USB», "
                        + "o el punto de acceso del celular.";
            default:
                return "Sin red. Activa el Wi-Fi, o conecta el cable USB y activa «Compartir internet por USB».";
        }
    }

    private void show(List<String[]> pcs, String via) {
        found.removeAllViews();
        emptyRounds = pcs.isEmpty() ? emptyRounds + 1 : 0;
        boolean lost = emptyRounds >= 3;
        status.setTextSize(lost ? 12 : 14);
        status.setText(pcs.isEmpty()
                ? (lost ? tip(via) : "Buscando tu PC… Abre el receptor en la PC.")
                : "Toca para jugar");
        for (String[] pc : pcs) {
            Button b = pill("Conectar a " + pc[0], true);
            b.setTextSize(18);
            Icons.put(b, "jugadores", 48);
            b.setPadding(dp(16), 0, dp(16), 0);
            b.setOnClickListener(v -> connector.connect(pc[0], pc[1]));
            found.addView(b, spaced(64));
        }
    }

    private void askIp() {
        EditText ip = new EditText(getContext());
        ip.setInputType(InputType.TYPE_CLASS_PHONE);
        ip.setHint("192.168.42.50");
        ip.setText(prefs.getString("ip", ""));
        new AlertDialog.Builder(getContext())
                .setTitle("IP que muestra el receptor")
                .setMessage("Aparece arriba en la ventana del receptor, junto al nombre de la PC.")
                .setView(ip)
                .setPositiveButton("Conectar", (d, w) -> {
                    String address = ip.getText().toString().trim();
                    if (address.matches("\\d{1,3}(\\.\\d{1,3}){3}")) connector.connect("", address);
                    else android.widget.Toast.makeText(getContext(),
                            "Escribe 4 números separados por puntos", android.widget.Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }
}
