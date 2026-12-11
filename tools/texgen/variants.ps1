# How plate armour was made and what was fitted to it, seen on it: worn on the body and as an item.
#   riveted (a coat of plates): the plates covered in leather, iron rivet heads in rows over it
#   moremian: the plates covered in the land's red cloth, brass rivet heads in rows over it
#   chained (mail at the joints): our own worn mail of the metal showing where the plate leaves the body bare (a coif
#     under a helmet, a hauberk's sleeves and skirt under a cuirass, chausses under greaves)
#   lined: the lining's cream edge peeping out under every lower edge of the plate
# Worn: textures/entity/worn/<id>_<construction>.png (and _extra), <id>_chained.png, <id>_lined.png (overlays). Items:
# <id>_<construction>.png icons, small overlays for mail and lining; the item definitions (items/<id>.json) select by
# the components (construction, chained, lining). Run after packGen and mail.ps1.
# Usage: powershell -NoProfile -File tools/texgen/variants.ps1
Add-Type -AssemblyName System.Drawing
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$assets = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
$generated = (Resolve-Path "$PSScriptRoot\..\..\src\generated\resources\assets\iaf").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }
function Ours($path) { $b = New-Object System.Drawing.Bitmap("$root\$path.png"); $c = New-Object System.Drawing.Bitmap($b); $b.Dispose(); return $c }
function Save($b, $path) { $b.Save("$root\$path.png", [System.Drawing.Imaging.ImageFormat]::Png) }
. "$PSScriptRoot\tint.ps1"
$list = Get-Content "$PSScriptRoot\..\..\src\generated\texgen\metals.json" -Raw | ConvertFrom-Json

