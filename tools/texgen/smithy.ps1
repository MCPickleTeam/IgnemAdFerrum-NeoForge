Add-Type -AssemblyName System.Drawing
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
New-Item -ItemType Directory -Force "$root\block" | Out-Null
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Shade($c, $f) { [System.Drawing.Color]::FromArgb(255, [Math]::Max(0, [Math]::Min(255, [int]($c.R * $f))), [Math]::Max(0, [Math]::Min(255, [int]($c.G * $f))), [Math]::Max(0, [Math]::Min(255, [int]($c.B * $f)))) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
function New16() { return New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb) }

$glows = @(@(), @("#5A0E06", "#8E1E0A", "#B8340E"), @("#C2410E", "#E8701A", "#FFA22E"), @("#FFB040", "#FFE07A", "#FFF8D8"))
for ($g = 0; $g -le 3; $g++) {
  $b = New16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $lump = (Hash ([int]($x / 3)) ([int]($y / 3)) 5) -gt 0.25 -and (($x % 3) -ne 2 -or (Hash $x $y 9) -gt 0.5) -and (($y % 3) -ne 2 -or (Hash $x $y 11) -gt 0.5)
    if ($lump) {
      $c = if ((Hash $x $y 3) -gt 0.75) { C "#3A3634" } elseif ((Hash $x $y 4) -gt 0.4) { C "#242120" } else { C "#1A1817" }
      if ($g -gt 0 -and (Hash $x $y 7) -gt 0.82) { $c = C $glows[$g][0] }       # embers on the lumps
      if ($g -eq 0 -and (Hash $x $y 8) -gt 0.88) { $c = C "#8A8680" }            # ash
    } else {
      $c = if ($g -eq 0) { C "#121110" } else { C $glows[$g][[int][Math]::Floor((Hash $x $y 13) * 2.99)] }   # floor: [int] rounds past the end
    }
    $b.SetPixel($x, $y, $c)
  } }
  $b.Save("$root\block\forge_coals_$g.png", [System.Drawing.Imaging.ImageFormat]::Png)
}

$b = New16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = if (($y % 4) -eq 0) { C "#3A1410" } elseif (($y % 4) -eq 1) { C "#6A2A1E" } else { C "#55201A" }
  if ($x -le 1 -or $x -ge 14) { $c = if (($y % 3) -eq 0) { C "#3A2A1C" } else { C "#B8A07A" } }   # the ribs
  $b.SetPixel($x, $y, (Shade $c (1 + ((Hash $x $y 17) - 0.5) * 0.12)))
} }
$b.Save("$root\block\bellows_leather.png", [System.Drawing.Imaging.ImageFormat]::Png)

$b = New16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = C "#2C4A6E"
  if ((Hash $x $y 31) -gt 0.8) { $c = C "#3A5E86" }
  if ((($x + $y * 2) % 11) -eq 0 -and (Hash $x $y 33) -gt 0.4) { $c = C "#6E92B8" }
  $b.SetPixel($x, $y, (Shade $c (1 + ((Hash $x $y 35) - 0.5) * 0.08)))
} }
$b.Save("$root\block\tub_water.png", [System.Drawing.Imaging.ImageFormat]::Png)

"smithy textures done"
