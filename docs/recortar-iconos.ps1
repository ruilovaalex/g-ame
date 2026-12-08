# Recorta la hoja de 9 iconos (3x3), quita el fondo blanco y genera los PNG de la app y la portada.
param([string]$Hoja = (Join-Path $PSScriptRoot 'iconos\hoja.png'))
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName PresentationCore, WindowsBase, System.Drawing
$root = Split-Path $PSScriptRoot
$docs = Join-Path $PSScriptRoot 'iconos'
$res = Join-Path $root 'app\res\drawable-nodpi'
New-Item -ItemType Directory -Force $docs, $res | Out-Null

# Acepta PNG o WEBP; la hoja queda guardada como PNG junto a los iconos.
$stream = [IO.File]::OpenRead((Resolve-Path $Hoja).Path)
$frame = [Windows.Media.Imaging.BitmapDecoder]::Create($stream, 'PreservePixelFormat', 'OnLoad').Frames[0]
$stream.Close()
$mem = New-Object IO.MemoryStream
$enc = New-Object Windows.Media.Imaging.PngBitmapEncoder
$enc.Frames.Add([Windows.Media.Imaging.BitmapFrame]::Create($frame))
$enc.Save($mem)
$sheet = New-Object Drawing.Bitmap $mem
$copy = Join-Path $docs 'hoja.png'
if ((Resolve-Path $Hoja).Path -ne $copy) { $sheet.Save($copy) }

Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Collections.Generic; using System.Drawing; using System.Drawing.Imaging; using System.Runtime.InteropServices;
public static class Cutter {
  public static Bitmap Cut(Bitmap sheet, int col, int row) {
    int w = sheet.Width / 3, h = sheet.Height / 3;
    var cell = new Bitmap(w, h, PixelFormat.Format32bppArgb);
    using (var g = Graphics.FromImage(cell)) g.DrawImage(sheet, new Rectangle(0, 0, w, h), new Rectangle(col * w, row * h, w, h), GraphicsUnit.Pixel);
    var data = cell.LockBits(new Rectangle(0, 0, w, h), ImageLockMode.ReadWrite, PixelFormat.Format32bppArgb);
    var p = new int[w * h]; Marshal.Copy(data.Scan0, p, 0, p.Length);
    // Zonas casi blancas grandes (el fondo y huecos como el del engranaje).
    var back = new bool[p.Length]; var seen = new bool[p.Length];
    for (int start = 0; start < p.Length; start++) {
      if (seen[start] || Min(p[start]) < 236) continue;
      var region = new List<int>(); var stack = new Stack<int>(); stack.Push(start); seen[start] = true;
      bool edge = false;
      while (stack.Count > 0) {
        int i = stack.Pop(); region.Add(i); int x = i % w, y = i / w;
        if (x == 0 || y == 0 || x == w - 1 || y == h - 1) edge = true;
        foreach (int n in Near(i, w, h)) if (!seen[n] && Min(p[n]) >= 236) { seen[n] = true; stack.Push(n); }
      }
      if (edge || region.Count > 600) foreach (int i in region) back[i] = true;
    }
    // Borde suave: los pixeles claros pegados al fondo se vuelven semitransparentes.
    var soft = (bool[])back.Clone();
    for (int pass = 0; pass < 3; pass++) {
      var next = (bool[])soft.Clone();
      for (int i = 0; i < p.Length; i++) {
        if (soft[i]) continue;
        foreach (int n in Near(i, w, h)) if (soft[n]) { next[i] = true; break; }
      }
      soft = next;
    }
    for (int i = 0; i < p.Length; i++) {
      if (back[i]) { p[i] = 0; continue; }
      if (!soft[i]) continue;
      int r = (p[i] >> 16) & 255, g = (p[i] >> 8) & 255, b = p[i] & 255;
      int a = Math.Min(255, (255 - Math.Min(r, Math.Min(g, b))) * 3 / 2);
      if (a <= 8) { p[i] = 0; continue; }
      p[i] = (a << 24) | (Un(r, a) << 16) | (Un(g, a) << 8) | Un(b, a);
    }
    Marshal.Copy(p, 0, data.Scan0, p.Length); cell.UnlockBits(data);
    // Recorta al contenido y centra en un cuadrado.
    int l = w, t = h, rr = 0, bb = 0;
    for (int i = 0; i < p.Length; i++) if (((uint)p[i] >> 24) > 40) { int x = i % w, y = i / w; l = Math.Min(l, x); t = Math.Min(t, y); rr = Math.Max(rr, x); bb = Math.Max(bb, y); }
    var box = new Rectangle(l, t, rr - l + 1, bb - t + 1);
    int side = (int)(Math.Max(box.Width, box.Height) * 1.06);
    var square = new Bitmap(side, side, PixelFormat.Format32bppArgb);
    using (var g = Graphics.FromImage(square)) g.DrawImage(cell, new Rectangle((side - box.Width) / 2, (side - box.Height) / 2, box.Width, box.Height), box, GraphicsUnit.Pixel);
    cell.Dispose();
    return square;
  }
  static int Min(int c) { return Math.Min((c >> 16) & 255, Math.Min((c >> 8) & 255, c & 255)); }
  static int Un(int c, int a) { return Math.Max(0, Math.Min(255, (c - (255 - a)) * 255 / a)); }
  static IEnumerable<int> Near(int i, int w, int h) {
    int x = i % w, y = i / w;
    if (x > 0) yield return i - 1; if (x < w - 1) yield return i + 1; if (y > 0) yield return i - w; if (y < h - 1) yield return i + w;
  }
}
'@

