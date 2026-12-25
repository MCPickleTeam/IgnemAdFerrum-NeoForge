param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$fibre = New-Object System.Drawing.Bitmap "$tex\item\dried_fiber.png"
$seen = @{}
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $fibre.GetPixel($x, $y); if ($c.A -gt 128) { $seen[$c.ToArgb()] = $c } } }
$straw = @($seen.Values | Sort-Object { $_.GetBrightness() })
$round = 0.72, 0.92, 1.0, 1.0, 1.0, 1.0, 0.92, 0.72
$rope = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $row = $y % 2; $twist = ($x + 3 * [Math]::Floor($y / 2) + $row) % 4
  $light = if ($twist -eq 0) { 0.3 } elseif ($twist -eq 1) { 0.55 } else { 0.68 }
  $c = $straw[[int]($light * ($straw.Count - 1))]; $k = $round[$x % 8] * $(if ($row) { 0.66 } else { 0.86 })
  $rope.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int]($c.R * $k), [int]($c.G * $k), [int]($c.B * $k)))
} }
$rope.Save("$tex\block\beam_rope.png")
if ($sheet) {
  $shot = New-Object System.Drawing.Bitmap 640, 330; $g = [System.Drawing.Graphics]::FromImage($shot); $g.InterpolationMode = 'NearestNeighbor'; $g.PixelOffsetMode = 'Half'; $g.Clear([System.Drawing.Color]::Gray); $n = 0
  foreach ($wood in 'oak', 'birch', 'maple', 'dark_oak') {
    $side = [System.Drawing.Image]::FromFile("$tex\block\${wood}_beam.png")
    for ($i = 0; $i -lt 2; $i++) { $g.DrawImage($side, $n, 160 * $i + 4, 160, 160) }
    $g.DrawImage($rope, (New-Object System.Drawing.Rectangle ($n - 3), 54, 166, 60), (New-Object System.Drawing.Rectangle 0, 0, 16, 6), [System.Drawing.GraphicsUnit]::Pixel); $n += 160
  }
  $shot.Save($sheet)
}
