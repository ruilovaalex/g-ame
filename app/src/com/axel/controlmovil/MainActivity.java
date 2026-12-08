package com.axel.controlmovil;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private Haptics haptics;
    // El control virtual (link) sigue vivo al cambiar de control, ir al inicio o usar el mouse.
    private Link link;
    private DeskLink deskLink;
    private PadView pad;
    private DeskScreen desk;
    private boolean connected, searching, inSettings, inGameSettings;
    // Para volver igual que estaba después de salir de la app.
    private boolean resume, resumeAtHome, resumeWithPad;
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

    /** El inicio no desconecta: desde aquí se vuelve al juego o se desconecta. */
    private void showHome() {
        leaveGame();
        inSettings = false;
        String connectedTo = !connected ? null : pcName.isEmpty() ? pcIp : pcName;
        setContentView(new HomeScreen(this, prefs, this::connect, this::showHome, this::showSettings,
                connectedTo, this::hangUp, this::openMode));
        immersive();
    }

    private void hangUp() {
        disconnect();
        showHome();
    }

    private void showSettings() {
        inSettings = true;
        setContentView(new SettingsScreen(this, prefs, haptics, () -> {
            if (link != null) link.autoPause = Options.autoPause(prefs);
            showHome();
        }));
        immersive();
    }

    private void connect(String name, String ip) {
        disconnect();
        connected = true;
        pcName = name;
        pcIp = ip;
        prefs.edit().putString("ip", ip).apply();
        openMode();
    }

    /** Muestra el control elegido sobre la conexión que ya existe. */
    private void openMode() {
        leaveGame();
        inSettings = false;
        int mode = prefs.getInt("mode", HomeScreen.XBOX);
        if (mode == HomeScreen.MOUSE) {
            openDesk();
            return;
        }
        // La maquinita y el futbol se presentan en la PC como un control de Xbox.
        boolean ps = mode == HomeScreen.PLAYSTATION;
        if (link == null) link = newLink(ps);
        else link.ps = ps; // la PC cambia el control virtual sin quitarte tu número de jugador
        link.autoPause = Options.autoPause(prefs);
        pad = new PadView(this, link, mode, Theme.ALL[prefs.getInt("theme", 0)], prefs, haptics, this::gameMenu);
        setContentView(pad);
        immersive();
    }

    private Link newLink(boolean ps) {
        return new Link(pcIp, prefs.getInt("id", 0), Options.playerName(prefs), ps,
                Options.autoPause(prefs), padListener);
    }

    private void openDesk() {
        deskLink = new DeskLink(pcIp, prefs.getInt("id", 0), Options.playerName(prefs), deskListener);
        desk = new DeskScreen(this, deskLink, Theme.ALL[prefs.getInt("theme", 0)], haptics, this::gameMenu);
        setContentView(desk);
        immersive();
    }

    /** Suelta los botones y cierra la pantalla de juego, sin cortar el control virtual. */
    private void leaveGame() {
        inGameSettings = false;
        if (pad != null) pad.release();
        pad = null;
        desk = null;
        if (deskLink != null) deskLink.stop();
        deskLink = null;
        if (haptics != null) haptics.rumble(false);
    }

    private final Link.Listener padListener = new Link.Listener() {
        @Override
        public void onStatus(String text) {
            runOnUiThread(() -> {
                if (pad != null) pad.setStatus(text);
            });
        }

        @Override
        public void onRumble(int strength) {
            runOnUiThread(() -> haptics.rumble(strength > 0 && pad != null));
        }

        @Override
        public void onLost() {
            runOnUiThread(() -> findAgain());
        }
    };

    private final Link.Listener deskListener = new Link.Listener() {
        @Override
        public void onStatus(String text) {
            runOnUiThread(() -> {
                if (desk != null) desk.setStatus(text);
            });
        }

        @Override
        public void onRumble(int strength) {
        }

        @Override
        public void onLost() {
            runOnUiThread(() -> findAgain());
        }
    };

    /** MENÚ no desconecta; solo la opción "Desconectar" corta la conexión. */
    private void gameMenu() {
        List<String> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        items.add("Continuar");
        actions.add(this::immersive);
        items.add("Cambiar de control");
        actions.add(this::chooseControl);
        PadView current = pad;
        if (current != null && Options.combosOn(prefs)) {
            items.add("Grabar un combo");
            actions.add(() -> {
                immersive();
                current.startRecording();
            });
        }
        items.add("Ajustes");
        actions.add(this::gameSettings);
        items.add("Ir al inicio (sigues conectado)");
        actions.add(this::showHome);
        items.add("Desconectar");
        actions.add(this::hangUp);
        new AlertDialog.Builder(this)
                .setTitle("Menú")
                .setItems(items.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .show();
    }

    private void chooseControl() {
        int count = HomeScreen.PADS.length;
        String[] names = new String[count + 1];
        System.arraycopy(HomeScreen.PAD_NAMES, 0, names, 0, count);
        names[count] = "Mouse y teclado";
        new AlertDialog.Builder(this)
                .setTitle("Cambiar de control")
                .setItems(names, (dialog, which) -> {
                    int mode = which < count ? HomeScreen.PADS[which] : HomeScreen.MOUSE;
                    prefs.edit().putInt("mode", mode).apply();
                    openMode();
                })
                .show();
    }

    private void gameSettings() {
        inGameSettings = true;
        if (pad != null) pad.release();
        haptics.rumble(false);
        setContentView(new SettingsScreen(this, prefs, haptics, this::openMode));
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

    private void disconnect() {
        disconnect(false);
    }

    private void disconnect(boolean interrupted) {
        leaveGame();
        if (link != null) link.stop(interrupted);
        link = null;
        connected = false;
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
        // Al salir de la app se libera el control en la PC; al volver se reconecta solo.
        if (!connected) return;
        resume = true;
        resumeAtHome = pad == null && desk == null;
        resumeWithPad = link != null;
        disconnect(true);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!resume) return;
        resume = false;
        connected = true;
        if (resumeWithPad) link = newLink(prefs.getInt("mode", HomeScreen.XBOX) == HomeScreen.PLAYSTATION);
        if (resumeAtHome) showHome();
        else openMode();
    }

    @Override
    public void onBackPressed() {
        if (inGameSettings) openMode();
        else if (pad != null || desk != null) gameMenu();
        else if (inSettings) showHome();
        else {
            // Cerrar la app desde el inicio es a propósito: no se pausa el juego.
            disconnect();
            super.onBackPressed();
        }
    }
}