function Resize($img, $size) {
  $b = New-Object Drawing.Bitmap $size, $size
  $g = [Drawing.Graphics]::FromImage($b); $g.InterpolationMode = 'HighQualityBicubic'; $g.PixelOffsetMode = 'HighQuality'
  $g.DrawImage($img, 0, 0, $size, $size); $g.Dispose(); $b
}

# Orden de la hoja, de izquierda a derecha y de arriba abajo.
$names = 'app', 'modo_a', 'modo_b', 'mouse', 'ajustes', 'vibracion', 'combo', 'stick', 'jugadores'
for ($i = 0; $i -lt 9; $i++) {
  $cut = [Cutter]::Cut($sheet, ($i % 3), [math]::Floor($i / 3))
  $small = Resize $cut 192
  $small.Save((Join-Path $res "ic_$($names[$i]).png"))
  $small.Save((Join-Path $docs "$($names[$i]).png"))
  if ($i -eq 0) {
    # Icono de la app: el control sobre un cuadro redondeado claro, para que resalte en cualquier fondo.
    $icon = New-Object Drawing.Bitmap 432, 432
    $g = [Drawing.Graphics]::FromImage($icon); $g.SmoothingMode = 'AntiAlias'; $g.InterpolationMode = 'HighQualityBicubic'
    $path = New-Object Drawing.Drawing2D.GraphicsPath
    $path.AddArc(8, 8, 190, 190, 180, 90); $path.AddArc(234, 8, 190, 190, 270, 90)
    $path.AddArc(234, 234, 190, 190, 0, 90); $path.AddArc(8, 234, 190, 190, 90, 90); $path.CloseFigure()
    $fill = New-Object Drawing.Drawing2D.LinearGradientBrush (New-Object Drawing.Rectangle 0, 0, 432, 432), ([Drawing.Color]::FromArgb(238, 244, 255)), ([Drawing.Color]::FromArgb(79, 195, 255)), 90
    $g.FillPath($fill, $path); $g.DrawImage($cut, 40, 44, 352, 352); $g.Dispose()
    $icon.Save((Join-Path $res 'ic_launcher.png'))
    $icon.Save((Join-Path $docs 'launcher.png'))
  }
  $cut.Dispose(); $small.Dispose()
}
$sheet.Dispose()
"9 iconos listos"
