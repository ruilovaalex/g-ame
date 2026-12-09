package com.axel.controlmovil;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.InterfaceAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Envía el estado del control a la PC por UDP y recibe las respuestas. */
final class Link {
    static final int PORT = 28410;

    interface Listener {
        void onStatus(String text);
        void onRumble(int strength);
        void onLost();
    }

    // Estado actual, escrito por la pantalla y leído por el hilo de envío.
    volatile int buttons, lt, rt, lx, ly, rx, ry;
    volatile boolean autoPause;
    boolean welcomed; // la bienvenida sale una vez por conexion
    // Lo que cuenta la PC: programa en pantalla y si el juego respondio.
    volatile String app = "";
    volatile boolean answered;
    String announced = ""; // ultimo aviso mostrado
    private volatile boolean interrupted;
    private final String name;

    private final String host;
    private final int clientId;
    volatile boolean ps; // se puede cambiar en plena conexion
    private final Listener listener;
    private volatile boolean running = true;

    Link(String host, int clientId, String name, boolean ps, boolean autoPause, Listener listener) {
        this.name = name;
        this.autoPause = autoPause;
        this.host = host;
        this.clientId = clientId;
        this.ps = ps;
        this.listener = listener;
        new Thread(this::run).start();
    }

    /** interrupted: salida no deseada (llamada, cambio de app); la PC pausa el juego. */
    void stop(boolean interrupted) {
        this.interrupted = interrupted;
        running = false;
    }

