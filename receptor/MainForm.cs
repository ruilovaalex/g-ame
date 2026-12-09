// Ventana del receptor, dibujada a mano al estilo de los menús de los años 2000.
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;

record Theme(string Name, Color Top, Color Bottom, Color Accent, Color Text, Color Soft, Color Card, Color Edge)
{
    public static readonly Theme[] All =
    {
        new("Ondas", C("#0a2a6b"), C("#04102e"), C("#4fc3ff"), C("#f2f8ff"), C("#9fbbe6"), C("#1cffffff"), C("#55ffffff")),
        new("Cristal", C("#05050f"), C("#141044"), C("#8b7bff"), C("#eeeaff"), C("#a39ccc"), C("#17ffffff"), C("#4cffffff")),
        new("Plata", C("#eef2f7"), C("#a9b6c8"), C("#1653d6"), C("#0f1b33"), C("#44546e"), C("#99ffffff"), C("#ffffffff")),
    };

    static Color C(string hex)
    {
        var s = hex.TrimStart('#');
        if (s.Length == 6) s = "ff" + s;
        return Color.FromArgb(unchecked((int)Convert.ToUInt32(s, 16)));
    }
}

/// <summary>Dos notas propias, generadas al vuelo: suben al entrar y bajan al salir.</summary>
static class Chime
{
    static readonly System.Media.SoundPlayer joined = Make(660, 990), left = Make(660, 440);

    public static void Play(bool entering) => (entering ? joined : left).Play();

    static System.Media.SoundPlayer Make(double first, double second)
    {
        const int rate = 22050, note = rate / 8;
        var data = new MemoryStream();
        var w = new BinaryWriter(data);
        w.Write("RIFF"u8); w.Write(36 + note * 4); w.Write("WAVEfmt "u8);
        w.Write(16); w.Write((short)1); w.Write((short)1); w.Write(rate); w.Write(rate * 2);
        w.Write((short)2); w.Write((short)16); w.Write("data"u8); w.Write(note * 4);
        foreach (double hz in new[] { first, second })
            for (int i = 0; i < note; i++)
            {
                // Entrada suave y caida, para que no haga "clic".
                double volume = Math.Min(1, i / 200.0) * (1 - (double)i / note);
                w.Write((short)(Math.Sin(2 * Math.PI * hz * i / rate) * volume * 9000));
            }
        data.Position = 0;
        var player = new System.Media.SoundPlayer(data);
        player.Load();
        return player;
    }
}

sealed class MainForm : Form
{
    const int W = 460, H = 620;

    static readonly Dictionary<string, Image> icons = new();

    static Image Picture(string name)
    {
        if (!icons.TryGetValue(name, out var image))
            icons[name] = image = Image.FromStream(typeof(MainForm).Assembly.GetManifestResourceStream(name + ".png")!);
        return image;
    }

    readonly Server? server;
    readonly string settings = Path.Combine(AppContext.BaseDirectory, "ajustes.txt");
    readonly List<(RectangleF Box, Action Click)> hits = new();
    readonly System.Windows.Forms.Timer timer = new() { Interval = 40 };
    readonly NotifyIcon? tray;
    Snapshot state;
    int theme;
    bool sound = true;
    readonly bool[] present = new bool[Server.MaxPlayers];
    float time;
    int? lastRequest;
    string address = "";
    long addressAt = -10000;

    MainForm(Server? server, Snapshot state)
    {
        this.server = server;
        this.state = state;
        Text = "G-AME";
        DoubleBuffered = true;
        FormBorderStyle = FormBorderStyle.FixedSingle;
        MaximizeBox = false;
        StartPosition = FormStartPosition.CenterScreen;
        AutoScaleMode = AutoScaleMode.None;
        ClientSize = new Size(W * DeviceDpi / 96, H * DeviceDpi / 96);
        Icon = MakeIcon();
        // ajustes.txt: "tema sonido".
        if (File.Exists(settings))
        {
            var parts = File.ReadAllText(settings).Split(' ');
            if (int.TryParse(parts[0], out int t)) theme = Math.Clamp(t, 0, Theme.All.Length - 1);
            sound = parts.Length < 2 || parts[1] != "0";
        }
    }

    public MainForm(Server server) : this(server, server.State)
    {
        tray = new NotifyIcon { Icon = Icon, Text = "G-AME", Visible = true };
        var menu = new ContextMenuStrip();
        menu.Items.Add("Abrir", null, (_, _) => Restore());
        menu.Items.Add("Salir", null, (_, _) => Close());
        tray.ContextMenuStrip = menu;
        tray.DoubleClick += (_, _) => Restore();
        tray.BalloonTipClicked += (_, _) => Restore();
        timer.Tick += (_, _) => Tick();
        timer.Start();
    }

    void Restore()
    {
        Show();
        WindowState = FormWindowState.Normal;
        Activate();
    }

