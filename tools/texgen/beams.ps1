param([string]$sheet, [string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\block").Path
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($name) {
  $s = $zip.GetEntry("assets/minecraft/textures/block/$name.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
function Shade($c, $k) { return [System.Drawing.Color]::FromArgb(255, [int][Math]::Min(255, $c.R * $k), [int][Math]::Min(255, $c.G * $k), [int][Math]::Min(255, $c.B * $k)) }
$woods = [ordered]@{}
foreach ($w in 'oak','spruce','birch','jungle','acacia','dark_oak','mangrove','cherry','pale_oak') { $woods[$w] = @((Vanilla "${w}_log"), (Vanilla "${w}_log_top")) }
foreach ($w in 'crimson','warped') { $woods[$w] = @((Vanilla "${w}_stem"), (Vanilla "${w}_stem_top")) }
foreach ($w in 'aspen','baobab','cedar','cypress','fir','larch','mahogany','mangrove','maple','pine','redwood','willow','olive','palm') {
  $id = if ($woods.Contains($w)) { "iaf_$w" } else { $w }
  $woods[$id] = @((New-Object System.Drawing.Bitmap "$dir\${w}_log_side.png"), (New-Object System.Drawing.Bitmap "$dir\${w}_log_top.png"))
}
$round = 0.6, 0.86, 1.02, 1.1, 1.1, 1.02, 0.86, 0.6
$rings = 5, 7, 8, 10
foreach ($id in $woods.Keys) {
  $bark = $woods[$id][0]; $cut = $woods[$id][1]
  $side = New-Object System.Drawing.Bitmap 16, 16; $end = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
    $side.SetPixel($x, $y, (Shade $bark.GetPixel($x, $y) $round[$x % 8]))
    $i = $x % 8; $j = $y % 8; $ex = [Math]::Min($i, 7 - $i); $ey = [Math]::Min($j, 7 - $j)
    $edge = [Math]::Min($ex, $ey)
    $c = if ($edge -eq 0 -or $ex + $ey -eq 2) { Shade $bark.GetPixel($x, $y) $(if ($ex + $ey -le 1) { 0.4 } else { 0.62 }) }
      elseif ($edge -eq 1) { Shade $cut.GetPixel(3 + $i, 3 + $j) 0.84 }
      elseif ($edge -eq 2) { Shade $cut.GetPixel($rings[$i - 2], $rings[$j - 2]) 1.06 }
      else { Shade $cut.GetPixel($rings[$i - 2], $rings[$j - 2]) 0.86 }
    $end.SetPixel($x, $y, $c)
  } }
  $side.Save("$dir\${id}_beam.png"); $end.Save("$dir\${id}_beam_top.png")
}
$zip.Dispose()
if ($sheet) {
  $s = New-Object System.Drawing.Bitmap (13 * 76), 320; $g = [System.Drawing.Graphics]::FromImage($s); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::Gray); $n = 0
  foreach ($id in $woods.Keys) {
    $x = ($n % 13) * 76 + 4; $y = [Math]::Floor($n / 13) * 160 + 4; $n++
    foreach ($part in "${id}_beam_top", "${id}_beam") { $i = [System.Drawing.Image]::FromFile("$dir\$part.png"); $g.DrawImage($i, [int]$x, [int]$y, 72, 72); $i.Dispose(); $y += 74 }
  }
  $s.Save($sheet)
}
