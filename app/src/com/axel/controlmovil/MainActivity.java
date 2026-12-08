package com.axel.controlmovil;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import java.security.SecureRandom;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private Link link;
    private PadView pad;
    private DeskLink deskLink;
    private DeskScreen desk;
    private Haptics haptics;
    private boolean resume, searching, inSettings, inGameSettings, playingPs, playingArcade;
    private long lastSearch;
    private String pcName = "", pcIp = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("control", MODE_PRIVATE);
        // Identifica a este celular ante la PC: con esto lo recuerda como permitido.
        if (!prefs.contains("id")) prefs.edit().putInt("id", new SecureRandom().nextInt()).apply();
        haptics = new Haptics(this);
        haptics.level = Options.vibration(prefs);
        showHome();
    }

    private void showHome() {
        disconnect();
        inSettings = false;
        setContentView(new HomeScreen(this, prefs, this::connect, this::showHome, this::showSettings));
        immersive();
    }

    private void showSettings() {
        inSettings = true;
        setContentView(new SettingsScreen(this, prefs, haptics, this::showHome));
        immersive();
    }

    private void connect(String name, String ip) {
        disconnect();
        inGameSettings = false;
        pcName = name;
        pcIp = ip;
        prefs.edit().putString("ip", ip).apply();
        int mode = prefs.getInt("mode", HomeScreen.XBOX);
        if (mode == HomeScreen.MOUSE) showDesk();
        else {
            // La maquinita se presenta en la PC como un control de Xbox.
            playingArcade = mode == HomeScreen.ARCADE;
            showPad(mode == HomeScreen.PLAYSTATION);
        }
    }

    private final Link.Listener listener = new Link.Listener() {
        @Override
        public void onStatus(String text) {
            runOnUiThread(() -> {
                if (pad != null) pad.setStatus(text);
                if (desk != null) desk.setStatus(text);
            });
        }

        @Override
        public void onRumble(int strength) {
            runOnUiThread(() -> haptics.rumble(strength > 0 && link != null));
        }

        @Override
        public void onLost() {
            runOnUiThread(() -> findAgain());
        }
    };

    private void showPad(boolean ps) {
        playingPs = ps;
        link = new Link(pcIp, prefs.getInt("id", 0), Options.playerName(prefs), ps, Options.autoPause(prefs), listener);
        attachPad();
    }

    /** Crea la pantalla del control sobre la conexión actual. */
    private void attachPad() {
        inGameSettings = false;
        pad = new PadView(this, link, playingPs, playingArcade, Theme.ALL[prefs.getInt("theme", 0)], prefs, haptics, this::gameMenu);
        setContentView(pad);
        immersive();
    }

    private void showDesk() {
        deskLink = new DeskLink(pcIp, prefs.getInt("id", 0), Options.playerName(prefs), listener);
        attachDesk();
    }

    private void attachDesk() {
        inGameSettings = false;
        desk = new DeskScreen(this, deskLink, Theme.ALL[prefs.getInt("theme", 0)], haptics, this::gameMenu);
        setContentView(desk);
        immersive();
    }

    /** MENÚ no desconecta: un toque sin querer ya no te saca del juego. */
    private void gameMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Menú")
                .setItems(new String[]{"Continuar", "Ajustes (sin desconectar)", "Salir"}, (dialog, which) -> {
                    if (which == 1) gameSettings();
                    else if (which == 2) showHome();
                    else immersive();
                })
                .show();
    }

    private void gameSettings() {
        inGameSettings = true;
        haptics.rumble(false);
        setContentView(new SettingsScreen(this, prefs, haptics, this::backToGame));
        immersive();
    }

    private void backToGame() {
        if (link != null) {
            link.autoPause = Options.autoPause(prefs);
            attachPad();
        } else if (deskLink != null) {
            attachDesk();
        } else {
            showHome();
        }
    }
    /** Si la PC dejó de responder, quizá cambió de IP: se busca por su nombre y se reconecta. */
    private void findAgain() {
        long now = System.currentTimeMillis();
        if (pcName.isEmpty() || searching || now - lastSearch < 5000 || (pad == null && desk == null)) return;
        searching = true;
        lastSearch = now;
        new Thread(() -> {
            String found = null;
            for (String[] pc : Link.discover()) {
                if (pc[0].equals(pcName)) found = pc[1];
            }
            String ip = found;
            runOnUiThread(() -> {
                searching = false;
                if (ip != null && !ip.equals(pcIp) && (pad != null || desk != null)) connect(pcName, ip);
            });
        }).start();
    }

    private void disconnect() {
        disconnect(false);
    }

    private void disconnect(boolean interrupted) {
        if (pad != null) pad.release();
        if (link != null) link.stop(interrupted);
        link = null;
        pad = null;
        if (haptics != null) haptics.rumble(false);
        if (deskLink != null) deskLink.stop();
        deskLink = null;
        desk = null;
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) immersive();
        else if (pad != null) pad.release();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Al salir se libera el control en la PC; al volver se reconecta solo.
        if (link != null || deskLink != null) {
            disconnect(true);
            resume = true;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (resume) {
            resume = false;
            connect(pcName, pcIp);
        }
    }

    @Override
    public void onBackPressed() {
        if (inGameSettings) backToGame();
        else if (pad != null || desk != null) gameMenu();
        else if (inSettings) showHome();
        else super.onBackPressed();
    }
}
