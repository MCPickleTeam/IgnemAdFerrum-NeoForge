# Faces for human-shaped folk (64 x 64 skins, the player layout): each a mix of skin tone, hair colour and cut, beard,
# eyes, brows and a scar now and then, over a plain undershirt and trousers in their own dull colours. Recipes pick
# from them (data/<namespace>/npc/<id>.json: "faces": { "prefix": "iaf:textures/entity/npc/face_", "count": N }).
# Usage: powershell -NoProfile -File tools/texgen/npc_faces.ps1 [-count 16]
param([int]$count = 16)
Add-Type -AssemblyName System.Drawing
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
New-Item -ItemType Directory -Force "$tex\entity\npc" | Out-Null
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
function Shade($c, $f) { [System.Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * $f)), [Math]::Min(255, [int]($c.G * $f)), [Math]::Min(255, [int]($c.B * $f))) }

$skins = "#E2B892", "#C8946E", "#A87A58", "#8A6044", "#D4A47E", "#B88660"
$hairs = "#1E1610", "#33251A", "#4E3420", "#6A4A2A", "#9A7A46", "#7A3A1E", "#8A847A", "#2A2018"
$eyes = "#2A1E16", "#3A5A7A", "#4A6A3A", "#5A5A5A", "#4A3424"
$shirts = "#6A6052", "#5A5446", "#74684E", "#4E4A42", "#6E5A44"
$trousers = "#4C3E32", "#3E3A30", "#52463A", "#3A3226"

for ($i = 0; $i -lt $count; $i++) {
  $seed = 1000 + $i * 37
  function Pick($list, $salt) { $list[[int][Math]::Floor((Hash $i $salt $seed) * $list.Count)] }
  # every trait cycles at its own pace, so the faces differ in as many ways as they can
  $skin = C $skins[($i * 5 + 1) % $skins.Count]; $hair = C $hairs[($i * 3 + 2) % $hairs.Count]; $eye = C $eyes[($i * 2 + 1) % $eyes.Count]
  $shirt = C $shirts[$i % $shirts.Count]; $trouser = C $trousers[($i * 3) % $trousers.Count]; $boot = C "#2C2016"
  $cut = ($i * 3 + 1) % 4                  # 0 short, 1 long, 2 balding, 3 cropped
  $beard = ($i * 2 + $i / 5) % 5          # 0 clean, 1 stubble, 2 full, 3 moustache, 4 goatee
  $beard = [int][Math]::Floor($beard)
  $scar = ($i % 5) -eq 3
  $b = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  function Fill($x0, $y0, $w, $h, $col, $s, $vary) {
    for ($y = $y0; $y -lt $y0 + $h; $y++) { for ($x = $x0; $x -lt $x0 + $w; $x++) {
      $b.SetPixel($x, $y, (Shade $col (1 + ((Hash $x $y ($s + $seed)) - 0.5) * $vary))) } }
  }
  # head: skin all round (faces: right 0, front 8, left 16, back 24; top 8,0; bottom 16,0)
  Fill 0 8 32 8 $skin 1 0.12; Fill 16 0 8 8 $skin 3 0.1
  # hair by cut: on top, the back and the upper sides
  $sideRows = switch ($cut) { 0 { 3 } 1 { 7 } 2 { 3 } 3 { 1 } }
  if ($cut -ne 2) { Fill 8 0 8 8 $hair 2 0.3 } else { Fill 8 0 8 8 $skin 2 0.1; Fill 8 6 8 2 $hair 2 0.3 }   # balding: a fringe behind
  Fill 24 8 8 ([Math]::Min(8, $sideRows + 2)) $hair 4 0.3
  foreach ($x0 in 0, 16) { Fill $x0 8 8 $sideRows $hair 5 0.3 }
  $fringe = 2; if ($cut -eq 3) { $fringe = 1 }
  if ($cut -ne 2) { Fill 8 8 8 $fringe $hair 6 0.3 }
  if ($cut -eq 1) { foreach ($x in 8, 15) { for ($y = 10; $y -lt 14; $y++) { $b.SetPixel($x, $y, (Shade $hair 0.9)) } } }   # long hair framing the face
  # the face (front 8..16, 8..16): brows, eyes, nose, mouth
  $brow = Shade $hair 0.9
  $b.SetPixel(9, 10, $brow); $b.SetPixel(10, 10, $brow); $b.SetPixel(13, 10, $brow); $b.SetPixel(14, 10, $brow)
  $b.SetPixel(9, 11, (C "#E4DACA")); $b.SetPixel(10, 11, $eye); $b.SetPixel(13, 11, $eye); $b.SetPixel(14, 11, (C "#E4DACA"))
  $b.SetPixel(11, 12, (Shade $skin 0.85)); $b.SetPixel(12, 12, (Shade $skin 0.85))
  $b.SetPixel(11, 14, (Shade $skin 0.6)); $b.SetPixel(12, 14, (Shade $skin 0.6))
  $beardCol = Shade $hair 1.1
  switch ($beard) {
    1 { for ($x = 8; $x -lt 16; $x++) { for ($y = 13; $y -lt 16; $y++) { if ((Hash $x $y ($seed + 7)) -gt 0.4) { $b.SetPixel($x, $y, (Shade $hair 1.3)) } } } }
    2 { Fill 8 13 8 3 $beardCol 9 0.25; $b.SetPixel(11, 14, (Shade $skin 0.55)); $b.SetPixel(12, 14, (Shade $skin 0.55))
        foreach ($x0 in 0, 16) { Fill $x0 12 8 4 $beardCol 10 0.25 } }
    3 { for ($x = 10; $x -lt 14; $x++) { $b.SetPixel($x, 13, $beardCol) } }
    4 { for ($x = 10; $x -lt 14; $x++) { $b.SetPixel($x, 13, $beardCol) }; $b.SetPixel(11, 15, $beardCol); $b.SetPixel(12, 15, $beardCol) }
  }
  if ($scar) { $b.SetPixel(14, 12, (Shade $skin 1.25)); $b.SetPixel(15, 13, (Shade $skin 1.25)); $b.SetPixel(14, 13, (Shade $skin 0.8)) }
  # body: undershirt with a belt; arms half sleeve, half skin; legs trousers and boots
  Fill 16 16 24 16 $shirt 11 0.18
  for ($x = 16; $x -lt 40; $x++) { $b.SetPixel($x, 30, (C "#3A2818")) }
  Fill 40 16 16 16 $skin 12 0.12; Fill 40 16 16 8 $shirt 13 0.18
  Fill 32 48 16 16 $skin 14 0.12; Fill 32 48 16 8 $shirt 15 0.18
  Fill 0 16 16 16 $trouser 16 0.18; Fill 0 28 16 4 $boot 17 0.2; Fill 8 16 4 4 $boot 17 0.2
  Fill 16 48 16 16 $trouser 18 0.18; Fill 16 60 16 4 $boot 19 0.2; Fill 24 48 4 4 $boot 19 0.2
  $b.Save(("$tex\entity\npc\face_{0:D2}.png" -f $i), [System.Drawing.Imaging.ImageFormat]::Png)
  Write-Output ("face_{0:D2}: cut {1}, beard {2}, scar {3}" -f $i, $cut, $beard, $scar)
}
