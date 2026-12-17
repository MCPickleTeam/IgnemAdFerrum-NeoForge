# Straw sandals out of the leather shoes: the same shape cut down to a sole and straps, in the colours of the dried
# fibre. Item icon and the look on the body (with its dirt and blood).
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$clear = [System.Drawing.Color]::FromArgb(0, 0, 0, 0)

# the fibre's colours, dark to light
$fibre = New-Object System.Drawing.Bitmap "$tex\item\fiber_dried.png"
$seen = @{}
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $fibre.GetPixel($x, $y); if ($c.A -gt 128) { $seen[$c.ToArgb()] = $c } } }
$straw = @($seen.Values | Sort-Object { $_.GetBrightness() })
function Straw([double]$light) { return $straw[[Math]::Min($straw.Count - 1, [Math]::Max(0, [int]($light * ($straw.Count - 1))))] }

$rows = @{ 5 = "..######........"; 6 = "..#....#........"; 7 = "..#....##......."; 8 = "..#.....##.##..."
           9 = ".##......##.##.."; 10 = ".##############."; 11 = "..############.." }
$shoe = New-Object System.Drawing.Bitmap "$tex\item\leather_shoes.png"
$icon = New-Object System.Drawing.Bitmap 16, 16
foreach ($y in $rows.Keys) { for ($x = 0; $x -lt 16; $x++) {
  if ($rows[$y][$x] -ne '#') { continue }
  $light = if ($y -eq 11) { 0.1 + 0.15 * ($x % 2) } elseif ($y -eq 10) { 0.45 + 0.4 * ($x % 2) } else { 0.45 + 1.2 * $shoe.GetPixel($x, $y).GetBrightness() }
  $icon.SetPixel($x, $y, (Straw $light))
} }
$icon.Save("$tex\item\straw_sandals.png")

# on the leg: the band at the ankle, straps under it, the sole
foreach ($suffix in "", "_dirt", "_blood") {
  $look = New-Object System.Drawing.Bitmap "$tex\entity\worn\leather_shoes$suffix.png"
  $out = New-Object System.Drawing.Bitmap $look.Width, $look.Height
  for ($y = 0; $y -lt $look.Height; $y++) { for ($x = 0; $x -lt $look.Width; $x++) {
    $c = $look.GetPixel($x, $y)
    if ($c.A -eq 0 -or ($y -eq 30 -and $x % 2 -eq 1)) { continue }
    if ($suffix -eq "") { $c = Straw $(if ($y -eq 31 -or $y -lt 20) { 0.25 + 0.2 * (($x + $y) % 2) } else { 0.5 + 0.4 * (($x + $y) % 2) }) }
    $out.SetPixel($x, $y, $c)
  } }
  $out.Save("$tex\entity\worn\straw_sandals$suffix.png")
}
