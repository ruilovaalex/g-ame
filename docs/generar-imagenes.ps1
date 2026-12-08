# Dibuja las imagenes de la portada: banner e ilustraciones del control (mismas medidas que PadView.java).
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$out = Join-Path $PSScriptRoot 'img'
New-Item -ItemType Directory -Force $out | Out-Null

function Rgb($hex, $a = 255) { $c = [Drawing.ColorTranslator]::FromHtml($hex); [Drawing.Color]::FromArgb($a, $c.R, $c.G, $c.B) }
function Brush($color) { New-Object Drawing.SolidBrush $color }
function Pen($color, $w) { New-Object Drawing.Pen $color, $w }

function New-Round($x, $y, $w, $h, $r) {
  $p = New-Object Drawing.Drawing2D.GraphicsPath; $d = 2 * $r
  $p.AddArc($x, $y, $d, $d, 180, 90); $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
  $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90); $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
  $p.CloseFigure(); $p
}

function Write-Center($g, $text, $size, $color, $x, $y, $style = 'Bold') {
  $font = New-Object Drawing.Font 'Segoe UI', $size, ([Drawing.FontStyle]$style), ([Drawing.GraphicsUnit]::Pixel)
  $f = New-Object Drawing.StringFormat; $f.Alignment = 'Center'; $f.LineAlignment = 'Center'
  $g.DrawString($text, $font, (Brush $color), (New-Object Drawing.PointF $x, $y), $f)
}

function New-Canvas($w, $h) {
  $bmp = New-Object Drawing.Bitmap $w, $h
  $g = [Drawing.Graphics]::FromImage($bmp)
  $g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
  $bmp, $g
}

function Draw-Back($g, $w, $h, $top, $bottom, $accent) {
  $rect = New-Object Drawing.Rectangle 0, 0, $w, $h
  $fill = New-Object Drawing.Drawing2D.LinearGradientBrush $rect, (Rgb $top), (Rgb $bottom), 90
  $g.FillRectangle($fill, $rect)
  foreach ($k in 0..2) {
    $pts = New-Object Collections.Generic.List[Drawing.PointF]
    for ($x = 0; $x -le $w + 20; $x += 20) {
      $y = $h * 0.66 + $k * 0.05 * $h + [math]::Sin($x / ($h * 0.2) + $k * 2.3) * $h * (0.08 - 0.017 * $k)
      $pts.Add((New-Object Drawing.PointF $x, $y))
    }
    $pts.Add((New-Object Drawing.PointF $w, $h)); $pts.Add((New-Object Drawing.PointF 0, $h))
    $g.FillPolygon((Brush (Rgb $accent 26)), $pts.ToArray())
  }
}

function Draw-Button($g, $cx, $cy, $hw, $hh, $round, $label, $color, $u) {
  $x = $cx - $hw; $y = $cy - $hh
  if ($round) { $path = New-Object Drawing.Drawing2D.GraphicsPath; $path.AddEllipse($x, $y, 2 * $hw, 2 * $hh) }
  else { $path = New-Round $x $y (2 * $hw) (2 * $hh) (0.35 * $u) }
  $g.FillPath((Brush ([Drawing.Color]::FromArgb(28, 255, 255, 255))), $path)
  $g.DrawPath((Pen ([Drawing.Color]::FromArgb(90, 255, 255, 255)) (0.06 * $u)), $path)
  $size = if ($label.Length -gt 2) { 0.42 * $u } else { 0.64 * $u }
  Write-Center $g $label $size $color $cx $cy
}