    void Tick()
    {
        state = server!.State;
        // Aviso sonoro cuando entra o sale un jugador, tambien minimizado.
        for (int i = 0; i < Server.MaxPlayers; i++)
        {
            bool here = state.Players[i] != null;
            if (here == present[i]) continue;
            present[i] = here;
            if (sound) Chime.Play(here);
        }
        if (state.Pending?.Id is int id && id != lastRequest)
        {
            lastRequest = id;
            // Si la ventana está escondida, se muestra para poder dar permiso.
            if (!Visible || WindowState == FormWindowState.Minimized) Restore();
            tray!.ShowBalloonTip(5000, "G-AME", $"{state.Pending.Name} quiere conectarse", ToolTipIcon.Info);
        }
        if (state.Pending == null) lastRequest = null;
        if (!Visible) return;
        time += 0.04f;
        Invalidate();
    }

    protected override void OnResize(EventArgs e)
    {
        base.OnResize(e);
        // Al minimizar queda junto al reloj; la X cierra el receptor.
        if (WindowState == FormWindowState.Minimized && tray != null) Hide();
    }

    protected override void OnFormClosed(FormClosedEventArgs e)
    {
        timer.Stop();
        if (tray != null) { tray.Visible = false; tray.Dispose(); }
        base.OnFormClosed(e);
    }

    protected override void OnMouseClick(MouseEventArgs e)
    {
        var p = new PointF(e.X * 96f / DeviceDpi, e.Y * 96f / DeviceDpi);
        foreach (var (box, click) in hits.ToArray())
            if (box.Contains(p)) { click(); Invalidate(); return; }
    }

    protected override void OnMouseMove(MouseEventArgs e)
    {
        var p = new PointF(e.X * 96f / DeviceDpi, e.Y * 96f / DeviceDpi);
        Cursor = hits.Any(h => h.Box.Contains(p)) ? Cursors.Hand : Cursors.Default;
    }

    protected override void OnPaint(PaintEventArgs e)
    {
        var g = e.Graphics;
        g.ScaleTransform(DeviceDpi / 96f, DeviceDpi / 96f);
        Draw(g);
    }

    void Draw(Graphics g)
    {
        var t = Theme.All[theme];
        g.SmoothingMode = SmoothingMode.AntiAlias;
        g.TextRenderingHint = System.Drawing.Text.TextRenderingHint.AntiAliasGridFit;
        hits.Clear();
        Backdrop(g, t);

        g.InterpolationMode = InterpolationMode.HighQualityBicubic;
        g.DrawImage(Picture("launcher"), 24, 22, 62, 62);
        Write(g, "G-AME", 22, FontStyle.Bold, t.Text, 94, 22);
        long now = Environment.TickCount64;
        if (server == null) address = "192.168.42.50 · cable USB     172.21.0.78 · Wi-Fi";
        else if (now - addressAt > 5000) { addressAt = now; address = string.Join("     ", Server.Addresses()); }
        // Las direcciones sirven para escribirlas a mano en el celular cuando la busqueda no encuentra la PC.
        Write(g, address.Length > 0 ? address : "sin red", 9.5f, FontStyle.Regular, t.Soft, 96, 66);

        Button(g, t, new RectangleF(W - 122, 30, 98, 26), sound ? "Sonido: sí" : "Sonido: no", false, ToggleSound);

        float y = 92;
        if (state.Pending is { } request)
        {
            var card = new RectangleF(24, y, W - 48, 116);
            Card(g, t, card, t.Accent);
            Write(g, $"{request.Name} quiere conectarse", 12, FontStyle.Bold, t.Text, 42, y + 12);
            Write(g, $"{request.Address} · podrá usar control, mouse y teclado", 9, FontStyle.Regular, t.Soft, 43, y + 40);
            Button(g, t, new RectangleF(42, y + 68, 180, 34), "Permitir", true, () => server?.Allow(request.Id));
            Button(g, t, new RectangleF(236, y + 68, 180, 34), "Rechazar", false, () => server?.Reject(request.Id));
            y += 128;
        }

        for (int i = 0; i < Server.MaxPlayers; i++)
        {
            var p = state.Players[i];
            // Cada jugador tiene su color: 1 azul y 2 rojo, igual que en el celular.
            var color = i == 0 ? Color.FromArgb(61, 139, 255) : Color.FromArgb(255, 77, 94);
            Card(g, t, new RectangleF(24, y, W - 48, 70), p != null ? color : t.Edge);
            using (var dot = new SolidBrush(p != null ? color : Color.FromArgb(60, color)))
                g.FillEllipse(dot, 40, y + 19, 32, 32);
            Write(g, $"{i + 1}", 13, FontStyle.Bold, p != null ? Color.White : t.Text, 49, y + 23);
            Write(g, p?.Name ?? $"Jugador {i + 1}", 12.5f, FontStyle.Bold, t.Text, 86, y + 13);
            Write(g, p == null ? "Esperando un celular…" : Pressed(p, state.App), 9.5f, FontStyle.Regular, t.Soft, 87, y + 40);
            if (p != null)
            {
                Stick(g, t, color, W - 112, y + 35, p.Lx, p.Ly);
                Stick(g, t, color, W - 62, y + 35, p.Rx, p.Ry);
            }
            y += 80;
        }
        g.DrawImage(Picture("mouse"), 28, y - 3, 30, 30);
        Write(g, state.Mouse != null ? $"Mouse y teclado en uso: {state.Mouse}" : "Mouse y teclado: sin usar",
            9.5f, FontStyle.Regular, t.Soft, 64, y + 2);
        y += 32;

        if (state.Approved.Count > 0)
        {
            Write(g, "CELULARES PERMITIDOS", 8.5f, FontStyle.Bold, t.Soft, 28, y);
            y += 22;
            foreach (var (id, name) in state.Approved.TakeLast(state.Pending == null ? 4 : 2))
            {
                Write(g, name, 10, FontStyle.Regular, t.Text, 30, y + 3);
                int key = id;
                Button(g, t, new RectangleF(W - 112, y, 88, 24), "Olvidar", false, () => server?.Forget(key));
                y += 30;
            }
        }

        // Selector de tema.
        for (int i = 0; i < Theme.All.Length; i++)
        {
            int index = i;
            Button(g, t, new RectangleF(24 + i * 140, H - 62, 132, 32), Theme.All[i].Name, i == theme, () => SetTheme(index));
        }
        Write(g, "Minimiza para dejarlo junto al reloj", 8.5f, FontStyle.Regular, t.Soft, 118, H - 24);
    }

