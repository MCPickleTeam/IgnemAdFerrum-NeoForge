param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$colors = [ordered]@{ '' = 'C4DAD6'; 'white_' = 'EDF1F1'; 'light_gray_' = 'A3A8A6'; 'gray_' = '5E666B'; 'black_' = '2A2A33'; 'brown_' = '86552F'; 'red_' = 'B02A28'; 'orange_' = 'E57C1C'; 'yellow_' = 'F2C530'
  'lime_' = '7DBE22'; 'green_' = '4F7A20'; 'cyan_' = '1C9496'; 'light_blue_' = '45ADDA'; 'blue_' = '3540A0'; 'purple_' = '7E30AE'; 'magenta_' = 'C04AB6'; 'pink_' = 'EE94B0' }
function Tone($c, $k, $a) { $w = [Math]::Max(0.0, $k - 1); $m = [Math]::Min(1.0, $k); return [System.Drawing.Color]::FromArgb($a, [int]($c.R * $m + (255 - $c.R) * $w), [int]($c.G * $m + (255 - $c.G) * $w), [int]($c.B * $m + (255 - $c.B) * $w)) }
$lead = [System.Drawing.Color]::FromArgb(255, 58, 60, 66); $shine = [System.Drawing.Color]::FromArgb(255, 92, 95, 102)
$shards = @('....11..........','...1121....22...','..11211...2232..','..12111..22322..','...111...23222..','....1.....222...','................','......33....11..','.22..3343..1121.','2232.33433.12111','23222.3333..111.','.2222..33....1..','..22............','......11........','.....1211.......','......111.......')
$edge = New-Object System.Drawing.Bitmap 16, 16
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { $edge.SetPixel($x, $y, $(if ($x -eq 8) { $shine } else { $lead })) } }
$edge.Save("$tex\block\leaded_glass_edge.png")
$dark = [System.Drawing.Color]::FromArgb(255, 40, 41, 47); $clear = [System.Drawing.Color]::Transparent
$frame = New-Object System.Drawing.Bitmap 16, 16; $rim = New-Object System.Drawing.Bitmap 16, 16; $leaf = New-Object System.Drawing.Bitmap 16, 16
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
  $frame.SetPixel($x, $y, $(if ($x -eq 0 -or $y -eq 0) { $shine } elseif ((($x * 7 + $y * 5) % 11) -eq 0) { $dark } else { $lead }))
  $near = [Math]::Min([Math]::Min($x, $y), [Math]::Min(15 - $x, 15 - $y))
  $tone = if ($near -gt 1) { $clear } elseif ($near -eq 0 -and ($x -eq 0 -or $y -eq 0)) { $shine } elseif ($near -eq 1) { $dark } else { $lead }
  $rim.SetPixel($x, $y, $tone); $leaf.SetPixel($x, $y, $(if ($x -in 12, 13 -and $y -in 7, 8, 9) { $shine } elseif ($x -eq 7 -or $x -eq 8) { if ($x -eq 7) { $lead } else { $dark } } else { $tone }))
} }
$frame.Save("$tex\block\leaded_glass_frame.png"); $rim.Save("$tex\block\leaded_glass_rim.png"); $leaf.Save("$tex\block\leaded_glass_casement_rim.png")
foreach ($name in $colors.Keys) {
  $c = [System.Drawing.ColorTranslator]::FromHtml('#' + $colors[$name])
  $pane = New-Object System.Drawing.Bitmap 16, 16; $bits = New-Object System.Drawing.Bitmap 16, 16
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) {
    $far = [Math]::Abs($x - 7.5) + [Math]::Abs($y - 7.5)
    $right = $x -gt 7; $low = $y -gt 7
    if ($far -eq 8 -or $far -eq 4) { $p = if (-not $low -and -not $right) { $shine } else { $lead } }
    elseif ($far -lt 4) { $p = Tone $c $(if ($far -lt 2 -and -not $low) { 1.5 } else { 1.25 }) 170 }
    elseif ($far -lt 8) { $p = Tone $c $(if ($right -eq $low) { 1.06 } else { 0.86 }) 175 }
    else { $p = Tone $c $(if ($right -eq $low) { 0.72 } else { 0.8 }) 180 }
    $pane.SetPixel($x, $y, $p)
    $mark = $shards[$y][$x]
    if ($mark -ne '.') {
      $k = switch ($mark) { '1' { 0.8 } '2' { 1.05 } '3' { 0.94 } '4' { 1.55 } }
      if ($x -gt 0 -and $y -gt 0 -and ($shards[$y - 1][$x] -eq '.' -or $shards[$y][$x - 1] -eq '.')) { $k += 0.2 }
      if ($x -eq 15 -or $y -eq 15 -or $shards[($y + 1)][$x] -eq '.' ) { $k -= 0.22 }
      $bits.SetPixel($x, $y, (Tone $c $k 235))
    }
  } }
  $pane.Save("$tex\block\${name}leaded_glass.png"); $bits.Save("$tex\item\${name}glass_mosaic.png")
}
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap 1170, 440; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::FromArgb(150, 185, 230)); $n = 0
  foreach ($name in $colors.Keys) {
    $px = ($n % 9) * 130 + 2; $py = [Math]::Floor($n / 9) * 220 + 2; $n++
    $w = [System.Drawing.Image]::FromFile("$tex\block\${name}leaded_glass.png"); $m = [System.Drawing.Image]::FromFile("$tex\item\${name}glass_mosaic.png")
    foreach ($i in 0, 1) { foreach ($j in 0, 1) { $g.DrawImage($w, [int]($px + 64 * $i), [int]($py + 64 * $j), 64, 64) } }
    $g.DrawImage($m, [int]($px + 24), [int]($py + 134), 80, 80); $w.Dispose(); $m.Dispose()
  }
  $shot.Save($sheet)
}