function Draw-Pad($file, $ps, $top, $bottom, $accent) {
  $w = 1560; $h = 720; $u = 72.0
  $bmp, $g = New-Canvas $w $h
  Draw-Back $g $w $h $top $bottom $accent
  $acc = Rgb $accent; $white = Rgb '#f2f8ff'
  $green = Rgb '#5ec46a'; $red = Rgb '#e4575f'; $blue = Rgb '#5a8dee'; $yellow = Rgb '#f2c84b'; $pink = Rgb '#e58ac6'; $teal = Rgb '#4fc9b0'

  $upper = @((2.5 * $u), (5.5 * $u)); $lower = @((6.2 * $u), (7.9 * $u))
  $stickL = $upper; $dpad = $lower; $stickR = @(($w - 6.2 * $u), (7.9 * $u))
  if ($ps) { $stickL = $lower; $dpad = $upper }

  foreach ($s in @(, $stickL) + @(, $stickR)) {
    $r = 1.65 * $u
    $g.FillEllipse((Brush ([Drawing.Color]::FromArgb(28, 255, 255, 255))), $s[0] - $r, $s[1] - $r, 2 * $r, 2 * $r)
    $k = 0.48 * $r
    $g.FillEllipse((Brush $acc), $s[0] - $k, $s[1] - $k, 2 * $k, 2 * $k)
  }
  $r = 1.65 * $u; $t = 0.34 * $r; $arm = Brush ([Drawing.Color]::FromArgb(75, 255, 255, 255))
  $cross = New-Round ($dpad[0] - $t) ($dpad[1] - $r) (2 * $t) (2 * $r) ($t * 0.4)
  $cross.AddPath((New-Round ($dpad[0] - $r) ($dpad[1] - $t) (2 * $r) (2 * $t) ($t * 0.4)), $false)
  $cross.FillMode = 'Winding'
  $g.FillPath($arm, $cross)

  $fx = $w - 2.5 * $u; $fy = 5.5 * $u; $d = 1.25 * $u; $br = 0.72 * $u
  if ($ps) {
    Draw-Button $g $fx ($fy + $d) $br $br $true ([string][char]0x2715) $blue $u
    Draw-Button $g ($fx + $d) $fy $br $br $true ([string][char]0x25CB) $red $u
    Draw-Button $g ($fx - $d) $fy $br $br $true ([string][char]0x25A1) $pink $u
    Draw-Button $g $fx ($fy - $d) $br $br $true ([string][char]0x25B3) $teal $u
    $names = 'L2', 'L1', 'R2', 'R1', 'SHARE', 'PS', 'OPTIONS'
  } else {
    Draw-Button $g $fx ($fy + $d) $br $br $true 'A' $green $u
    Draw-Button $g ($fx + $d) $fy $br $br $true 'B' $red $u
    Draw-Button $g ($fx - $d) $fy $br $br $true 'X' $blue $u
    Draw-Button $g $fx ($fy - $d) $br $br $true 'Y' $yellow $u
    $names = 'LT', 'LB', 'RT', 'RB', 'BACK', ([string][char]0x25CE), 'START'
  }
  Draw-Button $g (1.9 * $u) $u (1.6 * $u) (0.7 * $u) $false $names[0] $white $u
  Draw-Button $g (1.9 * $u) (2.6 * $u) (1.6 * $u) (0.65 * $u) $false $names[1] $white $u
  Draw-Button $g ($w - 1.9 * $u) $u (1.6 * $u) (0.7 * $u) $false $names[2] $white $u
  Draw-Button $g ($w - 1.9 * $u) (2.6 * $u) (1.6 * $u) (0.65 * $u) $false $names[3] $white $u
  $cx = $w / 2
  Draw-Button $g ($cx - 2.4 * $u) (3.8 * $u) $u (0.55 * $u) $false $names[4] $white $u
  Draw-Button $g $cx (3.8 * $u) (0.7 * $u) (0.7 * $u) $true $names[5] $white $u
  Draw-Button $g ($cx + 2.4 * $u) (3.8 * $u) $u (0.55 * $u) $false $names[6] $white $u
  Draw-Button $g (5.6 * $u) (5.2 * $u) (0.6 * $u) (0.6 * $u) $true 'L3' $white $u
  Draw-Button $g ($w - 5.6 * $u) (5.2 * $u) (0.6 * $u) (0.6 * $u) $true 'R3' $white $u
  Draw-Button $g ($cx - 4.2 * $u) (2.4 * $u) (0.65 * $u) (0.65 * $u) $true 'C1' $acc $u
  Draw-Button $g ($cx - 2.5 * $u) (2.4 * $u) (0.65 * $u) (0.65 * $u) $true 'C2' $acc $u
  Draw-Button $g ($cx + 2.5 * $u) (0.8 * $u) (0.9 * $u) (0.5 * $u) $false 'REC' (Rgb '#ff4d5e') $u
  Draw-Button $g $cx (0.8 * $u) (1.1 * $u) (0.5 * $u) $false 'MENU' $white $u
  Write-Center $g 'Jugador 1' (0.45 * $u) (Rgb '#9fbbe6') $cx (1.55 * $u) 'Regular'
  $bmp.Save((Join-Path $out $file)); $g.Dispose(); $bmp.Dispose()
}