    /// <summary>Probador: nombra lo que se esta presionando.</summary>
    static string Pressed(PlayerInfo p, string app)
    {
        if (p.Paused) return "En pausa: celular interrumpido";
        string[] names = p.Ps
            ? new[] { "✕", "○", "□", "△", "L1", "R1", "Share", "Options", "L3", "R3", "▲", "▼", "◀", "▶", "PS" }
            : new[] { "A", "B", "X", "Y", "LB", "RB", "Back", "Start", "L3", "R3", "▲", "▼", "◀", "▶", "Guide" };
        var list = names.Where((_, bit) => (p.Buttons & (1 << bit)) != 0).ToList();
        if (p.Lt > 0) list.Add(p.Ps ? "L2" : "LT");
        if (p.Rt > 0) list.Add(p.Ps ? "R2" : "RT");
        if (list.Count > 0) return string.Join("  ", list.Take(8));
        string kind = p.Ps ? "PlayStation" : "Xbox";
        if (p.Answered) return $"✓ {kind} reconocido: el juego respondió";
        return app.Length > 0 ? $"✓ {kind} listo · en pantalla: {app}" : $"✓ {kind} listo · abre tu juego";
    }

    static void Stick(Graphics g, Theme t, Color color, float x, float y, int sx, int sy)
    {
        using var ring = new Pen(t.Edge, 1.4f);
        using var dot = new SolidBrush(color);
        g.DrawEllipse(ring, x - 19, y - 19, 38, 38);
        g.FillEllipse(dot, x - 6 + sx / 32768f * 13, y - 6 - sy / 32768f * 13, 12, 12);
    }

    void SetTheme(int index)
    {
        theme = index;
        SaveSettings();
    }

    void ToggleSound()
    {
        sound = !sound;
        SaveSettings();
        if (sound) Chime.Play(true);
    }

    void SaveSettings()
    {
        try { File.WriteAllText(settings, $"{theme} {(sound ? 1 : 0)}"); }
        catch (IOException) { }
    }

