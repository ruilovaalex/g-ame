// Mouse y teclado desde el celular. El permiso lo controla Server.
using System.Buffers.Binary;
using System.Runtime.InteropServices;

sealed class Desktop
{
    readonly HashSet<int> heldButtons = new();
    int owner;
    uint seq;
    long lastSeen;

    /// <summary>Suelta los clics si se pierde la senal.</summary>
    public void Tick(long now)
    {
        if (heldButtons.Count > 0 && now - lastSeen > 1000) ReleaseAll();
    }

    public void Handle(byte[] d, int id, long now)
    {
        uint number = BinaryPrimitives.ReadUInt32LittleEndian(d.AsSpan(16));
        if (id == owner && unchecked((int)(number - seq)) <= 0 && now - lastSeen < 1000) return;
        owner = id;
        seq = number;
        lastSeen = now;

        int kind = d[10], arg = d[11];
        short a = BinaryPrimitives.ReadInt16LittleEndian(d.AsSpan(12));
        short b = BinaryPrimitives.ReadInt16LittleEndian(d.AsSpan(14));
        switch (kind)
        {
            case 1: Mouse(0x0001, a, b, 0); break;                       // mover
            case 2: Button(arg, a != 0); break;                          // clic
            case 3: Mouse(0x0800, 0, 0, a); break;                       // rueda
            case 4: Unicode((ushort)a); break;                           // letra
            case 5: Key((ushort)arg); break;                             // tecla especial
        }
    }

    void Button(int button, bool down)
    {
        if (button > 1) return;
        uint flag = button == 0 ? (down ? 0x0002u : 0x0004u) : (down ? 0x0008u : 0x0010u);
        if (down) heldButtons.Add(button); else heldButtons.Remove(button);
        Mouse(flag, 0, 0, 0);
    }

    void ReleaseAll()
    {
        foreach (var button in heldButtons.ToArray()) Button(button, false);
    }

    // Solo se aceptan las teclas que ofrece la app.
    static readonly HashSet<ushort> Allowed = new() { 0x08, 0x09, 0x0D, 0x1B, 0x25, 0x26, 0x27, 0x28, 0x5B };

    static void Key(ushort vk)
    {
        if (!Allowed.Contains(vk)) return;
        uint extended = vk is (>= 0x25 and <= 0x28) or 0x5B ? 1u : 0u;
        Send(Keyboard(vk, 0, extended), Keyboard(vk, 0, extended | 2));
    }

    static void Unicode(ushort c)
    {
        if (c < 32) return;
        Send(Keyboard(0, c, 4), Keyboard(0, c, 4 | 2));
    }

    static void Mouse(uint flags, int dx, int dy, int data) =>
        Send(new Input { type = 0, u = new Union { mouse = new MouseInput { dx = dx, dy = dy, mouseData = data, flags = flags } } });

    static Input Keyboard(ushort vk, ushort scan, uint flags) =>
        new() { type = 1, u = new Union { keyboard = new KeyboardInput { vk = vk, scan = scan, flags = flags } } };

    static void Send(params Input[] inputs) => SendInput((uint)inputs.Length, inputs, Marshal.SizeOf<Input>());

    [DllImport("user32.dll")] static extern uint SendInput(uint count, Input[] inputs, int size);

    [StructLayout(LayoutKind.Sequential)] struct Input { public uint type; public Union u; }
    [StructLayout(LayoutKind.Explicit)] struct Union
    {
        [FieldOffset(0)] public MouseInput mouse;
        [FieldOffset(0)] public KeyboardInput keyboard;
    }
    [StructLayout(LayoutKind.Sequential)] struct MouseInput { public int dx, dy, mouseData; public uint flags, time; public IntPtr extra; }
    [StructLayout(LayoutKind.Sequential)] struct KeyboardInput { public ushort vk, scan; public uint flags, time; public IntPtr extra; }
}
