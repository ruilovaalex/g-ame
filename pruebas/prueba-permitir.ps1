# Pide permiso con un celular simulado, pulsa "Permitir" en la ventana y confirma que entra.
param([string]$Exe, [string]$Shot)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
Add-Type -TypeDefinition @'
using System; using System.Runtime.InteropServices;
public static class Win {
  [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; }
  [DllImport("user32.dll")] public static extern bool PostMessage(IntPtr h, uint m, IntPtr w, IntPtr l);
  [DllImport("user32.dll")] public static extern bool GetClientRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] public static extern bool PrintWindow(IntPtr h, IntPtr dc, uint flags);
  [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
  [DllImport("user32.dll")] public static extern bool SetProcessDPIAware();
  [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int w, int hh, uint flags);
}
'@
[void][Win]::SetProcessDPIAware()
$list = Join-Path (Split-Path $Exe) 'aprobados.txt'
$had = if (Test-Path $list) { @(Get-Content $list) } else { $null }
$proc = Start-Process $Exe -ArgumentList '--local' -PassThru
try {
  Start-Sleep -Seconds 3
  $udp = New-Object Net.Sockets.UdpClient; $udp.Client.ReceiveTimeout = 1500
  function Send-Raw($bytes) { [void]$udp.Send($bytes, $bytes.Length, '127.0.0.1', 28410) }
  function Ask($seq) {
    $m = New-Object IO.MemoryStream; $w = New-Object IO.BinaryWriter $m
    $w.Write([byte[]](67, 77, 2, 2)); $w.Write([int]777); $w.Write((New-Object byte[] 16)); $w.Write([uint32]$seq)
    Send-Raw $m.ToArray()
    $ep = New-Object Net.IPEndPoint([Net.IPAddress]::Any, 0); ($udp.Receive([ref]$ep))
  }
  Send-Raw ([byte[]](@(67, 77, 2, 5) + [BitConverter]::GetBytes([int]777) + [Text.Encoding]::UTF8.GetBytes('Celular de prueba')))
  "Antes de permitir: estado $((Ask 1)[4])"
  Start-Sleep -Milliseconds 700
  $proc.Refresh(); $h = $proc.MainWindowHandle
  $c = New-Object Win+RECT; [void][Win]::GetClientRect($h, [ref]$c)
  $scale = $c.R / 460
  if ($Shot) {
    $r = New-Object Win+RECT; [void][Win]::GetWindowRect($h, [ref]$r)
    $bmp = New-Object Drawing.Bitmap ($r.R - $r.L), ($r.B - $r.T)
    $g = [Drawing.Graphics]::FromImage($bmp); $dc = $g.GetHdc(); [void][Win]::PrintWindow($h, $dc, 2); $g.ReleaseHdc($dc)
    $bmp.Save($Shot); $g.Dispose(); $bmp.Dispose()
  }
  # El clic simulado solo cuenta si la ventana no esta tapada: se pone encima de todo.
  [void][Win]::SetWindowPos($h, [IntPtr](-1), 0, 0, 0, 0, 0x43)
  Start-Sleep -Milliseconds 500
  [void](Ask 2)
  $point = [IntPtr](([int](177 * $scale) -shl 16) -bor [int](132 * $scale))
  [void][Win]::PostMessage($h, 0x0201, [IntPtr]1, $point)
  [void][Win]::PostMessage($h, 0x0202, [IntPtr]0, $point)
  Start-Sleep -Milliseconds 600
  $after = Ask 3
  "Despues de Permitir: estado $($after[4]), jugador $($after[5])"
  "Guardado: $(@(Get-Content $list) -match '^777\|')"
}
finally {
  Stop-Process -Id $proc.Id -Force
  if ($had) { Set-Content $list $had } elseif (Test-Path $list) { Remove-Item $list }
}
