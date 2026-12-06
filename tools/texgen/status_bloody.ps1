# Adds the "bloody clothes" status icon (cell 12 of gui/hud/status_icons.png, calm and alarm rows): a linen shirt
# with blood on it, on a background drawn from the same cell row's own noise (cell 6) so it matches the others.
Add-Type -AssemblyName System.Drawing
$path = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\gui\hud\status_icons.png").Path
$src = [System.Drawing.Bitmap]::FromFile($path)
$b = New-Object System.Drawing.Bitmap($src)
$src.Dispose()
$shirt = @(
  "................",
  "................",
  "................",
  "....oo....oo....",
  "...oaaoooobaao..",
  "..oaabbbbbbbaao.",
  "..oaxbbbbbbybao.",
  "...ooaabybbaoo..",
  ".....oabxyybo...",
  ".....oabbxbbo...",
  ".....oaybbbbo...",
  ".....oabbbxyo...",
  ".....oooooooo...",
  "................",
  "................",
  "................")
$cols = @{ 'o' = '#2A1F14'; 'a' = '#B9AE90'; 'b' = '#DDD2B4'; 'x' = '#6E1410'; 'y' = '#9A1E18' }
$rnd = New-Object System.Random 12
foreach ($row in 0, 1) {
  $x0 = 12 * 16; $y0 = $row * 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    if ($x -eq 0 -or $y -eq 0 -or $x -eq 15 -or $y -eq 15) { $c = $b.GetPixel(6 * 16, $y0) }
    else { $c = $b.GetPixel(6 * 16 + 1 + $rnd.Next(14), $y0 + 1 + $rnd.Next(2)) }  # the cell's own noise, top rows
    $ch = $shirt[$y][$x]
    if ($ch -ne '.') { $c = [System.Drawing.ColorTranslator]::FromHtml($cols[[string]$ch]) }
    $b.SetPixel($x0 + $x, $y0 + $y, $c)
  } }
}
$b.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
