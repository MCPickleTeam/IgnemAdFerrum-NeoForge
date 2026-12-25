param([string]$sheet)
Add-Type -AssemblyName System.Drawing
. "$PSScriptRoot\stone.ps1"
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\block").Path
$stones = 'alabaster', 'red_slate', 'grey_granite', 'autumn_slate', 'limestone'
foreach ($id in $stones) {
  $raw = New-Object System.Drawing.Bitmap "$dir\${id}_bricks.png"; $stone = Get-Stone $raw
  foreach ($kind in 'sides', 'ends', 'frame') {
    $b = New-Object System.Drawing.Bitmap 16, 16
    for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
      $u = if ($kind -eq 'ends') { $y } else { $x }; $v = if ($kind -eq 'ends') { $x } else { $y }
      $eu = [Math]::Min($u, 15 - $u); $ev = [Math]::Min($v, 15 - $v); $in = $v % 8
      $k = if ($eu -lt 3) { if ($in -eq 7) { 0.64 } elseif ($in -eq 0) { 1.2 } else { 1.08 } }
        elseif ($eu -eq 3) { 0.68 }
        elseif ($eu -eq 4) { if ($u -lt 8) { 1.2 } else { 0.86 } }
        else { 1.0 }
      if ($kind -eq 'frame') { if ($ev -lt 2) { $k = if ($ev -eq 0) { 1.22 } else { 1.1 } } elseif ($ev -eq 2) { $k = 0.66 } }
      $c = $stone[$x, $y]
      $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int][Math]::Min(255, $c.R * $k), [int][Math]::Min(255, $c.G * $k), [int][Math]::Min(255, $c.B * $k)))
    } }
    $b.Save("$dir\${id}_column_$kind.png"); $b.Dispose()
  }
  $raw.Dispose()
}
if ($sheet) {
  $out = New-Object System.Drawing.Bitmap 1500, 400; $g = [System.Drawing.Graphics]::FromImage($out); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $n = 0
  foreach ($id in $stones) {
    $ox = $n * 300; $n++
    for ($j = 0; $j -lt 4; $j++) {
      foreach ($part in @(0, "${id}_column_sides"), @(96, "${id}_bricks_masonry_quoin"), @(192, "${id}_bricks")) { $f = [System.Drawing.Image]::FromFile("$dir\$($part[1]).png"); $g.DrawImage($f, ($ox + $part[0]), ($j * 96), 96, 96); $f.Dispose() }
    }
    $f = [System.Drawing.Image]::FromFile("$dir\${id}_column_frame.png")
    $g.DrawImage($f, (New-Object System.Drawing.Rectangle $ox, 0, 96, 48), (New-Object System.Drawing.Rectangle 0, 0, 16, 8), 'Pixel')
    $g.DrawImage($f, (New-Object System.Drawing.Rectangle $ox, 336, 96, 48), (New-Object System.Drawing.Rectangle 0, 8, 16, 8), 'Pixel'); $f.Dispose()
  }
  $out.Save($sheet)
}