    void Backdrop(Graphics g, Theme t)
    {
        var all = new RectangleF(0, 0, W, H);
        using (var fill = new LinearGradientBrush(all, t.Top, t.Bottom, 90f)) g.FillRectangle(fill, all);

        if (t.Name == "Ondas")
        {
            // Cintas de luz que ondulan.
            for (int k = 0; k < 3; k++)
            {
                var points = new List<PointF>();
                for (int x = 0; x <= W; x += 12)
                    points.Add(new PointF(x, H * 0.62f + k * 22 + (float)Math.Sin(x / 90.0 + time * (0.5 + k * 0.2) + k * 2) * (38 - k * 8)));
                points.Add(new PointF(W, H));
                points.Add(new PointF(0, H));
                using var wave = new SolidBrush(Color.FromArgb(22, t.Accent));
                g.FillPolygon(wave, points.ToArray());
            }
        }
        else if (t.Name == "Cristal")
        {
            // Torres de luz y partículas que suben.
            for (int i = 0; i < 11; i++)
            {
                float height = 70 + (i * 67 % 190);
                var tower = new RectangleF(i * 44 + 4, H - height, 22, height + 1);
                using var fill = new LinearGradientBrush(tower, Color.FromArgb(70, t.Accent), Color.FromArgb(5, t.Accent), 90f);
                g.FillRectangle(fill, tower);
            }
            using var spark = new SolidBrush(Color.FromArgb(120, t.Accent));
            for (int i = 0; i < 26; i++)
            {
                float x = i * 97 % W;
                float y = H - (i * 53 + time * (14 + i % 5 * 6)) % H;
                g.FillEllipse(spark, x, y, 3, 3);
            }
        }
        else
        {
            // Metal cepillado, un brillo que cruza y destellos de cuatro puntas.
            using var line = new Pen(Color.FromArgb(35, Color.White));
            for (int y = 0; y < H; y += 3) g.DrawLine(line, 0, y, W, y);
            float sx = time * 60 % (W + 400) - 200;
            using var shine = new SolidBrush(Color.FromArgb(55, Color.White));
            g.FillPolygon(shine, new[] { new PointF(sx, 0), new PointF(sx + 70, 0), new PointF(sx - 90, H), new PointF(sx - 160, H) });
            Star(g, 400, 44, 14);
            Star(g, 372, 70, 7);
            Star(g, 56, 486, 9);
        }
    }

    static void Star(Graphics g, float x, float y, float r)
    {
        float s = r * 0.18f;
        using var white = new SolidBrush(Color.White);
        g.FillPolygon(white, new[]
        {
            new PointF(x, y - r), new PointF(x + s, y - s), new PointF(x + r, y), new PointF(x + s, y + s),
            new PointF(x, y + r), new PointF(x - s, y + s), new PointF(x - r, y), new PointF(x - s, y - s)
        });
    }

    static GraphicsPath Round(RectangleF r, float radius)
    {
        var path = new GraphicsPath();
        float d = radius * 2;
        path.AddArc(r.X, r.Y, d, d, 180, 90);
        path.AddArc(r.Right - d, r.Y, d, d, 270, 90);
        path.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
        path.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
        path.CloseFigure();
        return path;
    }

    static void Card(Graphics g, Theme t, RectangleF box, Color edge)
    {
        using var path = Round(box, 14);
        using var fill = new SolidBrush(t.Card);
        using var pen = new Pen(edge, 1.4f);
        g.FillPath(fill, path);
        g.DrawPath(pen, path);
    }

    void Button(Graphics g, Theme t, RectangleF box, string label, bool strong, Action click)
    {
        using var path = Round(box, box.Height / 2);
        using var fill = new SolidBrush(strong ? t.Accent : t.Card);
        using var pen = new Pen(t.Edge);
        g.FillPath(fill, path);
        g.DrawPath(pen, path);
        // Reflejo de cristal en la mitad de arriba.
        using (var gloss = Round(new RectangleF(box.X + 6, box.Y + 2, box.Width - 12, box.Height * 0.4f), box.Height * 0.2f))
        using (var white = new SolidBrush(Color.FromArgb(strong ? 70 : 30, Color.White)))
            g.FillPath(white, gloss);
        using var font = new Font("Segoe UI", 9.5f, FontStyle.Bold);
        using var brush = new SolidBrush(strong ? (t.Name == "Plata" ? Color.White : t.Bottom) : t.Text);
        using var center = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Center };
        g.DrawString(label, font, brush, box, center);
        hits.Add((box, click));
    }

    static void Write(Graphics g, string text, float size, FontStyle style, Color color, float x, float y)
    {
        using var font = new Font("Segoe UI", size, style);
        using var brush = new SolidBrush(color);
        g.DrawString(text, font, brush, x, y);
    }

    static Icon MakeIcon()
    {
        using var small = new Bitmap(Picture("launcher"), 32, 32);
        return Icon.FromHandle(small.GetHicon());
    }

    /// <summary>Imagen de muestra con los tres temas, con datos de ejemplo.</summary>
    public static void Preview(string path)
    {
        var sample = new Snapshot(
            new PlayerInfo?[] { new("Celular de ejemplo", false), null },
            new Request(1, "Segundo celular", "192.168.1.20"),
            new[] { (2, "Celular de ejemplo") }, null);
        using var sheet = new Bitmap(W * 3 + 20, H);
        using var g = Graphics.FromImage(sheet);
        for (int i = 0; i < Theme.All.Length; i++)
        {
            using var form = new MainForm(null, sample) { theme = i, time = 3 };
            using var one = new Bitmap(W, H);
            using (var og = Graphics.FromImage(one)) form.Draw(og);
            g.DrawImage(one, i * (W + 10), 0, W, H);
        }
        sheet.Save(path, ImageFormat.Png);
    }
}