# a covering (leather, cloth) over the plate, every shade of the plate kept, rivet heads in rows over it
function Covered($src, $hex, $rivet, $step) {
  $b = Tint $src (HexTone $hex) 0.9 -all
  $head = C $rivet
  for ($y = 0; $y -lt $b.Height; $y++) { for ($x = 0; $x -lt $b.Width; $x++) {
    if ((($x + 2 * $y) % $step) -ne 0 -or ($y % 2) -ne 0) { continue }
    if ($b.GetPixel($x, $y).A -lt 128) { continue }
    # only inside the plate, not on its edge
    $inside = $true
    foreach ($d in @(@(-1, 0), @(1, 0), @(0, -1), @(0, 1))) { $nx = $x + $d[0]; $ny = $y + $d[1]
      if ($nx -lt 0 -or $ny -lt 0 -or $nx -ge $b.Width -or $ny -ge $b.Height -or $b.GetPixel($nx, $ny).A -lt 128) { $inside = $false } }
    if ($inside) { $b.SetPixel($x, $y, $head) }
  } }
  return $b
}
# what shows of the one where the other leaves it bare
function Under($plate, $mail) {
  $b = New-Object System.Drawing.Bitmap($plate.Width, $plate.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $plate.Height; $y++) { for ($x = 0; $x -lt $plate.Width; $x++) {
    if ($plate.GetPixel($x, $y).A -lt 128 -and $mail.GetPixel($x, $y).A -ge 128) { $b.SetPixel($x, $y, $mail.GetPixel($x, $y)) } } }
  return $b
}
# a cream edge under every lower edge of the plate
function Lining($plate) {
  $b = New-Object System.Drawing.Bitmap($plate.Width, $plate.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $cream = C "#D8CCB0"; $shade = C "#A89C80"
  for ($y = 0; $y -lt $plate.Height - 1; $y++) { for ($x = 0; $x -lt $plate.Width; $x++) {
    if ($plate.GetPixel($x, $y).A -ge 128 -and $plate.GetPixel($x, $y + 1).A -lt 128) { $b.SetPixel($x, $y + 1, $(if ($x % 3 -eq 0) { $shade } else { $cream })) } } }
  return $b
}
$covers = [ordered]@{ riveted = @("#6A4428", "#9A9890", 4); moremian = @("#7A2422", "#D0A848", 3) }
$under = @{ helmet = "mail_coif"; cuirass = "mail_hauberk"; vambraces = "mail_hauberk"; greaves = "mail_chausses"; gauntlets = $null }
$mailIcon = Ours "item/iron_mail_coif"
foreach ($metal in $list) {
  foreach ($piece in "helmet", "cuirass", "vambraces", "greaves", "gauntlets") {
    if ($metal.parts -notcontains $piece) { continue }
    $id = "$($metal.id)_$piece"
    if (-not (Test-Path "$root\entity\worn\$id.png")) { continue }
    $worn = Ours "entity/worn/$id"
    $icon = Ours "item/$id"
    $cases = @()
    foreach ($c in $covers.Keys) {
      if ($piece -ne "cuirass") { continue }                   # only a body is armoured with a coat of plates
      $spec = $covers[$c]
      Save (Covered $worn $spec[0] $spec[1] $spec[2]) "entity/worn/${id}_$c"
      if (Test-Path "$root\entity\worn\${id}_extra.png") { Save (Covered (Ours "entity/worn/${id}_extra") $spec[0] $spec[1] $spec[2]) "entity/worn/${id}_${c}_extra" }
      Save (Covered $icon $spec[0] $spec[1] 3) "item/${id}_$c"
      Set-Content -Path "$assets\models\item\${id}_$c.json" -Encoding ascii -Value "{ `"parent`": `"minecraft:item/generated`", `"textures`": { `"layer0`": `"iaf:item/${id}_$c`" } }"
      $cases += "{ `"when`": `"$c`", `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/${id}_$c`" } }"
    }
    # mail at the joints, seen where the plate leaves the body bare (the metal's own mail, else iron's)
    if ($under[$piece] -ne $null) {
      $mailId = "$($metal.id)_$($under[$piece])"
      if (-not (Test-Path "$root\entity\worn\$mailId.png")) { $mailId = "iron_$($under[$piece])" }
      Save (Under $worn (Ours "entity/worn/$mailId")) "entity/worn/${id}_chained"
    }
    Save (Lining $worn) "entity/worn/${id}_lined"
    # the item: by how it was made, then a glint of mail and a cream edge if it has them
    $base = "{ `"type`": `"minecraft:model`", `"model`": `"iaf:item/$id`" }"
    if ($cases.Count -gt 0) {
      $base = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:construction`", `"cases`": [ " + ($cases -join ", ") + " ], `"fallback`": $base }"
    }
    $chainIcon = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    for ($y = 12; $y -lt 16; $y++) { for ($x = 2; $x -lt 14; $x++) { $p = $mailIcon.GetPixel($x, $y - 4); if ($p.A -ge 128 -and $icon.GetPixel($x, $y).A -lt 128) { $chainIcon.SetPixel($x, $y, $p) } } }
    Save $chainIcon "item/${id}_chained"
    Save (Lining $icon) "item/${id}_lined"
    foreach ($o in "chained", "lined") {
      Set-Content -Path "$assets\models\item\${id}_$o.json" -Encoding ascii -Value "{ `"parent`": `"minecraft:item/generated`", `"textures`": { `"layer0`": `"iaf:item/${id}_$o`" } }"
    }
    $empty = "{ `"type`": `"minecraft:empty`" }"
    $chained = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:chained`", `"cases`": [ { `"when`": true, `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/${id}_chained`" } } ], `"fallback`": $empty }"
    $lined = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:lining`", `"cases`": [ { `"when`": `"wool`", `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/${id}_lined`" } } ], `"fallback`": $empty }"
    Set-Content -Path "$assets\items\$id.json" -Encoding ascii -Value "{ `"model`": { `"type`": `"minecraft:composite`", `"models`": [ $chained, $base, $lined ] } }"
  }
}
"variants done"
