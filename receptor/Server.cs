// Recibe por UDP lo que envían los celulares. Un solo hilo maneja controles, mouse y permisos.
using System.Buffers.Binary;
using System.Collections.Concurrent;
using System.Diagnostics;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Text;
using Nefarius.ViGEm.Client;

record PlayerInfo(string Name, bool Ps, int Buttons = 0, int Lt = 0, int Rt = 0, int Lx = 0, int Ly = 0, int Rx = 0, int Ry = 0, bool Paused = false, bool Answered = false);
record Request(int Id, string Name, string Address);
record Snapshot(PlayerInfo?[] Players, Request? Pending, IReadOnlyList<(int Id, string Name)> Approved, string? Mouse, string App = "");

sealed class Server : IDisposable
{
    const int Port = 28410;
    public const int MaxPlayers = 2;

    readonly ViGEmClient? client;
    readonly Socket socket = new(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
    readonly Player?[] players = new Player?[MaxPlayers];
    readonly Desktop desktop = new();
    readonly Stopwatch clock = Stopwatch.StartNew();
    readonly ConcurrentQueue<Action> commands = new();
    readonly string file = Path.Combine(AppContext.BaseDirectory, "aprobados.txt");
    readonly Dictionary<int, string> approved = new();
    readonly Dictionary<int, string> names = new();
    readonly HashSet<int> rejected = new();
    Request? pending;
    long pendingSeen, mouseSeen, appSeen;
    string app = "";
    int mouseId;
    Thread? thread;
    volatile bool running = true;
    volatile Snapshot snapshot = new(new PlayerInfo?[MaxPlayers], null, Array.Empty<(int, string)>(), null);

    public string? Error { get; }
    public Snapshot State => snapshot;

    public Server(bool localOnly)
    {
        try { client = new ViGEmClient(); }
        catch (Exception e)
        {
            Error = "No se pudo abrir ViGEmBus, el driver del control virtual.\n" + e.Message;
            return;
        }
        try { socket.Bind(new IPEndPoint(localOnly ? IPAddress.Loopback : IPAddress.Any, Port)); }
        catch (SocketException)
        {
            Error = $"El puerto {Port} está ocupado. ¿Hay otro receptor abierto?";
            return;
        }
        // Evita errores de Windows al responder a un celular que ya se fue.
        socket.IOControl(unchecked((int)0x9800000C), new byte[] { 0, 0, 0, 0 }, null);
        socket.ReceiveTimeout = 100;

        if (File.Exists(file))
            foreach (var line in File.ReadAllLines(file))
            {
                var parts = line.Split('|', 2);
                if (int.TryParse(parts[0], out int id)) approved[id] = parts.Length > 1 ? parts[1] : "Celular";
            }
    }

    /// <summary>Direcciones de esta PC para escribir en el celular, con el tipo de conexión.</summary>
    public static IEnumerable<string> Addresses() => NetworkInterface.GetAllNetworkInterfaces()
        .Where(n => n.OperationalStatus == OperationalStatus.Up && n.GetIPProperties().GatewayAddresses.Count > 0)
        .SelectMany(n => n.GetIPProperties().UnicastAddresses
            .Where(a => a.Address.AddressFamily == AddressFamily.InterNetwork)
            .Select(a => $"{a.Address} · {Kind(n)}"));

    static string Kind(NetworkInterface n)
    {
        string d = n.Description;
        if (d.Contains("RNDIS", StringComparison.OrdinalIgnoreCase) || d.Contains("Remote NDIS", StringComparison.OrdinalIgnoreCase)
            || d.Contains("USB", StringComparison.OrdinalIgnoreCase) || d.Contains("Android", StringComparison.OrdinalIgnoreCase))
            return "cable USB";
        return n.NetworkInterfaceType == NetworkInterfaceType.Wireless80211 ? "Wi-Fi" : "cable";
    }

    public void Start()
    {
        thread = new Thread(Run) { IsBackground = true };
        thread.Start();
    }

    // Órdenes de la ventana: se ejecutan en el hilo de red.
    public void Allow(int id) => commands.Enqueue(() =>
    {
        if (pending?.Id != id) return;
        approved[id] = pending.Name;
        pending = null;
        Save();
    });

    public void Reject(int id) => commands.Enqueue(() =>
    {
        rejected.Add(id);
        if (pending?.Id == id) pending = null;
    });

    public void Forget(int id) => commands.Enqueue(() =>
    {
        approved.Remove(id);
        for (int i = 0; i < MaxPlayers; i++)
            if (players[i]?.Id == id) Remove(i);
        Save();
    });

    void Save()
    {
        try { File.WriteAllLines(file, approved.Select(a => $"{a.Key}|{a.Value}")); }
        catch (IOException) { }
    }

    void Run()
    {
        var buffer = new byte[256];
        while (running)
        {
            EndPoint from = new IPEndPoint(IPAddress.Any, 0);
            int n = 0;
            try { n = socket.ReceiveFrom(buffer, ref from); }
            catch (SocketException) { }
            catch (ObjectDisposedException) { break; }

            while (commands.TryDequeue(out var command)) command();
            long now = clock.ElapsedMilliseconds;
            desktop.Tick(now);
            if (now - appSeen > 1000)
            {
                appSeen = now;
                app = Foreground.Name();
            }
            Expire(now);

            if (n >= 4 && buffer[0] == 'C' && buffer[1] == 'M' && buffer[2] == 2)
                Handle(buffer, n, (IPEndPoint)from, now);
            Publish(now);
        }
    }

    void Expire(long now)
    {
        for (int i = 0; i < MaxPlayers; i++)
        {
            var p = players[i];
            if (p == null) continue;
            // Si el celular deja de enviar, se sueltan los botones para que no queden pegados.
            if (p.PauseUntil > 0)
            {
                if (now >= p.PauseUntil) { p.Release(); p.PauseUntil = 0; }
            }
            else if (!p.Neutral && now - p.LastSeen > 500) p.Release();
            if (p.AutoPause && !p.Paused && now - p.LastSeen > 1500) p.Pause(now);
            // En pausa se conserva mas tiempo para que el juego no pierda el control.
            if (now - p.LastSeen > (p.Paused ? 300000 : 30000)) Remove(i);
        }
        if (pending != null && now - pendingSeen > 5000) pending = null;
    }

    void Handle(byte[] d, int n, IPEndPoint remote, long now)
    {
        int type = d[3];
        if (type == 1) // búsqueda de la PC
        {
            var name = Encoding.UTF8.GetBytes(Environment.MachineName);
            Send(remote, new byte[] { (byte)'C', (byte)'M', 2, 0x81 }.Concat(name).ToArray());
            return;
        }
        if (n < 8) return;
        int id = BinaryPrimitives.ReadInt32LittleEndian(d.AsSpan(4));

        if (type == 5) // el celular dice cómo se llama
        {
            var name = new string(Encoding.UTF8.GetString(d, 8, n - 8).Where(c => !char.IsControl(c) && c != '|').Take(30).ToArray());
            if (names.Count < 50 || names.ContainsKey(id)) names[id] = name;
            // El nombre de jugador puede cambiarse en la app.
            if (name.Length > 0 && approved.TryGetValue(id, out var saved) && saved != name)
            {
                approved[id] = name;
                Save();
            }
            return;
        }
        if (!((type is 2 or 3 && n >= 28) || (type == 4 && n >= 20))) return;

        if (!approved.ContainsKey(id))
        {
            if (type == 3) return;
            if (rejected.Contains(id)) { Reply(remote, 4, 0, 0, 0); return; }
            if (pending == null || pending.Id == id)
            {
                pending = new Request(id, names.GetValueOrDefault(id, "Celular"), remote.Address.ToString());
                pendingSeen = now;
            }
            Reply(remote, 3, 0, 0, 0);
            return;
        }

        if (type == 4) // mouse y teclado
        {
            desktop.Handle(d, id, now);
            mouseId = id;
            mouseSeen = now;
            Reply(remote, 0, 0, 0, 0);
            return;
        }

        int slot = Array.FindIndex(players, p => p != null && p.Id == id);
        if (type == 3)
        {
            if (slot < 0) return;
            var leaving = players[slot]!;
            // Interrupcion (llamada, cambio de app): se pausa y se guarda el sitio.
            if ((d[11] & 2) != 0 && leaving.AutoPause)
            {
                if (!leaving.Paused) leaving.Pause(now);
                leaving.LastSeen = now;
            }
            else Remove(slot);
            return;
        }

        bool ps = d[10] == 1;
        if (slot >= 0 && players[slot]!.IsPs != ps) Remove(slot);
        if (slot < 0 || players[slot] == null)
        {
            if (slot < 0) slot = Array.FindIndex(players, p => p == null);
            if (slot < 0) { Reply(remote, 2, 0, 0, 0); return; }
            try { players[slot] = new Player(client!, id, ps); }
            catch (Exception) { return; }
        }

        var player = players[slot]!;
        uint seq = BinaryPrimitives.ReadUInt32LittleEndian(d.AsSpan(24));
        // Descarta paquetes que llegan en desorden.
        if (unchecked((int)(seq - player.Seq)) <= 0 && now - player.LastSeen < 500) return;
        player.Seq = seq;
        player.LastSeen = now;
        player.AutoPause = (d[11] & 1) != 0;
        player.Paused = false;
        player.PauseUntil = 0;
        player.Apply(d);
        // Respuesta con aviso: si el juego contesto y a que programa van los botones.
        Send(remote, new byte[] { (byte)'C', (byte)'M', 2, 0x82, 0, (byte)(slot + 1), player.Large, player.Small,
            (byte)(player.Answered ? 1 : 0) }.Concat(Encoding.UTF8.GetBytes(app).Take(50)).ToArray());
    }

    void Publish(long now)
    {
        var list = players.Select(p => p == null ? null : new PlayerInfo(approved.GetValueOrDefault(p.Id, "Celular"), p.IsPs,
            p.Buttons, p.Lt, p.Rt, p.Lx, p.Ly, p.Rx, p.Ry, p.Paused, p.Answered)).ToArray();
        var mouse = mouseSeen > 0 && now - mouseSeen < 1500 ? approved.GetValueOrDefault(mouseId) : null;
        snapshot = new Snapshot(list, pending, approved.Select(a => (a.Key, a.Value)).ToList(), mouse, app);
    }

    void Remove(int i)
    {
        players[i]?.Dispose();
        players[i] = null;
    }

    void Reply(IPEndPoint to, int status, int number, byte large, byte small) =>
        Send(to, new byte[] { (byte)'C', (byte)'M', 2, 0x82, (byte)status, (byte)number, large, small });

    void Send(IPEndPoint to, byte[] data)
    {
        try { socket.SendTo(data, to); }
        catch (SocketException) { }
    }

    public void Dispose()
    {
        running = false;
        thread?.Join(1000);
        for (int i = 0; i < MaxPlayers; i++) Remove(i);
        socket.Dispose();
        client?.Dispose();
    }
}
