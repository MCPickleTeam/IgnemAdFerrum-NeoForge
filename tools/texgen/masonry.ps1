param([string]$sheet, [string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
. "$PSScriptRoot\stone.ps1"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\block").Path
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
$raw = [ordered]@{}
foreach ($n in 'bricks','stone_bricks','mossy_stone_bricks','cracked_stone_bricks','mud_bricks','deepslate_bricks','cracked_deepslate_bricks','tuff_bricks','nether_bricks','cracked_nether_bricks','red_nether_bricks','end_stone_bricks','quartz_bricks','prismarine_bricks','polished_blackstone_bricks','cracked_polished_blackstone_bricks','resin_bricks') {
  $s = $zip.GetEntry("assets/minecraft/textures/block/$n.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close(); $raw[$n] = New-Object System.Drawing.Bitmap $ms
}
$zip.Dispose()
Get-ChildItem $dir -Filter '*_bricks*.png' | Where-Object { $_.BaseName -match '_bricks(_mossy|_cracked)?$' -and $_.BaseName -notmatch '_masonry' } | ForEach-Object { $raw[$_.BaseName] = New-Object System.Drawing.Bitmap $_.FullName }
$tooth = 1.18, 1.1, 0.58, 0.66
foreach ($n in $raw.Keys) {
  $b = $raw[$n]; $px = New-Object 'System.Drawing.Color[,]' 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $c = $b.GetPixel($x, $y); $px[$x, $y] = $c } }
  $stone = Get-Stone $b
  foreach ($kind in 'cornice', 'belt', 'quoin', 'motif', 'split') {
    $o = New-Object System.Drawing.Bitmap 16, 16
    for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
      $c = $px[$x, $y]; $k = 1.0; $s = $stone[$x, $y]
      switch ($kind) {
        'cornice' { if ($y -lt 2) { $c = $s; $k = 1.22 - 0.08 * $y } elseif ($y -eq 2) { $c = $s; $k = 0.62 } elseif ($y -lt 6) { $c = $s; $k = $tooth[$x % 4] } elseif ($y -eq 6) { $c = $s; $k = 0.66 } }
        'belt' { if ($y -eq 9 -or $y -eq 14) { $c = $s; $k = 1.18 } elseif ($y -in 10, 11, 12, 13) { $c = $s; $k = $tooth[($x + 2 * [int]($y -gt 11)) % 4] } elseif ($y -eq 15) { $c = $s; $k = 0.66 } }
        'quoin' { $e = [Math]::Min($x, 15 - $x); $w = if ($y -lt 8) { 6 } else { 4 }; $in = $y % 8; if ($e -lt $w) { $c = $s; $k = if ($in -eq 7) { 0.64 } elseif ($in -eq 0) { 1.2 } elseif ($e -eq $w - 1) { 0.85 } else { 1.08 } } elseif ($e -eq $w) { $k = 0.62 } }
        default {
          $u = if ($kind -eq 'split') { ($x + 8) % 16 } else { $x }
          $r = [Math]::Abs($u - 7.5) + [Math]::Abs($y - 7.5)
          if ($r -le 7) { $c = $s; $k = if ($r -gt 6) { 1.22 } elseif ($r -gt 5) { 0.6 } elseif ($r -gt 2) { 0.98 } elseif ($r -gt 1) { 1.25 } else { 0.62 } } elseif ($r -le 8) { $k = 0.7 }
        }
      }
      $o.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int][Math]::Min(255, $c.R * $k), [int][Math]::Min(255, $c.G * $k), [int][Math]::Min(255, $c.B * $k)))
    } }
    $o.Save("$dir\${n}_masonry_$kind.png"); $o.Dispose()
  }
}
if ($sheet) {
  $t = New-Object System.Drawing.Bitmap 1120, 840; $g = [System.Drawing.Graphics]::FromImage($t); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $n = 0
  foreach ($id in 'bricks', 'stone_bricks', 'mud_bricks', 'quartz_bricks', 'limestone_bricks', 'autumn_slate_bricks') {
    $ox = ($n % 3) * 370; $oy = [Math]::Floor($n / 3) * 420; $n++; $tile = 48
    for ($i = 0; $i -lt 7; $i++) { for ($j = 0; $j -lt 7; $j++) { for ($q = 0; $q -lt 4; $q++) {
      $far = $q % 2; $low = [Math]::Floor($q / 2)
      $p = if ($j -eq 6 -and -not $low) { 'cornice' } elseif ($j -lt 6 -and $low -and $j % 3 -eq 0) { 'belt' } elseif (($far -and $i -eq 6) -or (-not $far -and $i -eq 0)) { 'quoin' } elseif ($j -lt 6 -and $j % 3 -eq 1 -and $i -eq 3) { 'motif' } else { '' }
      $img = if ($p) { [System.Drawing.Image]::FromFile("$dir\${id}_masonry_$p.png") } else { $raw[$id] }
      $g.DrawImage($img, (New-Object System.Drawing.Rectangle ($ox + $i * $tile + $far * 24), ($oy + (6 - $j) * $tile + $low * 24), 24, 24), (New-Object System.Drawing.Rectangle ($far * 8), ($low * 8), 8, 8), [System.Drawing.GraphicsUnit]::Pixel)
      if ($p) { $img.Dispose() }
    } } }
  }
  $t.Save($sheet)
}
