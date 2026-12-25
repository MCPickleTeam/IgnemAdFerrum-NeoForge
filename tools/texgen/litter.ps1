param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\block").Path
$random = New-Object System.Random 4117
$straw = '#8a6d3a', '#a58546', '#bd9b52', '#d0b065', '#e2c880'
$shade = [System.Drawing.ColorTranslator]::FromHtml('#6b5229')
$b = New-Object System.Drawing.Bitmap 16, 16
function Stalks([int]$count) {
  for ($n = 0; $n -lt $count; $n++) {
    $turn = $random.NextDouble() * [Math]::PI; $x = $random.NextDouble() * 16; $y = $random.NextDouble() * 16; $tone = $random.Next(0, 5); $length = $random.Next(5, 11)
    for ($i = 0; $i -lt $length; $i++) {
      $px = ([int][Math]::Floor($x + [Math]::Cos($turn) * $i) + 32) % 16; $py = ([int][Math]::Floor($y + [Math]::Sin($turn) * $i) + 32) % 16
      $under = ($py + 1) % 16
      if ($b.GetPixel($px, $under).A -gt 0) { $b.SetPixel($px, $under, $shade) }
      $t = [Math]::Max(0, [Math]::Min(4, $tone + $(if ($i % 4 -eq 3) { -1 } else { 0 })))
      $b.SetPixel($px, $py, [System.Drawing.ColorTranslator]::FromHtml($straw[$t]))
    }
  }
}
Stalks 7; $b.Save("$dir\straw_litter_1.png")
Stalks 9; $b.Save("$dir\straw_litter_2.png")
Stalks 16; $b.Save("$dir\straw_litter_3.png")
for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { if ($b.GetPixel($x, $y).A -eq 0) { $b.SetPixel($x, $y, $shade) } } }
Stalks 24; $b.Save("$dir\straw_litter_4.png")
if ($sheet) {
  $s = New-Object System.Drawing.Bitmap 1060, 262; $g = [System.Drawing.Graphics]::FromImage($s); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::SaddleBrown)
  foreach ($n in 1..4) { $i = [System.Drawing.Image]::FromFile("$dir\straw_litter_$n.png"); foreach ($k in 0..3) { $g.DrawImage($i, (($n - 1) * 266 + ($k % 2) * 128), ([Math]::Floor($k / 2) * 128), 128, 128) }; $i.Dispose() }
  $s.Save($sheet)
}
