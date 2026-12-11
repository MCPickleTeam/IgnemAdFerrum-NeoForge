# Rusty weapons recoloured from the vanilla iron ones: the iron gone dull and patched with rust, wood and wraps left
# as they are; each with its bloodied twin (blood on the blade), all as vanilla draws them; the spear's long in-hand
# sheet (point to the upper left, as polearms are held like the vanilla spear) set into the 36 px frame of the mod's long weapons.
# Usage: powershell -NoProfile -File tools/texgen/rusty_vanilla.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\item").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
function Mix($a, $b, $t) { [System.Drawing.Color]::FromArgb(255, [int]($a.R + ($b.R - $a.R) * $t), [int]($a.G + ($b.G - $a.G) * $t), [int]($a.B + ($b.B - $a.B) * $t)) }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($name) {
  $s = $zip.GetEntry("assets/minecraft/textures/item/$name.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}

# $blade: a scriptblock (x, y, size) telling whether a pixel lies on the bloodied part of the blade
function Rust($src, $out, $size, $ox, $oy, $mirror, $blade) {
  $plain = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $blood = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($sy = 0; $sy -lt $src.Height; $sy++) { for ($sx = 0; $sx -lt $src.Width; $sx++) {
    $c = $src.GetPixel($sx, $sy)
    if ($c.A -eq 0) { continue }
    $x = $ox + $(if ($mirror) { $src.Width - 1 - $sx } else { $sx }); $y = $oy + $sy
    $max = [Math]::Max($c.R, [Math]::Max($c.G, $c.B)); $min = [Math]::Min($c.R, [Math]::Min($c.G, $c.B))
    $sat = if ($max -eq 0) { 0 } else { ($max - $min) / $max }
    $l = $max / 255.0
    $n = $c
    $metal = $sat -lt 0.18
    if ($metal) {
      # dull iron by its lightness, darker than the vanilla's bright steel
      $n = if ($l -gt 0.85) { C "#B4AB9E" } elseif ($l -gt 0.65) { C "#8E857A" } elseif ($l -gt 0.4) { C "#6A6258" } else { C "#2E2824" }
      $r = Hash $x $y 7
      if ($l -gt 0.4 -and $r -gt 0.62) { $n = Mix $n (C "#8C4E28") 0.8 }       # rust patches
      elseif ($l -gt 0.4 -and $r -gt 0.5) { $n = Mix $n (C "#6E4A30") 0.5 }
    }
    $plain.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, $n.R, $n.G, $n.B))
    $b = $n
    if ($metal -and $l -gt 0.4 -and (& $blade $x $y $size) -and (Hash $x $y 23) -lt 0.55) {
      $b = if ((Hash $x $y 29) -lt 0.5) { C "#5E1010" } else { C "#8E1A16" }
    }
    $blood.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, $b.R, $b.G, $b.B))
  } }
  $plain.Save("$tex\$out.png", [System.Drawing.Imaging.ImageFormat]::Png)
  $blood.Save("$tex\${out}_bloody.png", [System.Drawing.Imaging.ImageFormat]::Png)
  "$out done"
}

# the axe: its head in the upper left, the outer half bloodied
Rust (Vanilla "iron_axe") "rusty_axe" 16 0 0 $false { param($x, $y, $s) ($x + $y) -lt 13 }
# the spear: its icon point in the upper right; its long in-hand sheet as vanilla draws it (point to the upper left)
Rust (Vanilla "iron_spear") "rusty_spear" 16 0 0 $false { param($x, $y, $s) ($x - $y) -gt 6 }
Rust (Vanilla "iron_spear_in_hand") "rusty_spear_large" 36 4 4 $false { param($x, $y, $s) ($x + $y) -lt 18 }
$zip.Dispose()
