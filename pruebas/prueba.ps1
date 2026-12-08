# Simula celulares y comprueba permisos, dos jugadores y mouse.
param([string]$Exe)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type -TypeDefinition @'
using System.Runtime.InteropServices;
public static class XI {
  [StructLayout(LayoutKind.Sequential)] public struct Pad { public ushort Buttons; public byte LT, RT; public short LX, LY, RX, RY; }
  [StructLayout(LayoutKind.Sequential)] public struct State { public uint Packet; public Pad Pad; }
  [DllImport("xinput1_4.dll")] public static extern uint XInputGetState(uint i, out State s);
  [StructLayout(LayoutKind.Sequential)] public struct Vibration { public ushort Left, Right; }
  [DllImport("xinput1_4.dll")] public static extern uint XInputSetState(uint i, ref Vibration v);
}
'@
function Read-Pads {
  0..3 | ForEach-Object {
    $s = New-Object XI+State
    if ([XI]::XInputGetState($_, [ref]$s) -eq 0) {
      [pscustomobject]@{ Slot = $_; Buttons = $s.Pad.Buttons; LT = $s.Pad.LT; LX = $s.Pad.LX; LY = $s.Pad.LY }
    }
  }
}
function New-Packet($type, $id, $ps, $buttons, $lt, $lx, $ly, $seq, $flags = 0) {
  $m = New-Object IO.MemoryStream; $w = New-Object IO.BinaryWriter $m
  $w.Write([byte[]](67, 77, 2, $type)); $w.Write([int]$id); $w.Write([uint16]0); $w.Write([byte]$ps); $w.Write([byte]$flags)
  $w.Write([uint16]$buttons); $w.Write([byte]$lt); $w.Write([byte]0)
  $w.Write([int16]$lx); $w.Write([int16]$ly); $w.Write([int16]0); $w.Write([int16]0); $w.Write([uint32]$seq)
  , $m.ToArray()
}
function New-Mouse($id, $dx, $seq) {
  $m = New-Object IO.MemoryStream; $w = New-Object IO.BinaryWriter $m
  $w.Write([byte[]](67, 77, 2, 4)); $w.Write([int]$id); $w.Write([uint16]0); $w.Write([byte]1); $w.Write([byte]0)
  $w.Write([int16]$dx); $w.Write([int16]0); $w.Write([uint32]$seq)
  , $m.ToArray()
}
function Send-Packet($udp, $bytes) {
  [void]$udp.Send($bytes, $bytes.Length, '127.0.0.1', 28410)
  $ep = New-Object Net.IPEndPoint([Net.IPAddress]::Any, 0)
  try { , $udp.Receive([ref]$ep) } catch { $null }
}
$list = Join-Path (Split-Path $Exe) 'aprobados.txt'
$had = if (Test-Path $list) { @(Get-Content $list) } else { $null }
Set-Content $list @('11|Prueba A', '22|Prueba B', '33|Prueba C')
$proc = Start-Process $Exe -ArgumentList '--local' -PassThru
try {
  Start-Sleep -Seconds 2
  $a = New-Object Net.Sockets.UdpClient; $b = New-Object Net.Sockets.UdpClient; $c = New-Object Net.Sockets.UdpClient
  foreach ($u in $a, $b, $c) { $u.Client.ReceiveTimeout = 1500 }
  "Busqueda: " + [Text.Encoding]::UTF8.GetString((Send-Packet $a ([byte[]](67,77,2,1))), 4, $env:COMPUTERNAME.Length)
  "Sin permiso -> estado $((Send-Packet $c (New-Packet 2 99 0 1 0 0 0 1))[4]) (3 = pendiente)"
  $r1 = Send-Packet $a (New-Packet 2 11 0 0 0 0 0 2)
  $r2 = Send-Packet $b (New-Packet 2 22 0 0 0 0 0 2)
  $r3 = Send-Packet $c (New-Packet 2 33 0 0 0 0 0 2)
  "A -> jugador $($r1[5]); B -> jugador $($r2[5]); tercero -> estado $($r3[4]) (2 = lleno)"
  Start-Sleep -Seconds 2
  "Controles en Windows: $(@(Read-Pads).Count)"
  3..20 | ForEach-Object {
    [void](Send-Packet $a (New-Packet 2 11 0 1 0 32767 0 $_))
    [void](Send-Packet $b (New-Packet 2 22 0 2 255 0 -32768 $_))
    Start-Sleep -Milliseconds 20
  }
  Read-Pads | Format-Table | Out-String
  Start-Sleep -Milliseconds 900
  "Sin senal:"; Read-Pads | Format-Table | Out-String
  # Aviso de reconocimiento: antes y despues de que un "juego" mande vibracion.
  $before = Send-Packet $a (New-Packet 2 11 0 0 0 0 0 21)
  $v = New-Object XI+Vibration; $v.Left = 40000; $v.Right = 40000
  foreach ($slot in 0..3) { [void][XI]::XInputSetState($slot, [ref]$v) }
  Start-Sleep -Milliseconds 300
  $after = Send-Packet $a (New-Packet 2 11 0 0 0 0 0 22)
  $v.Left = 0; $v.Right = 0; foreach ($slot in 0..3) { [void][XI]::XInputSetState($slot, [ref]$v) }
  "Aviso: juego respondio antes=$($before[8]) despues=$($after[8]); programa: $([Text.Encoding]::UTF8.GetString($after, 9, $after.Length - 9))"
  # Cambiar de control sin desconectar: mismo celular pasa a PlayStation y vuelve.
  $s1 = Send-Packet $a (New-Packet 2 11 1 0 0 0 0 25)
  Start-Sleep -Milliseconds 700
  $s2 = Send-Packet $a (New-Packet 2 11 0 0 0 0 0 26)
  Start-Sleep -Milliseconds 700
  "Cambio de control: PlayStation jugador $($s1[5]); Xbox jugador $($s2[5]); controles Xbox: $(@(Read-Pads).Count)"
  # Pausa automatica: un celular que se calla pulsa Start (0x10) hacia 1.5 s.
  [void](Send-Packet $a (New-Packet 2 11 0 0 0 0 0 30 1))
  $seen = $false
  1..60 | ForEach-Object { if (@(Read-Pads | Where-Object { $_.Buttons -band 0x10 }).Count) { $seen = $true }; Start-Sleep -Milliseconds 40 }
  "Pausa por silencio: $seen"
  # Interrupcion (llamada): pausa y conserva el sitio.
  [void](Send-Packet $a (New-Packet 2 11 0 0 0 0 0 31 1))
  $bye = New-Packet 3 11 0 0 0 0 0 32 3
  [void]$a.Send($bye, $bye.Length, '127.0.0.1', 28410)
  $seen = $false
  1..10 | ForEach-Object { if (@(Read-Pads | Where-Object { $_.Buttons -band 0x10 }).Count) { $seen = $true }; Start-Sleep -Milliseconds 20 }
  Start-Sleep -Milliseconds 400
  "Pausa por interrupcion: $seen; controles conectados: $(@(Read-Pads).Count)"
  $original = [Windows.Forms.Cursor]::Position
  # Desde el centro: pegado al borde el puntero no puede avanzar.
  [Windows.Forms.Cursor]::Position = New-Object Drawing.Point 400, 400
  $p0 = [Windows.Forms.Cursor]::Position
  [void](Send-Packet $c (New-Mouse 33 40 50)); Start-Sleep -Milliseconds 200
  "Mouse: x paso de $($p0.X) a $([Windows.Forms.Cursor]::Position.X)"
  [Windows.Forms.Cursor]::Position = $original
}
finally {
  Stop-Process -Id $proc.Id -Force
  if ($had) { Set-Content $list $had } else { Remove-Item $list }
}