function Draw-Arcade($file, $top, $bottom, $accent) {
  $w = 1560; $h = 720; $u = 72.0
  $bmp, $g = New-Canvas $w $h
  Draw-Back $g $w $h $top $bottom $accent
  $acc = Rgb $accent; $white = Rgb '#f2f8ff'
  $green = Rgb '#5ec46a'; $red = Rgb '#e4575f'; $blue = Rgb '#5a8dee'; $yellow = Rgb '#f2c84b'

  $x = 3.9 * $u; $y = 6.6 * $u; $r = 2.3 * $u
  $g.FillEllipse((Brush ([Drawing.Color]::FromArgb(28, 255, 255, 255))), $x - $r, $y - $r, 2 * $r, 2 * $r)
  $g.DrawEllipse((Pen ([Drawing.Color]::FromArgb(90, 255, 255, 255)) (0.06 * $u)), $x - $r, $y - $r, 2 * $r, 2 * $r)
  $k = 0.46 * $r
  $g.FillEllipse((Brush $acc), $x - $k, $y - $k, 2 * $k, 2 * $k)
  $s = 0.13 * $r
  $g.FillEllipse((Brush ([Drawing.Color]::FromArgb(102, 255, 255, 255))), $x - 0.14 * $r - $s, $y - 0.16 * $r - $s, 2 * $s, 2 * $s)

  $upperText = 'X', 'Y', 'RB', 'LB'; $lowerText = 'A', 'B', 'RT', 'LT'
  $upperColor = $blue, $yellow, $white, $white; $lowerColor = $green, $red, $white, $white
  $drop = 0.5, 0, 0, 0.35
  foreach ($i in 0..3) {
    $bx = $w - 1.6 * $u - (3 - $i) * 2.55 * $u; $br = 1.15 * $u
    Draw-Button $g $bx ((5 + $drop[$i]) * $u) $br $br $true $upperText[$i] $upperColor[$i] $u
    Draw-Button $g $bx ((7.65 + $drop[$i]) * $u) $br $br $true $lowerText[$i] $lowerColor[$i] $u
  }
  $cx = $w / 2
  Draw-Button $g (1.9 * $u) $u (1.4 * $u) (0.65 * $u) $false 'BACK' $white $u
  Draw-Button $g (1.9 * $u) (2.6 * $u) (0.65 * $u) (0.65 * $u) $true ([string][char]0x25CE) $white $u
  Draw-Button $g ($w - 1.9 * $u) $u (1.4 * $u) (0.65 * $u) $false 'START' $white $u
  Draw-Button $g $cx (0.8 * $u) (1.1 * $u) (0.5 * $u) $false 'MENU' $white $u
  Write-Center $g 'Jugador 1' (0.45 * $u) (Rgb '#9fbbe6') $cx (1.55 * $u) 'Regular'
  $bmp.Save((Join-Path $out $file)); $g.Dispose(); $bmp.Dispose()
}

