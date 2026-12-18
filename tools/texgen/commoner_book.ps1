Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$fibre = New-Object System.Drawing.Bitmap "$tex\item\fiber_dried.png"
$seen = @{}
for ($y = 0; $y -lt $fibre.Height; $y++) { for ($x = 0; $x -lt $fibre.Width; $x++) { $c = $fibre.GetPixel($x, $y); if ($c.A -gt 128) { $seen[$c.ToArgb()] = $c } } }
$straw = @($seen.Values | Sort-Object { $_.GetBrightness() })
$book = New-Object System.Drawing.Bitmap "$tex\item\lore_book.png"
$cover = @()
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $book.GetPixel($x, $y); if ($c.A -gt 128 -and $c.GetSaturation() -gt 0.25) { $cover += $c.GetBrightness() } } }
$low = ($cover | Measure-Object -Minimum).Minimum
$high = ($cover | Measure-Object -Maximum).Maximum
$out = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $c = $book.GetPixel($x, $y)
  if ($c.A -gt 128 -and $c.GetSaturation() -gt 0.25) {
    $t = if ($high -gt $low) { ($c.GetBrightness() - $low) / ($high - $low) } else { 0.5 }
    $i = [Math]::Floor(0.15 * ($straw.Count - 1) + $t * 0.7 * ($straw.Count - 1))
    $out.SetPixel($x, $y, $straw[[Math]::Min($straw.Count - 1, [Math]::Max(0, $i))])
  } else { $out.SetPixel($x, $y, $c) }
} }
$out.Save("$tex\item\commoner_survival.png")
