package com.axel.controlmovil;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;

import java.security.SecureRandom;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private Link link;
    private PadView pad;
    private DeskLink deskLink;
    private DeskScreen desk;
    private Vibrator vibrator;
    private boolean rumbling, resume, searching;
    private long rumbleStart, lastSearch;
    private String pcName = "", pcIp = "";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("control", MODE_PRIVATE);
        // Identifica a este celular ante la PC: con esto lo recuerda como permitido.
        if (!prefs.contains("id")) prefs.edit().putInt("id", new SecureRandom().nextInt()).apply();
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        showHome();
    }

    private void showHome() {
        disconnect();
        setContentView(new HomeScreen(this, prefs, this::connect, this::showHome));
        immersive();
    }

    private void connect(String name, String ip) {
        disconnect();
        pcName = name;
        pcIp = ip;
        prefs.edit().putString("ip", ip).apply();
        int mode = prefs.getInt("mode", HomeScreen.XBOX);
        if (mode == HomeScreen.MOUSE) showDesk();
        else showPad(mode == HomeScreen.PLAYSTATION);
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
            runOnUiThread(() -> rumble(strength));
        }

        @Override
        public void onLost() {
            runOnUiThread(() -> findAgain());
        }
    };

    private void showPad(boolean ps) {
        link = new Link(pcIp, prefs.getInt("id", 0), ps, listener);
        pad = new PadView(this, link, ps, Theme.ALL[prefs.getInt("theme", 0)], this::showHome);
        setContentView(pad);
        immersive();
    }

    private void showDesk() {
        deskLink = new DeskLink(pcIp, prefs.getInt("id", 0), listener);
        desk = new DeskScreen(this, deskLink, Theme.ALL[prefs.getInt("theme", 0)], this::showHome);
        setContentView(desk);
        immersive();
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

    /** Vibración que pide el juego. */
    private void rumble(int strength) {
        if (strength > 0 && link != null) {
            long now = System.currentTimeMillis();
            if (!rumbling || now - rumbleStart > 800) {
                if (Build.VERSION.SDK_INT >= 26) vibrator.vibrate(VibrationEffect.createOneShot(1000, VibrationEffect.DEFAULT_AMPLITUDE));
                else vibrator.vibrate(1000);
                rumbling = true;
                rumbleStart = now;
            }
        } else if (rumbling) {
            vibrator.cancel();
            rumbling = false;
        }
    }

    private void disconnect() {
        if (pad != null) pad.release();
        if (link != null) link.stop();
        link = null;
        pad = null;
        rumble(0);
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
        if (pad != null || desk != null) {
            disconnect();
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
        if (pad != null || desk != null) showHome();
        else super.onBackPressed();
    }
}
