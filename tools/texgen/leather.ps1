$s = $PSScriptRoot
. "$s\tint.ps1"
Add-Type -ReferencedAssemblies System.Drawing -Path "$s\WornGen.cs", "$s\WornPaint.cs"
$tex = (Resolve-Path "$s\..\..\src\main\resources\assets\iaf\textures").Path
$worn = "$s\out\entity\worn"; $items = "$s\out\item"
New-Item -ItemType Directory -Force $worn, $items | Out-Null
function Load($p) { $b = New-Object System.Drawing.Bitmap($p); $c = New-Object System.Drawing.Bitmap($b); $b.Dispose(); return $c }
function Split($name) {
  $t = Load "$worn\$name.png"
  $dye = [System.Drawing.Bitmap]::new($t.Width, $t.Height); $trim = [System.Drawing.Bitmap]::new($t.Width, $t.Height)
  $sum = 0.0; $n = 0
  for ($y = 0; $y -lt $t.Height; $y++) { for ($x = 0; $x -lt $t.Width; $x++) { $c = $t.GetPixel($x, $y); if ($c.A -lt 8) { continue }
    if ($c.GetBrightness() -lt 0.16 -or $c.GetBrightness() -gt 0.55) { $trim.SetPixel($x, $y, $c) } else { $sum += $c.R; $n++ } } }
  $k = if ($n -gt 0) { 210.0 / ($sum / $n) } else { 1 }
  for ($y = 0; $y -lt $t.Height; $y++) { for ($x = 0; $x -lt $t.Width; $x++) { $c = $t.GetPixel($x, $y); if ($c.A -lt 8 -or $trim.GetPixel($x, $y).A -gt 0) { continue }
    $v = [int][Math]::Min(255, $c.R * $k); $dye.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $v, $v, $v)) } }
  $dye.Save("$worn\${name}_dye.png"); $trim.Save("$worn\${name}_trim.png")
}
$cuir = HexTone "#5C3A24"
foreach ($piece in "vambraces", "greaves") {
  (Tint (Load "$tex\entity\worn\rusty_$piece.png") $cuir 0.9 -all 0.6).Save("$worn\cuir_bouilli_$piece.png")
  Split "cuir_bouilli_$piece"
  $look = Load "$worn\cuir_bouilli_$piece.png"
  [WornGen]::Soil($look, $false, 160).Save("$worn\cuir_bouilli_${piece}_dirt.png")
  [WornGen]::Soil($look, $true, 260).Save("$worn\cuir_bouilli_${piece}_blood.png")
  (Tint (Load "$tex\item\iron_$piece.png") $cuir 0.9 -all 0.6).Save("$items\cuir_bouilli_$piece.png")
}
(Tint (Load "$tex\item\wool_cotte.png") (HexTone "#B48A52") 0.95 -all 0.75).Save("$items\buff_coat.png")
$j = Tint (Load "$tex\item\wool_cotte.png") (HexTone "#5E4028") 0.9 -all 0.75
$edge = $j.GetPixel(4, 1)
for ($y = 4; $y -le 9; $y++) { for ($x = 0; $x -lt 16; $x++) {
  if ($x -lt 3 -or $x -gt 12) { $j.SetPixel($x, $y, [System.Drawing.Color]::Transparent) } elseif ($x -eq 3 -or $x -eq 12) { $j.SetPixel($x, $y, $edge) } } }
$j.Save("$items\leather_jerkin.png")