    private byte[] packet(int type, int seq) {
        ByteBuffer b = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN);
        b.put((byte) 'C').put((byte) 'M').put((byte) 2).put((byte) type);
        b.putInt(clientId).putShort((short) 0).put((byte) (ps ? 1 : 0));
        b.put((byte) ((autoPause ? 1 : 0) | (type == 3 && interrupted ? 2 : 0)));
        b.putShort((short) buttons).put((byte) lt).put((byte) rt);
        b.putShort((short) lx).putShort((short) ly).putShort((short) rx).putShort((short) ry);
        b.putInt(seq);
        return b.array();
    }

    private void run() {
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress address = InetAddress.getByName(host);
            Thread reader = new Thread(() -> read(socket));
            reader.start();
            int seq = (int) (System.currentTimeMillis() & 0x3fffffff);
            byte[] last = null;
            long lastSent = 0, lastHello = 0;
            while (running) {
                byte[] data = packet(2, 0);
                long now = System.currentTimeMillis();
                if (now - lastHello >= 1000) {
                    lastHello = now;
                    hello(socket, address, clientId, name);
                }
                // Envía al instante si algo cambió; si no, cada 40 ms para seguir conectado.
                if (now - lastSent >= 40 || !java.util.Arrays.equals(data, last)) {
                    last = data.clone();
                    ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).putInt(24, ++seq);
                    try {
                        socket.send(new DatagramPacket(data, data.length, address, PORT));
                    } catch (IOException e) {
                        listener.onStatus("Sin red. Revisa el Wi-Fi.");
                    }
                    lastSent = now;
                }
                Thread.sleep(6);
            }
            byte[] bye = packet(3, ++seq);
            socket.send(new DatagramPacket(bye, bye.length, address, PORT));
        } catch (Exception e) {
            listener.onStatus("No se pudo conectar: revisa la IP");
        }
    }

    private void read(DatagramSocket socket) {
        byte[] data = new byte[64];
        long lastReply = System.currentTimeMillis();
        try {
            socket.setSoTimeout(500);
        } catch (IOException e) {
            return;
        }
        while (running && !socket.isClosed()) {
            DatagramPacket p = new DatagramPacket(data, data.length);
            try {
                socket.receive(p);
            } catch (IOException e) {
                if (running && System.currentTimeMillis() - lastReply > 1500) {
                    listener.onStatus("La PC no responde. ¿Está abierto el receptor?");
                    listener.onRumble(0);
                    listener.onLost();
                }
                continue;
            }
            if (p.getLength() < 8 || data[0] != 'C' || data[1] != 'M' || data[3] != (byte) 0x82) continue;
            lastReply = System.currentTimeMillis();
            if (data[4] != 0) listener.onStatus(problem(data[4]));
            else {
                if (p.getLength() >= 9) {
                    answered = data[8] == 1;
                    app = new String(data, 9, p.getLength() - 9, java.nio.charset.StandardCharsets.UTF_8);
                }
                listener.onStatus("Jugador " + data[5]);
                listener.onRumble(Math.max(data[6] & 0xff, data[7] & 0xff));
            }
        }
    }

    static String problem(int status) {
        if (status == 2) return "Ya hay 2 jugadores conectados";
        if (status == 3) return "Da \"Permitir\" en la ventana de la PC";
        return "La PC rechazó este celular";
    }

    /** Le dice a la PC el nombre de este celular. */
    static void hello(DatagramSocket socket, InetAddress to, int clientId, String player) {
        byte[] name = player.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        ByteBuffer b = ByteBuffer.allocate(8 + name.length).order(ByteOrder.LITTLE_ENDIAN);
        b.put((byte) 'C').put((byte) 'M').put((byte) 2).put((byte) 5).putInt(clientId).put(name);
        send(socket, b.array(), to);
    }

    /** Busca receptores en la red local. Cada resultado es {nombre, ip}. */
    static List<String[]> discover() {
        byte[] ask = {'C', 'M', 2, 1};
        Map<String, String[]> found = new LinkedHashMap<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            socket.setSoTimeout(250);
            for (int attempt = 0; attempt < 3 && found.isEmpty(); attempt++) {
                send(socket, ask, InetAddress.getByName("255.255.255.255"));
                for (InterfaceAddress a : localNetworks().keySet()) {
                    if (a.getBroadcast() != null) send(socket, ask, a.getBroadcast());
                }
                // Si el aviso general no basta (cable USB, punto de acceso, redes que lo bloquean),
                // se pregunta equipo por equipo en la misma red.
                if (attempt > 0) sweep(socket, ask);
                long until = System.currentTimeMillis() + 600;
                while (System.currentTimeMillis() < until) {
                    try {
                        DatagramPacket p = new DatagramPacket(new byte[128], 128);
                        socket.receive(p);
                        byte[] d = p.getData();
                        if (p.getLength() >= 4 && d[0] == 'C' && d[1] == 'M' && d[3] == (byte) 0x81) {
                            String name = new String(d, 4, p.getLength() - 4, java.nio.charset.StandardCharsets.UTF_8);
                            found.put(name, new String[]{name, p.getAddress().getHostAddress()});
                        }
                    } catch (IOException ignored) {
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(found.values());
    }

    /** Redes locales de este celular (sin datos móviles): dirección y nombre de la conexión. */
    private static Map<InterfaceAddress, String> localNetworks() {
        Map<InterfaceAddress, String> list = new LinkedHashMap<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name = n.getName();
                if (!n.isUp() || n.isLoopback() || name.startsWith("rmnet") || name.startsWith("ccmni")
                        || name.startsWith("pdp") || name.startsWith("v4-")) continue;
                for (InterfaceAddress a : n.getInterfaceAddresses()) {
                    if (a.getAddress() instanceof java.net.Inet4Address && !a.getAddress().isLinkLocalAddress()) {
                        list.put(a, name);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    /** Pregunta a cada dirección de la red local (las 254 de su grupo). */
    private static void sweep(DatagramSocket socket, byte[] ask) {
        for (InterfaceAddress a : localNetworks().keySet()) {
            byte[] mine = a.getAddress().getAddress();
            for (int i = 1; i < 255; i++) {
                if (i == (mine[3] & 255)) continue;
                try {
                    send(socket, ask, InetAddress.getByAddress(new byte[]{mine[0], mine[1], mine[2], (byte) i}));
                } catch (Exception ignored) {
                }
            }
        }
    }

    /** Cómo está conectado el celular: "cable", "punto", "wifi" o "nada". Sirve para dar una pista. */
    static String via() {
        boolean cable = false, wifi = false, hotspot = false;
        for (String name : localNetworks().values()) {
            if (name.startsWith("rndis") || name.startsWith("usb") || name.startsWith("eth")) cable = true;
            else if (name.startsWith("wlan")) wifi = true;
            else if (name.startsWith("ap") || name.startsWith("swlan")) hotspot = true;
        }
        return cable ? "cable" : hotspot ? "punto" : wifi ? "wifi" : "nada";
    }

    private static void send(DatagramSocket socket, byte[] data, InetAddress to) {
        try {
            socket.send(new DatagramPacket(data, data.length, to, PORT));
        } catch (IOException ignored) {
        }
    }
}