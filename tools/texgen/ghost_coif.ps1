# The padded coif's empty-slot picture in gui/inventory/ghosts.png (cell 0,0, which showed a hat: the hat now goes in
# the helmet's place), in the colour of the other pictures: a close cap round the head with the face open.
Add-Type -AssemblyName System.Drawing
$path = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\gui\inventory\ghosts.png").Path
$src = [System.Drawing.Bitmap]::FromFile($path); $b = New-Object System.Drawing.Bitmap($src); $src.Dispose()
$col = $b.GetPixel(56, 8)
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 0, 0, 0)) } }
$rows = @(
  "................",
  "................",
  ".....######.....",
  "....########....",
  "...##########...",
  "...##########...",
  "..############..",
  "..###......###..",
  "..###......###..",
  "..###......###..",
  "..###......###..",
  "..####....####..",
  "...###....###...",
  "....##....##....",
  "................",
  "................")
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { if ($rows[$y][$x] -eq '#') { $b.SetPixel($x, $y, $col) } } }
$b.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
