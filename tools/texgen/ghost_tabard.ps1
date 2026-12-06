# Adds the surcoat (waffenrock) empty-slot picture to gui/inventory/ghosts.png (cell 80,32), in the colour of the
# other pictures: a long sleeveless surcoat with a belt.
Add-Type -AssemblyName System.Drawing
$path = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\gui\inventory\ghosts.png").Path
$src = [System.Drawing.Bitmap]::FromFile($path); $b = New-Object System.Drawing.Bitmap($src); $src.Dispose()
$col = $b.GetPixel(56, 8)                 # the shirt picture's colour
$dark = [System.Drawing.Color]::FromArgb($col.A, [int]($col.R * 0.75), [int]($col.G * 0.75), [int]($col.B * 0.75))
$rows = @(
  "................",
  ".....##..##.....",
  "....###..###....",
  "...##########...",
  "...##########...",
  "...##########...",
  "...##########...",
  "...==========...",
  "...##########...",
  "..############..",
  "..############..",
  "..############..",
  ".##############.",
  ".##############.",
  "................",
  "................")
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $ch = $rows[$y][$x]
  if ($ch -eq '#') { $b.SetPixel(80 + $x, 32 + $y, $col) } elseif ($ch -eq '=') { $b.SetPixel(80 + $x, 32 + $y, $dark) }
} }
$b.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
