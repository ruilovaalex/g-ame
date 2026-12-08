// Un control virtual (Xbox 360 o DualShock 4) por jugador.
using System.Buffers.Binary;
using Nefarius.ViGEm.Client;
using Nefarius.ViGEm.Client.Targets;
using Nefarius.ViGEm.Client.Targets.DualShock4;
using Nefarius.ViGEm.Client.Targets.Xbox360;

sealed class Player : IDisposable
{
    // Orden de bits que envía el celular.
    static readonly Xbox360Button[] XboxButtons =
    {
        Xbox360Button.A, Xbox360Button.B, Xbox360Button.X, Xbox360Button.Y,
        Xbox360Button.LeftShoulder, Xbox360Button.RightShoulder, Xbox360Button.Back, Xbox360Button.Start,
        Xbox360Button.LeftThumb, Xbox360Button.RightThumb, Xbox360Button.Up, Xbox360Button.Down,
        Xbox360Button.Left, Xbox360Button.Right, Xbox360Button.Guide
    };

    readonly IXbox360Controller? xbox;
    readonly IDualShock4Controller? ds4;

    public int Id { get; }
    public bool IsPs => ds4 != null;
    public uint Seq;
    public long LastSeen;
    public bool Neutral = true;
    public volatile byte Large, Small;
    // Un juego que manda vibracion demuestra que reconocio el control.
    public volatile bool Answered;
    // Lo que se esta presionando ahora, para el probador de la ventana.
    public int Buttons, Lt, Rt, Lx, Ly, Rx, Ry;
    // Pausa automatica si el celular se interrumpe.
    public bool AutoPause, Paused;
    public long PauseUntil;

    public Player(ViGEmClient client, int id, bool ps)
    {
        Id = id;
        if (ps)
        {
            ds4 = client.CreateDualShock4Controller();
            ds4.AutoSubmitReport = false;
#pragma warning disable CS0618
            ds4.FeedbackReceived += (_, e) => Feedback(e.LargeMotor, e.SmallMotor);
#pragma warning restore CS0618
            ds4.Connect();
        }
        else
        {
            xbox = client.CreateXbox360Controller();
            xbox.AutoSubmitReport = false;
            xbox.FeedbackReceived += (_, e) => Feedback(e.LargeMotor, e.SmallMotor);
            xbox.Connect();
        }
    }

    void Feedback(byte large, byte small)
    {
        Large = large;
        Small = small;
        if (large > 0 || small > 0) Answered = true;
    }

    public void Apply(byte[] d)
    {
        int buttons = BinaryPrimitives.ReadUInt16LittleEndian(d.AsSpan(12));
        Set(buttons, d[14], d[15],
            BinaryPrimitives.ReadInt16LittleEndian(d.AsSpan(16)), BinaryPrimitives.ReadInt16LittleEndian(d.AsSpan(18)),
            BinaryPrimitives.ReadInt16LittleEndian(d.AsSpan(20)), BinaryPrimitives.ReadInt16LittleEndian(d.AsSpan(22)));
    }

    /// <summary>Pulsa Start un instante para pausar el juego.</summary>
    public void Pause(long now)
    {
        Paused = true;
        PauseUntil = now + 150;
        Set(1 << 7, 0, 0, 0, 0, 0, 0);
    }

    public void Release()
    {
        Set(0, 0, 0, 0, 0, 0, 0);
        Neutral = true;
    }

    void Set(int b, byte lt, byte rt, short lx, short ly, short rx, short ry)
    {
        Neutral = false;
        Buttons = b; Lt = lt; Rt = rt; Lx = lx; Ly = ly; Rx = rx; Ry = ry;
        bool On(int bit) => (b & (1 << bit)) != 0;
        if (xbox != null)
        {
            for (int i = 0; i < XboxButtons.Length; i++) xbox.SetButtonState(XboxButtons[i], On(i));
            xbox.SetSliderValue(Xbox360Slider.LeftTrigger, lt);
            xbox.SetSliderValue(Xbox360Slider.RightTrigger, rt);
            xbox.SetAxisValue(Xbox360Axis.LeftThumbX, lx);
            xbox.SetAxisValue(Xbox360Axis.LeftThumbY, ly);
            xbox.SetAxisValue(Xbox360Axis.RightThumbX, rx);
            xbox.SetAxisValue(Xbox360Axis.RightThumbY, ry);
            xbox.SubmitReport();
            return;
        }
        var pad = ds4!;
        pad.SetButtonState(DualShock4Button.Cross, On(0));
        pad.SetButtonState(DualShock4Button.Circle, On(1));
        pad.SetButtonState(DualShock4Button.Square, On(2));
        pad.SetButtonState(DualShock4Button.Triangle, On(3));
        pad.SetButtonState(DualShock4Button.ShoulderLeft, On(4));
        pad.SetButtonState(DualShock4Button.ShoulderRight, On(5));
        pad.SetButtonState(DualShock4Button.Share, On(6));
        pad.SetButtonState(DualShock4Button.Options, On(7));
        pad.SetButtonState(DualShock4Button.ThumbLeft, On(8));
        pad.SetButtonState(DualShock4Button.ThumbRight, On(9));
        pad.SetButtonState(DualShock4Button.TriggerLeft, lt > 0);
        pad.SetButtonState(DualShock4Button.TriggerRight, rt > 0);
        pad.SetButtonState(DualShock4SpecialButton.Ps, On(14));
        bool up = On(10), down = On(11), left = On(12), right = On(13);
        pad.SetDPadDirection(
            up && right ? DualShock4DPadDirection.Northeast :
            up && left ? DualShock4DPadDirection.Northwest :
            down && right ? DualShock4DPadDirection.Southeast :
            down && left ? DualShock4DPadDirection.Southwest :
            up ? DualShock4DPadDirection.North :
            down ? DualShock4DPadDirection.South :
            left ? DualShock4DPadDirection.West :
            right ? DualShock4DPadDirection.East : DualShock4DPadDirection.None);
        pad.SetSliderValue(DualShock4Slider.LeftTrigger, lt);
        pad.SetSliderValue(DualShock4Slider.RightTrigger, rt);
        // En PlayStation el eje va de 0 a 255 y "arriba" es 0.
        static byte Axis(int v) => (byte)Math.Clamp((v + 32768) >> 8, 0, 255);
        pad.SetAxisValue(DualShock4Axis.LeftThumbX, Axis(lx));
        pad.SetAxisValue(DualShock4Axis.LeftThumbY, Axis(-ly));
        pad.SetAxisValue(DualShock4Axis.RightThumbX, Axis(rx));
        pad.SetAxisValue(DualShock4Axis.RightThumbY, Axis(-ry));
        pad.SubmitReport();
    }

    public void Dispose()
    {
        try { xbox?.Disconnect(); ds4?.Disconnect(); }
        catch (Exception) { }
    }
}