function Draw-Football($file, $top, $bottom, $accent) {
  $w = 1560; $h = 720; $u = 72.0
  $bmp, $g = New-Canvas $w $h
  Draw-Back $g $w $h $top $bottom $accent
  $acc = Rgb $accent; $white = Rgb '#f2f8ff'; $soft = Rgb '#9fbbe6'
  $green = Rgb '#5ec46a'; $red = Rgb '#e4575f'; $blue = Rgb '#5a8dee'; $yellow = Rgb '#f2c84b'
  $glass = Brush ([Drawing.Color]::FromArgb(28, 255, 255, 255))

  foreach ($s in @(@((3.5 * $u), (6.6 * $u), (2.1 * $u)), @(($w - 9.9 * $u), (6.0 * $u), (1.3 * $u)))) {
    $g.FillEllipse($glass, $s[0] - $s[2], $s[1] - $s[2], 2 * $s[2], 2 * $s[2])
    $k = 0.48 * $s[2]
    $g.FillEllipse((Brush $acc), $s[0] - $k, $s[1] - $k, 2 * $k, 2 * $k)
  }
  Write-Center $g 'REGATE' (0.36 * $u) $soft ($w - 9.9 * $u) (4.4 * $u)
  $x = 7.6 * $u; $y = 8.6 * $u; $r = 1.2 * $u; $t = 0.34 * $r
  $cross = New-Round ($x - $t) ($y - $r) (2 * $t) (2 * $r) ($t * 0.4)
  $cross.AddPath((New-Round ($x - $r) ($y - $t) (2 * $r) (2 * $t) ($t * 0.4)), $false)
  $cross.FillMode = 'Winding'
  $g.FillPath((Brush ([Drawing.Color]::FromArgb(75, 255, 255, 255))), $cross)

  $acute = [string][char]0x00F3
  foreach ($b in @(
      @(4.3, 7.9, 1.5, 'TIRO', 'entrada', $red), @(7.3, 8.1, 1.25, 'PASE', 'contener', $green),
      @(4.6, 4.9, 1.2, 'HUECO', 'portero', $yellow), @(1.7, 6.1, 1.2, 'CENTRO', 'barrida', $blue),
      @(1.4, 8.6, 1.25, 'CORRER', '', $white))) {
    $bx = $w - $b[0] * $u; $by = $b[1] * $u; $br = $b[2] * $u
    Draw-Button $g $bx $by $br $br $true ' ' $white $u
    $dy = if ($b[4]) { 0.2 * $u } else { 0 }
    Write-Center $g $b[3] (0.45 * $u) $b[5] $bx ($by - $dy)
    if ($b[4]) { Write-Center $g $b[4] (0.34 * $u) $soft $bx ($by + 0.32 * $u) 'Regular' }
  }
  Draw-Button $g (1.9 * $u) $u (1.6 * $u) (0.7 * $u) $false 'CUBRIR' $white $u
  Draw-Button $g (1.9 * $u) (2.6 * $u) (1.6 * $u) (0.65 * $u) $false 'CAMBIAR' $white $u
  Draw-Button $g ($w - 1.9 * $u) (2.6 * $u) (1.6 * $u) (0.65 * $u) $false 'EFECTO' $white $u
  Draw-Button $g ($w - 1.7 * $u) $u (1.3 * $u) (0.6 * $u) $false 'START' $white $u
  Draw-Button $g ($w - 4.8 * $u) $u (1.0 * $u) (0.55 * $u) $false 'BACK' $white $u
  $cx = $w / 2
  Draw-Button $g $cx (0.8 * $u) (1.1 * $u) (0.5 * $u) $false 'MENU' $white $u
  Write-Center $g 'Jugador 1' (0.45 * $u) $soft $cx (1.55 * $u) 'Regular'
  $bmp.Save((Join-Path $out $file)); $g.Dispose(); $bmp.Dispose()
}

$bmp, $g = New-Canvas 1600 560
Draw-Back $g 1600 560 '#0a2a6b' '#04102e' '#4fc3ff'
foreach ($i in 0..3) {
  $x = 560 + $i * 160
  $glyph = [string][char](0x25B3, 0x25CB, 0x2715, 0x25A1)[$i]
  $color = (Rgb '#4fc9b0'), (Rgb '#e4575f'), (Rgb '#5a8dee'), (Rgb '#e58ac6')
  Write-Center $g $glyph 46 $color[$i] $x 82
}
Write-Center $g 'G-AME' 190 (Rgb '#f2f8ff') 800 250
Write-Center $g 'Tu celular es el control de tu PC' 40 (Rgb '#4fc3ff') 800 392 'Regular'
Write-Center $g ('Xbox  ' + [char]0x00B7 + '  PlayStation  ' + [char]0x00B7 + '  Arcade  ' + [char]0x00B7 + '  Mouse y teclado  ' + [char]0x00B7 + '  2 jugadores') 28 (Rgb '#9fbbe6') 800 462 'Regular'
$g.InterpolationMode = 'HighQualityBicubic'
foreach ($item in @(@('modo_a', 130), @('modo_b', 1240))) {
  $halo = Brush ([Drawing.Color]::FromArgb(40, 255, 255, 255))
  $g.FillEllipse($halo, $item[1] - 5, 140, 240, 240)
  $img = [Drawing.Image]::FromFile((Join-Path $PSScriptRoot "iconos\$($item[0]).png"))
  $g.DrawImage($img, $item[1], 145, 230, 230); $img.Dispose()
}
$bmp.Save((Join-Path $out 'banner.png')); $g.Dispose(); $bmp.Dispose()

Draw-Pad 'control-xbox.png' $false '#0a2a6b' '#04102e' '#4fc3ff'
Draw-Pad 'control-playstation.png' $true '#05050f' '#141044' '#8b7bff'
Draw-Arcade 'control-arcade.png' '#0a2a6b' '#04102e' '#4fc3ff'
Draw-Football 'control-futbol.png' '#0a2a6b' '#04102e' '#4fc3ff'
"imagenes en $out"
