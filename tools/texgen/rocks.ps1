param([string]$sheet, [string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$stones = [ordered]@{}
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
foreach ($n in 'stone', 'deepslate', 'granite', 'andesite', 'diorite') {
  $s = $zip.GetEntry("assets/minecraft/textures/block/$n.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close(); $stones[$n] = New-Object System.Drawing.Bitmap($ms)
}
$zip.Dispose()
foreach ($n in 'alabaster_block', 'limestone', 'grey_granite', 'autumn_slate', 'red_slate') { $stones[$n] = New-Object System.Drawing.Bitmap "$tex\block\$n.png" }
$faces = @(
  @(1.2, 0.6, 8.2, 3.2, 3.4, 8.4, 1.6, 10.2, 5.2, 5.0, 8.4),
  @(1.36, 8.4, 1.6, 12.8, 3.6, 10.2, 5.2),
  @(1.0, 10.2, 5.2, 12.8, 3.6, 15.4, 8.2, 12.2, 10.0, 9.6, 9.0),
  @(0.9, 5.0, 8.4, 10.2, 5.2, 9.6, 9.0, 8.4, 14.2, 5.8, 14.2),
  @(0.74, 0.6, 8.2, 5.0, 8.4, 5.8, 14.2, 2.0, 13.2),
  @(0.6, 9.6, 9.0, 12.2, 10.0, 15.4, 8.2, 14.6, 12.6, 12.0, 14.2, 8.4, 14.2))
function Face([double]$x, [double]$y) {
  for ($f = 0; $f -lt $faces.Count; $f++) {
    $p = $faces[$f]; $n = ($p.Count - 1) / 2; $in = $false; $j = $n - 1
    for ($i = 0; $i -lt $n; $i++) {
      $xi = $p[1 + 2 * $i]; $yi = $p[2 + 2 * $i]; $xj = $p[1 + 2 * $j]; $yj = $p[2 + 2 * $j]
      if (($yi -gt $y) -ne ($yj -gt $y) -and $x -lt ($xj - $xi) * ($y - $yi) / ($yj - $yi) + $xi) { $in = -not $in }
      $j = $i
    }
    if ($in) { return $f }
  }
  return -1
}
$map = New-Object 'int[,]' 18, 18
for ($x = 0; $x -lt 18; $x++) { for ($y = 0; $y -lt 18; $y++) { $map[$x, $y] = Face ($x - 0.5) ($y - 0.5) } }
foreach ($id in $stones.Keys) {
  $rock = $stones[$id]; $r = 0; $g = 0; $b = 0
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $c = $rock.GetPixel($x, $y); $r += $c.R; $g += $c.G; $b += $c.B } }
  $icon = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
    $f = $map[($x + 1), ($y + 1)]; if ($f -lt 0) { continue }
    $right = $map[($x + 2), ($y + 1)]; $below = $map[($x + 1), ($y + 2)]; $left = $map[$x, ($y + 1)]; $above = $map[($x + 1), $y]
    $k = $faces[$f][0]
    if ($right -lt 0 -or $below -lt 0) { $k *= 0.62 } elseif ($left -lt 0 -or $above -lt 0) { $k *= 0.84 }
    elseif ($faces[$below][0] -lt $faces[$f][0] -or $faces[$right][0] -lt $faces[$f][0]) { $k *= 1.12 }
    $grain = $rock.GetPixel($x, $y); $c = @()
    foreach ($pair in @(@($r, $grain.R), @($g, $grain.G), @($b, $grain.B))) { $c += [int][Math]::Max(0.0, [Math]::Min(255.0, ($pair[0] / 256 + 0.6 * ($pair[1] - $pair[0] / 256)) * $k * 0.95)) }
    $icon.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2]))
  } }
  $icon.Save("$tex\item\$($id -replace '_block', '')_rock.png")
}
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap 1330, 300; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::FromArgb(139, 139, 139)); $n = 0
  foreach ($id in $stones.Keys) { foreach ($row in 0, 1) { $name = if ($row) { "${id}_pebble" } else { "$($id -replace '_block', '')_rock" }; $i = [System.Drawing.Image]::FromFile("$tex\item\$name.png"); $g.DrawImage($i, [int]($n * 132 + 6), [int]($row * 146 + 8), 128, 128); $i.Dispose() }; $n++ }
  $shot.Save($sheet)
}
