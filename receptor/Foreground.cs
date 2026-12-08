// Nombre del programa que está en pantalla: ahí es donde llegan los botones.
using System.Diagnostics;
using System.Runtime.InteropServices;

static class Foreground
{
    [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr window, out uint pid);

    static uint lastPid;
    static string current = "";

    /// <summary>Vacío en el escritorio. Si miras el receptor, se conserva el anterior.</summary>
    public static string Name()
    {
        GetWindowThreadProcessId(GetForegroundWindow(), out uint pid);
        if (pid == 0 || pid == Environment.ProcessId || pid == lastPid) return current;
        lastPid = pid;
        try
        {
            using var process = Process.GetProcessById((int)pid);
            if (process.ProcessName is "explorer" or "ApplicationFrameHost" or "SearchHost" or "StartMenuExperienceHost" or "ShellExperienceHost")
                return current = "";
            string? nice = null;
            // Algunos juegos protegidos no dejan leer su descripción; queda el nombre del proceso.
            try { nice = process.MainModule?.FileVersionInfo.FileDescription?.Trim(); }
            catch (Exception) { }
            current = string.IsNullOrEmpty(nice) ? process.ProcessName : nice;
            if (current.Length > 22) current = current[..21] + "…";
        }
        catch (Exception) { current = ""; }
        return current;
    }
}
