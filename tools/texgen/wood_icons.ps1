param([string]$sheet, [string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($name) {
  $s = $zip.GetEntry("assets/minecraft/textures/block/$name.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
function Own($name) { return New-Object System.Drawing.Bitmap "$tex\block\$name.png" }
function Shade($c, [double]$k) { return [System.Drawing.Color]::FromArgb(255, [int][Math]::Min(255.0, $c.R * $k), [int][Math]::Min(255.0, $c.G * $k), [int][Math]::Min(255.0, $c.B * $k)) }
$woods = [ordered]@{}
foreach ($w in 'oak','spruce','birch','jungle','acacia','dark_oak','mangrove','cherry','pale_oak') { $woods[$w] = @((Vanilla "${w}_planks"), (Vanilla "${w}_log"), (Vanilla "stripped_${w}_log"), (Vanilla "${w}_log_top")) }
foreach ($w in 'crimson','warped') { $woods[$w] = @((Vanilla "${w}_planks"), (Vanilla "${w}_stem"), (Vanilla "stripped_${w}_stem"), (Vanilla "${w}_stem_top")) }
foreach ($w in 'aspen','baobab','cedar','cypress','fir','larch','mahogany','mangrove','maple','pine','redwood','willow','olive','palm') {
  $id = if ($woods.Contains($w)) { "iaf_$w" } else { $w }
  $woods[$id] = @((Own "${w}_planks"), (Own "${w}_log_side"), (Own "stripped_${w}_log_side"), (Own "${w}_log_top"))
}
foreach ($id in $woods.Keys) {
  $board, $bark, $split, $cut = $woods[$id]
  $plank = New-Object System.Drawing.Bitmap 16, 16; $log = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
    $along = ($x + 15 - $y) / 2; $a = [int][Math]::Floor($along); $d = $x - 15 + $y
    if ($along -ge 1.5 -and $along -le 13.5 -and [Math]::Abs($d) -le 3) {
      $edge = $along -lt 2 -or $along -gt 13 -or [Math]::Abs($d) -eq 3
      $k = if ($d -ge 3 -or $along -lt 2) { 0.5 } elseif ($edge) { 0.72 } elseif ($d -eq -2) { 1.14 } elseif ($d -eq 2) { 0.8 } else { 1.0 }
      $plank.SetPixel($x, $y, (Shade $board.GetPixel($a, [Math]::Max(0, [Math]::Min(2, [int][Math]::Floor(($d + 3) / 2)))) $k))
    }
    if ($along -ge 1.5 -and $along -le 13.5 -and [Math]::Abs($d) -le 4) {
      if ($along -gt 11.5) { $c = $cut.GetPixel(6 + ($d + 4) % 4, 6 + $a % 3); $k = if ($along -gt 13 -or [Math]::Abs($d) -eq 4) { 0.62 } else { 1.05 } }
      elseif ($d -le 0) { $c = $split.GetPixel(8 + $d, $a); $k = if ($d -eq -4 -or $along -lt 2) { 0.66 } elseif ($d -eq -3) { 1.12 } else { 0.98 } }
      else { $c = $bark.GetPixel(4 + $d, $a); $k = if ($d -eq 4 -or $along -lt 2) { 0.5 } elseif ($d -eq 1) { 1.0 } else { 0.82 } }
      $log.SetPixel($x, $y, (Shade $c $k))
    }
  } }
  $plank.Save("$tex\item\${id}_plank.png"); $log.Save("$tex\item\${id}_firewood.png")
}
$stones = [ordered]@{}
foreach ($n in 'stone', 'deepslate', 'granite', 'andesite', 'diorite') { $stones[$n] = Vanilla $n }
foreach ($n in 'alabaster_block', 'limestone', 'grey_granite', 'autumn_slate', 'red_slate') { $stones[$n] = Own $n }
$zip.Dispose()
$lumps = @(@(6.6, 5.6, 5.0, 3.9, 1.0), @(3.4, 12.0, 3.0, 2.4, 0.82), @(11.4, 11.4, 3.7, 3.0, 1.12))
foreach ($id in $stones.Keys) {
  $rock = $stones[$id]; $all = @(); for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $all += $rock.GetPixel($x, $y) } }
  $tones = @($all | Sort-Object { $_.GetBrightness() }); $icon = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { foreach ($l in $lumps) {
    $u = ($x - $l[0]) / $l[2]; $v = ($y - $l[1]) / $l[3]; $r = $u * $u + $v * $v
    if ($r -gt 1) { continue }
    $grain = $rock.GetPixel($x, $y); $rank = 0.5 - 0.42 * ($u * 0.6 + $v) ; $tone = $tones[[int][Math]::Max(0.0, [Math]::Min(255.0, 255 * $rank))]
    $k = $l[4] * (1.02 - 0.3 * ($u * 0.5 + $v)); if ($r -gt 0.72) { $k *= $(if ($u + $v -gt 0) { 0.6 } else { 0.8 }) }
    $icon.SetPixel($x, $y, (Shade ([System.Drawing.Color]::FromArgb(255, [int](($tone.R + $grain.R) / 2), [int](($tone.G + $grain.G) / 2), [int](($tone.B + $grain.B) / 2))) $k))
  } } }
  $icon.Save("$tex\item\${id}_pebble.png")
}
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap 1330, 480; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::FromArgb(139, 139, 139)); $n = 0
  $names = @($stones.Keys | ForEach-Object { "${_}_pebble" }) + @('oak', 'birch', 'maple', 'dark_oak', 'cherry', 'crimson', 'cedar', 'olive', 'spruce', 'iaf_mangrove' | ForEach-Object { "${_}_plank" }) + @('oak', 'birch', 'maple', 'dark_oak', 'cherry', 'crimson', 'cedar', 'olive', 'spruce', 'iaf_mangrove' | ForEach-Object { "${_}_firewood" })
  foreach ($name in $names) { $i = [System.Drawing.Image]::FromFile("$tex\item\$name.png"); $g.DrawImage($i, [int](($n % 10) * 132 + 6), [int]([Math]::Floor($n / 10) * 160 + 12), 128, 128); $i.Dispose(); $n++ }
  $shot.Save($sheet)
}
