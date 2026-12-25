Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$random = New-Object System.Random 709066
function Hex([string]$h) { return [System.Drawing.ColorTranslator]::FromHtml($h) }
function Pick($colours, [double]$light) { return Hex $colours[[Math]::Min($colours.Count - 1, [Math]::Max(0, [int][Math]::Floor($light * $colours.Count)))] }

$lime = '#cfc7b4', '#dad3c2', '#e2dccd', '#e8e3d6', '#eeeae0'
$wood = '#3f2c1e', '#4d3726', '#5b422d', '#6a4e36'
$noise = New-Object 'double[,]' 16, 16
for ($i = 0; $i -lt 16; $i++) { for ($j = 0; $j -lt 16; $j++) { $noise[$i, $j] = $random.NextDouble() } }
function Lime($x, $y) {
  $sum = 0.0
  for ($dx = -1; $dx -le 2; $dx++) { for ($dy = 0; $dy -le 1; $dy++) { $sum += $noise[(($x + $dx + 16) % 16), (($y + $dy) % 16)] } }
  return Pick $lime (0.5 + ($sum / 8 - 0.5) * 2.4)
}
function Beam([int]$across, [int]$along, [bool]$far) {
  $grain = $noise[($across + 3), [int][Math]::Floor($along / 3)] * 0.5
  $edge = if (($across -eq 0) -ne $far) { 0.1 } else { 0.4 }
  return Pick $wood ($edge + $grain)
}
foreach ($kind in '', '_sides', '_ends', '_frame', '_corners') {
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
    $ex = [Math]::Min($x, 15 - $x); $ey = [Math]::Min($y, 15 - $y)
    $side = $ex -lt 2; $end = $ey -lt 2
    $c = Lime $x $y
    if ($kind -eq '_frame' -and $ex + $ey -in 7, 8 -and $ex -gt 1 -and $ey -gt 1) { $c = Beam ($ex + $ey - 7) $x $false }
    if ($kind -eq '_corners') { if ($side -and $end) { $c = Beam $ey $x $false } }
    elseif ($end -and $kind -in '_ends', '_frame') { $c = Beam $ey $x $false }
    elseif ($side -and $kind -in '_sides', '_frame') { $c = Beam $ex $y $false }
    $b.SetPixel($x, $y, $c)
  } }
  $b.Save("$tex\block\daub$kind.png")
}

$ornaments = [ordered]@{
  white = '#c2baa6', '########', '........', '#.#..#.#', '........', '++++++++'
  orange = '#c4692a', '########', '++++++++', '.++++++.', '..++++..', '...++...'
  magenta = '#a8428c', '########', '...++...', '..+--+..', '..+--+..', '...++...'
  light_blue = '#5f9fc4', '########', '........', '++....++', '.++..++.', '..++++..'
  yellow = '#d0a02c', '########', '+.+--+.+', '..----..', '.+.--.+.', '...++...'
  lime = '#84a832', '########', '...##...', '.+.##.+.', '.++##++.', '..+..+..'
  pink = '#cc7f92', '########', '........', '.++..++.', '.++++++.', '..++++..', '...++...'
  gray = '#5d5d5a', '########', '+++##+++', '########', '#++++++#', '########'
  light_gray = '#928f86', '########', '........', '+++..+++', '+++..+++'
  cyan = '#2f8583', '########', '#......#', '##....##', '.##..##.', '..####..', '...##...'
  purple = '#74459a', '########', '...++...', '..+##+..', '.+#--#+.', '..+##+..', '...++...'
  blue = '#34559e', '########', '........', '##.##.##', '##.##.##', '...##...', '++++++++'
  brown = '#6f4a2d', '########', '########', '+##++##+', '++####++', '+##++##+', '########'
  green = '#4f7436', '########', '+......+', '++.##.++', '.++##++.', '..+##+..', '+......+'
  red = '#a3302a', '########', '#..##..#', '.#.##.#.', '..####..', '.#.##.#.', '#..##..#'
  black = '#33312f', '########', '#.#..#.#', '.#.##.#.', '#.#..#.#', '########'
}
function Mix($a, $b, [double]$part) {
  return [System.Drawing.Color]::FromArgb([int]($a.R + ($b.R - $a.R) * $part), [int]($a.G + ($b.G - $a.G) * $part), [int]($a.B + ($b.B - $a.B) * $part))
}
$black = Hex '#1a120c'; $bright = Hex '#fff6e0'
foreach ($name in $ornaments.Keys) {
  $paint = Hex $ornaments[$name][0]; $rows = $ornaments[$name][1..($ornaments[$name].Count - 1)]; $deep = $rows.Count
  foreach ($kind in '', '_sides', '_ends', '_frame', '_corners') {
    $b = New-Object System.Drawing.Bitmap 16, 16
    for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
      $ex = [Math]::Min($x, 15 - $x); $ey = [Math]::Min($y, 15 - $y)
      $depth = 99; $along = 0
      if ($kind -eq '_sides' -or ($kind -eq '_frame' -and $ex -le $ey)) { $depth = $ex; $along = $y }
      elseif ($kind -in '_ends', '_frame') { $depth = $ey; $along = $x }
      elseif ($kind -eq '_corners') { if ($ex -ge $ey) { $depth = $ex; $along = $y } else { $depth = $ey; $along = $x } }
      $c = Lime $x $y
      if ($depth -lt $deep) {
        $grain = ($noise[$x, $y] - 0.5) * 0.16
        $mark = $rows[$depth][$along % 8]
        if ($mark -eq '#') { $c = Mix $paint $black (0.3 + $grain) }
        elseif ($mark -eq '+') { $c = Mix $paint $bright (0.1 + $grain) }
        elseif ($mark -eq '-') { $c = Mix $paint $bright (0.5 + $grain) }
      }
      $b.SetPixel($x, $y, $c)
    } }
    $b.Save("$tex\block\daub_$name$kind.png")
  }
}

