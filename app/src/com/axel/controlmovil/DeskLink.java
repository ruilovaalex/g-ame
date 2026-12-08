package com.axel.controlmovil;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Envía a la PC los movimientos del mouse y las teclas. */
final class DeskLink {
    static final int MOVE = 1, BUTTON = 2, WHEEL = 3, CHAR = 4, KEY = 5;

    private final LinkedBlockingQueue<int[]> queue = new LinkedBlockingQueue<>();
    private final String host;
    private final int clientId;
    private final String name;
    private final Link.Listener listener;
    private volatile boolean running = true;

    DeskLink(String host, int clientId, String name, Link.Listener listener) {
        this.name = name;
        this.host = host;
        this.clientId = clientId;
        this.listener = listener;
        new Thread(this::run).start();
    }

    void send(int kind, int arg, int a, int b) {
        queue.add(new int[]{kind, arg, a, b});
    }

    void stop() {
        running = false;
    }

    private void run() {
        try (DatagramSocket socket = new DatagramSocket()) {
            InetAddress address = InetAddress.getByName(host);
            new Thread(() -> read(socket)).start();
            int seq = (int) (System.currentTimeMillis() & 0x3fffffff);
            long lastHello = 0;
            // Al salir se vacía la cola, para no dejar un clic apretado.
            while (running || !queue.isEmpty()) {
                int[] e = queue.poll(200, TimeUnit.MILLISECONDS);
                if (System.currentTimeMillis() - lastHello >= 1000) {
                    lastHello = System.currentTimeMillis();
                    Link.hello(socket, address, clientId, name);
                }
                if (e == null) e = new int[]{0, 0, 0, 0}; // mantiene viva la conexión
                ByteBuffer b = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN);
                b.put((byte) 'C').put((byte) 'M').put((byte) 2).put((byte) 4);
                b.putInt(clientId).putShort((short) 0);
                b.put((byte) e[0]).put((byte) e[1]).putShort((short) e[2]).putShort((short) e[3]);
                b.putInt(++seq);
                DatagramPacket p = new DatagramPacket(b.array(), 20, address, Link.PORT);
                // Clics y teclas se repiten por si el Wi-Fi pierde un paquete; la PC ignora las copias.
                int times = e[0] == BUTTON || e[0] == CHAR || e[0] == KEY ? 3 : 1;
                try {
                    for (int i = 0; i < times; i++) socket.send(p);
                } catch (IOException ex) {
                    listener.onStatus("Sin red. Revisa el Wi-Fi.");
                }
                // Deja una pausa entre letras para que lleguen en orden.
                if (times > 1) Thread.sleep(4);
            }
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
                    listener.onLost();
                }
                continue;
            }
            if (p.getLength() < 8 || data[0] != 'C' || data[1] != 'M' || data[3] != (byte) 0x82) continue;
            lastReply = System.currentTimeMillis();
            if (data[4] != 0) listener.onStatus(Link.problem(data[4]));
            else listener.onStatus("Mouse y teclado conectados");
        }
    }
}
