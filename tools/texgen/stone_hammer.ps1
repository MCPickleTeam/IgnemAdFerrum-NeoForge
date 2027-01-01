Add-Type -AssemblyName System.Drawing
$item = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures\item").Path
$clean = New-Object System.Drawing.Bitmap 16, 16
foreach ($part in "handle_handle", "hammer_stone_head") {
  $b = New-Object System.Drawing.Bitmap "$item\module\$part.png"
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = $b.GetPixel($x, $y); if ($c.A -eq 0) { continue }
    $clean.SetPixel($x, $y, $c)
  } }
}
$clean.Save("$item\stone_hammer.png")
