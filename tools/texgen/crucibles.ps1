# Crucibles (smithing/Crucibles), in the manner of TerraFirmaCraft's: a wide, low pot of fire clay, its walls drawn in
# a little towards the foot, a thick rim, sooty within; the cast iron one the same in dark iron; the cementation one
# of fire clay with a clay lid on (its charge stews shut). A second model of each shows the charge inside. Textures
# recoloured from vanilla's (the clay block, the anvil, gravel); models built from boxes here.
# Usage: powershell -NoProfile -File tools/texgen/crucibles.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$assets = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($path) {
  $s = $zip.GetEntry("assets/minecraft/textures/$path.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
# a vanilla texture in a palette of four by lightness (its own range), shading and grain kept
function Tone($src, $palette, $out) {
  $min = 1.0; $max = 0.0
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $l = Lum $src.GetPixel($x, $y); if ($l -lt $min) { $min = $l }; if ($l -gt $max) { $max = $l } } }
  $b = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $t = ((Lum $src.GetPixel($x, $y)) - $min) / [Math]::Max(0.01, $max - $min)
    $b.SetPixel($x, $y, (C $palette[[Math]::Min(3, [int]($t * 4))]))
  } }
  $b.Save("$assets\textures\item\$out.png", [System.Drawing.Imaging.ImageFormat]::Png)
}
$clay = Vanilla "block/clay"
Tone $clay @("#9E9384", "#B3A896", "#C6BCA9", "#D6CDBB") "crucible_fireclay"          # pale fire clay
Tone $clay @("#2A2622", "#38322C", "#463E36", "#544A40") "crucible_soot"              # sooty inside
Tone (Vanilla "block/anvil") @("#1E1C1B", "#2C2928", "#3A3634", "#4A4542") "crucible_cast_iron"
Tone (Vanilla "block/gravel") @("#2E2A28", "#45403C", "#5E5852", "#7A736A") "crucible_charge"   # lumps of the charge
$zip.Dispose()

function F($t) { return "{`"texture`": `"#$t`"}" }
function Box($from, $to, $faces) { return "{ `"from`": [$from], `"to`": [$to], `"faces`": { $faces } }" }
function Six($t) { return "`"north`": $(F $t), `"south`": $(F $t), `"east`": $(F $t), `"west`": $(F $t), `"up`": $(F $t), `"down`": $(F $t)" }
function Sides($t) { return "`"north`": $(F $t), `"south`": $(F $t), `"east`": $(F $t), `"west`": $(F $t)" }

# the pot: foot, walls in two tiers (narrower below), a thick rim; inside, a sooty floor
$pot = @(
  (Box "4.5, 0, 4.5" "11.5, 1, 11.5" (Six "wall")),
  (Box "4, 1, 4" "12, 5, 5" (Sides "wall") + ""), (Box "4, 1, 11" "12, 5, 12" (Sides "wall")),
  (Box "4, 1, 5" "5, 5, 11" (Sides "wall")), (Box "11, 1, 5" "12, 5, 11" (Sides "wall")),
  (Box "3.5, 5, 3.5" "12.5, 8, 4.5" (Sides "wall")), (Box "3.5, 5, 11.5" "12.5, 8, 12.5" (Sides "wall")),
  (Box "3.5, 5, 4.5" "4.5, 8, 11.5" (Sides "wall")), (Box "11.5, 5, 4.5" "12.5, 8, 11.5" (Sides "wall")),
  (Box "3, 8, 3" "13, 9, 4" (Six "wall")), (Box "3, 8, 12" "13, 9, 13" (Six "wall")),
  (Box "3, 8, 4" "4, 9, 12" (Six "wall")), (Box "12, 8, 4" "13, 9, 12" (Six "wall")),
  (Box "5, 1, 5" "11, 1.5, 11" "`"up`": $(F 'inner')")
)
$inner = @((Box "4.5, 1.5, 4.5" "11.5, 2, 11.5" "`"up`": $(F 'inner')"))
$charge = @((Box "5, 1, 5" "11, 6, 11" "`"up`": $(F 'charge'), `"north`": $(F 'charge')"))
$lid = @((Box "3.5, 9, 3.5" "12.5, 10, 12.5" (Six "wall")), (Box "7, 10, 7" "9, 11, 9" (Six "wall")))
$display = '{"gui":{"rotation":[30,225,0],"translation":[0,1.5,0],"scale":[0.9,0.9,0.9]},"ground":{"translation":[0,3,0],"scale":[0.5,0.5,0.5]},"fixed":{"translation":[0,2,0],"scale":[0.8,0.8,0.8]},"thirdperson_righthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.5,0.5,0.5]},"thirdperson_lefthand":{"rotation":[75,45,0],"translation":[0,2.5,0],"scale":[0.5,0.5,0.5]},"firstperson_righthand":{"rotation":[0,45,0],"translation":[0,2,0],"scale":[0.5,0.5,0.5]},"firstperson_lefthand":{"rotation":[0,225,0],"translation":[0,2,0],"scale":[0.5,0.5,0.5]}}'
function Model($name, $wall, $boxes) {
  $textures = "`"wall`": `"iaf:item/$wall`", `"inner`": `"iaf:item/crucible_soot`", `"charge`": `"iaf:item/crucible_charge`", `"particle`": `"iaf:item/$wall`""
  $json = "{ `"textures`": { $textures }, `"elements`": [ " + ($boxes -join ", ") + " ], `"display`": $display }"
  Set-Content -Path "$assets\models\item\$name.json" -Value $json -Encoding ascii
}
Model "ceramic_crucible" "crucible_fireclay" ($pot)
Model "ceramic_crucible_filled" "crucible_fireclay" ($pot + $charge)
Model "cast_iron_crucible" "crucible_cast_iron" ($pot)
Model "cast_iron_crucible_filled" "crucible_cast_iron" ($pot + $charge)
Model "cementation_crucible" "crucible_fireclay" ($pot + $lid)
Model "cementation_crucible_filled" "crucible_fireclay" ($pot + $lid)
"crucibles done"