$straw = '#7d6233', '#96773d', '#ad8c49', '#c2a157', '#d3b468', '#e0c47c'
$b = New-Object System.Drawing.Bitmap 16, 16
$tone = 0..15 | ForEach-Object { $random.NextDouble() }
$shift = 0..15 | ForEach-Object { $random.Next(0, 3) }
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
  $row = ($y + $shift[$x]) % 8
  $light = 0.86 - 0.06 * $row - 0.28 * $tone[$x] + 0.12 * ($noise[$x, $y] - 0.5)
  if ($row -eq 7) { $light -= 0.3 }
  $b.SetPixel($x, $y, (Pick $straw $light))
} }
$b.Save("$tex\block\thatch.png")

$b = New-Object System.Drawing.Bitmap 16, 16
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
  $light = 0.82 - 0.34 * $tone[$x] + 0.16 * ($noise[$x, $y] - 0.5)
  if ($x -in 0, 15) { $light -= 0.25 }
  $c = Pick $straw $light
  if ($y % 5 -eq 2) { $c = if (($x + $y) % 3 -eq 0) { Hex '#5b4526' } else { Hex '#7a5f35' } }
  $b.SetPixel($x, $y, $c)
} }
$b.Save("$tex\block\straw_bed.png")

$b = New-Object System.Drawing.Bitmap 16, 16
foreach ($stalk in @(0, 4), @(1, 2), @(2, 5), @(3, 1), @(4, 3), @(5, 0), @(6, 4)) {
  $lane = $stalk[0]; $trim = $stalk[1]
  for ($step = [int]($trim / 2); $step -lt 14 - $trim; $step++) {
    $spread = [Math]::Abs($step - 5) / 5.0
    $x = [int][Math]::Round(2 + $step * 0.85 + ($lane - 3) * 0.55 * (0.45 + $spread * 0.75))
    $y = [int][Math]::Round(13 - $step * 0.85 + ($lane - 3) * 0.55 * (0.45 + $spread * 0.75))
    if ($x -ge 0 -and $x -lt 16 -and $y -ge 0 -and $y -lt 16) { $b.SetPixel($x, $y, (Pick $straw (0.25 + 0.11 * (($lane * 3) % 7) + 0.02 * $step))) }
  }
}
foreach ($p in @(5, 8), @(6, 9), @(7, 10), @(5, 7), @(8, 10)) { $b.SetPixel($p[0], $p[1], (Hex '#5b4526')) }
$b.Save("$tex\item\straw_sheaf.png")
$sheet = New-Object System.Drawing.Bitmap 980, 170; $g = [System.Drawing.Graphics]::FromImage($sheet); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::Gray); $x = 5
foreach ($n in 'block\daub', 'block\daub_frame', 'block\daub_corners', 'block\thatch', 'item\straw_sheaf') { $i = [System.Drawing.Image]::FromFile("$tex\$n.png"); $g.DrawImage($i, $x, 5, 160, 160); $i.Dispose(); $x += 165 }
if ($args[0]) { $sheet.Save($args[0]) }
