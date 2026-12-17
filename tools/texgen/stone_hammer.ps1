# The stone hammer's icon: its handle under its stone head, as the modular tools are drawn. And its bloodied twin, the
# blood only on the head.
# Usage: powershell -NoProfile -File tools/texgen/stone_hammer.ps1
Add-Type -AssemblyName System.Drawing
$item = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\item").Path
$clean = New-Object System.Drawing.Bitmap 16, 16
$bloody = New-Object System.Drawing.Bitmap 16, 16
foreach ($part in "handle_handle", "hammer_stone_head") {
  $b = New-Object System.Drawing.Bitmap "$item\module\$part.png"
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = $b.GetPixel($x, $y); if ($c.A -eq 0) { continue }
    $clean.SetPixel($x, $y, $c)
    $k = ($y * 7 + $x * 13) % 7
    if ($part -like "hammer*" -and $k -lt 3) { $c = [System.Drawing.ColorTranslator]::FromHtml($(if ($k % 2) { "#8E1A16" } else { "#5E1010" })) }
    $bloody.SetPixel($x, $y, $c)
  } }
}
$clean.Save("$item\stone_hammer.png"); $bloody.Save("$item\stone_hammer_bloody.png")
