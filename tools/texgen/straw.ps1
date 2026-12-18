Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path

$fibre = New-Object System.Drawing.Bitmap "$tex\item\dried_fiber.png"
$seen = @{}
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $fibre.GetPixel($x, $y); if ($c.A -gt 128) { $seen[$c.ToArgb()] = $c } } }
$straw = @($seen.Values | Sort-Object { $_.GetBrightness() })
function Straw([double]$light) { return $straw[[Math]::Min($straw.Count - 1, [Math]::Max(0, [int]($light * ($straw.Count - 1))))] }

$pouch = New-Object System.Drawing.Bitmap "$tex\item\belt_pouch.png"
$out = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = $pouch.GetPixel($x, $y)
  if ($c.A -eq 0) { continue }
  $weave = if ((($x + $y) % 2) -eq 0) { 0.12 } else { -0.08 }
  $out.SetPixel($x, $y, (Straw (0.1 + 1.6 * $c.GetBrightness() + $weave)))
} }
$out.Save("$tex\item\straw_pouch.png")

$cloth = New-Object System.Drawing.Bitmap 16, 16
for ($y = 3; $y -le 12; $y++) { for ($x = 3; $x -le 12; $x++) {
  $edge = $x -eq 3 -or $x -eq 12 -or $y -eq 3 -or $y -eq 12
  $over = ((([int][Math]::Floor($x / 2)) + ([int][Math]::Floor($y / 2))) % 2) -eq 0
  $light = if ($edge) { 0.15 } elseif ($over) { 0.85 - 0.1 * ($y % 2) } else { 0.45 - 0.1 * ($x % 2) }
  $cloth.SetPixel($x, $y, (Straw $light))
} }
$cloth.Save("$tex\item\straw_cloth.png")
