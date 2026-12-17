# The mail path's textures, all from vanilla's and ours (its rings are our iron_chains and steel_chains as they are):
# iron wire is our steel wire in the vanilla iron ingot's tones; a mail sheet is the mesh of the vanilla chainmail chestplate cut square;
# the clean mail worn on the body is our rusty mail in the iron ingot's tones (its dirt and blood masks kept). Steel
# takes the steel tones. Usage: powershell -NoProfile -File tools/texgen/mail.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($path) {
  $s = $zip.GetEntry("assets/minecraft/textures/$path.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
function Ours($path) { $b = New-Object System.Drawing.Bitmap("$root\$path.png"); $c = New-Object System.Drawing.Bitmap($b); $b.Dispose(); return $c }

# a palette of five tones dark .. light, taken from a texture's own opaque pixels by lightness
function Palette($src) {
  $all = @()
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $all += $c } } }
  $sorted = $all | Sort-Object { Lum $_ }
  return @(0.05, 0.25, 0.5, 0.75, 0.97) | ForEach-Object { $sorted[[int]($_ * ($sorted.Count - 1))] }
}
function Recolour($src, $palette) {
  $min = 1.0; $max = 0.0
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $l = Lum $c; if ($l -lt $min) { $min = $l }; if ($l -gt $max) { $max = $l } } } }
  $out = New-Object System.Drawing.Bitmap($src.Width, $src.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
    $c = $src.GetPixel($x, $y); if ($c.A -lt 8) { continue }
    $t = ((Lum $c) - $min) / [Math]::Max(0.01, $max - $min)
    $n = $palette[[Math]::Min($palette.Count - 1, [int]($t * $palette.Count))]
    $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, $n.R, $n.G, $n.B))
  } }
  return $out
}
function Save($b, $path) { $b.Save("$root\$path.png", [System.Drawing.Imaging.ImageFormat]::Png) }

function Ingot($ref) {
  $ns, $path = $ref.Split(":")
  if ($ns -eq "minecraft") { return Vanilla "$path" }
  return Ours "$path"
}
. (Join-Path $PSScriptRoot "tint.ps1")
$iron = Palette (Vanilla "item/iron_ingot")
# Own textures win: a png in tools/texgen/overrides/item/<id>.png is used as it is instead of the generated one (the
# hand-drawn plates, armour plates, chains and steel wire live there, and are the patterns the rest are coloured from)
$overrides = "$PSScriptRoot\overrides\item"
function Override($name) { $b = New-Object System.Drawing.Bitmap("$overrides\$name.png"); $c = New-Object System.Drawing.Bitmap($b); $b.Dispose(); return $c }
function Part($bitmap, $name) {
  if (Test-Path "$overrides\$name.png") { Copy-Item "$overrides\$name.png" "$root\item\$name.png" -Force } else { Save $bitmap "item/$name" }
}

# the patterns
$plate = Vanilla "item/chainmail_chestplate"
$edge = $plate.GetPixel(6, 14)
$sheet = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 3; $y -le 12; $y++) { for ($x = 2; $x -le 13; $x++) {
  if ($y -eq 3 -or $y -eq 12 -or $x -eq 2 -or $x -eq 13) { $sheet.SetPixel($x, $y, $edge); continue }
  $sheet.SetPixel($x, $y, $plate.GetPixel(4 + (($x - 3) % 8), 7 + (($y - 4) % 6)))
} }
# a shaped armour part is the finished piece's own metal, bare: its straps and leather (coloured pixels) taken away
function MetalOnly($bitmap, [switch]$back) {
  $out = New-Object System.Drawing.Bitmap($bitmap.Width, $bitmap.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $bitmap.Height; $y++) { for ($x = 0; $x -lt $bitmap.Width; $x++) {
    $c = $bitmap.GetPixel($x, $y)
    if ($c.A -lt 128 -or ($c.GetSaturation() -gt 0.28 -and $c.GetBrightness() -gt 0.12)) { continue }
    if ($back) { $c = [System.Drawing.Color]::FromArgb($c.A, [int]($c.R * 0.82), [int]($c.G * 0.82), [int]($c.B * 0.82)) }   # the back plate: plainer, darker
    $out.SetPixel($(if ($back) { $bitmap.Width - 1 - $x } else { $x }), $y, $c)
  } }
  return $out
}
# a helmet segment: one quarter of the bowl (its left half, from the crown down), a curved strip
function Segment($bitmap) {
  $out = New-Object System.Drawing.Bitmap($bitmap.Width, $bitmap.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $bitmap.Height; $y++) { for ($x = 0; $x -lt 8; $x++) { $c = $bitmap.GetPixel($x, $y); if ($c.A -ge 128) { $out.SetPixel($x + 4, $y, $c) } } }
  return $out
}
# a Moremian armour plate: the plate under dark red cloth, set close with brass rivets in rows
function Moremian($bitmap) {
  $out = New-Object System.Drawing.Bitmap($bitmap.Width, $bitmap.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $bitmap.Height; $y++) { for ($x = 0; $x -lt $bitmap.Width; $x++) {
    $c = $bitmap.GetPixel($x, $y); if ($c.A -lt 128) { continue }
    if ($c.GetSaturation() -gt 0.28 -and $c.GetBrightness() -gt 0.12) { $out.SetPixel($x, $y, $c); continue }   # its leather as drawn
    $l = $c.GetBrightness()
    $n = if (($y % 3) -eq 1 -and ($x % 3) -eq 1 -and $l -gt 0.25) { Hsl2Rgb 44 0.62 (0.35 + 0.4 * $l) 255 } else { Hsl2Rgb 356 0.48 (0.12 + 0.42 * $l) 255 }
    $out.SetPixel($x, $y, $n)
  } }
  return $out
}
$patterns = @{
  plate = Override "iron_plate"; armor_plate = Override "iron_armor_plate"; wire = Override "steel_wire"; chains = Override "iron_chains"
  nails = Ours "item/rivets"; rod = Vanilla "item/stick"; mail_sheet = $sheet; nugget = Vanilla "item/iron_nugget"
  mail_coif = Override "iron_mail_coif"; mail_hauberk = Override "iron_mail_hauberk"; mail_chausses = Override "iron_mail_chausses"
  helmet = Override "iron_helmet"; cuirass = Override "iron_cuirass"; vambraces = Override "iron_vambraces"; greaves = Override "iron_greaves"
  helmet_bowl = MetalOnly (Override "iron_helmet"); breastplate = MetalOnly (Override "iron_cuirass"); backplate = MetalOnly (Override "iron_cuirass") -back
  vambrace_tube = MetalOnly (Override "iron_vambraces"); greave_shell = MetalOnly (Override "iron_greaves")
  moremian_armor_plate = Moremian (Override "iron_armor_plate"); gauntlets = Ours "item/leather_gloves"; gauntlet_plates = Ours "item/leather_gloves"
}
# each metal's parts (as its kind allows: MetalCatalog, run gradlew :common:packGen first) in the tones of its own
# ingot; wire and nails are dull, so kept off the brightest highlight
$list = Get-Content "$PSScriptRoot\..\..\src\generated\texgen\metals.json" -Raw | ConvertFrom-Json
# metals of their own making (zinc, the alloys): their ingot is our ingot template (textures/item/iron_ingot, the
# shape and grain our steel, tin and silver ingots share) in five tones of their tint
# (an own ingot in overrides wins); everything else of theirs is coloured from that ingot below
$ingotTemplate = Ours "item/iron_ingot"
function Shade($hex, $k) { $c = C $hex; if ($k -lt 1) { return [System.Drawing.Color]::FromArgb(255, [int]($c.R * $k), [int]($c.G * $k), [int]($c.B * $k)) }; $t = $k - 1; return [System.Drawing.Color]::FromArgb(255, [int]($c.R + (255 - $c.R) * $t), [int]($c.G + (255 - $c.G) * $t), [int]($c.B + (255 - $c.B) * $t)) }
foreach ($metal in $list) {
  if ($metal.tint -eq $null) { continue }
  # the template keeps all its shading and grain; only its hue and lightness become the tint's
  Part (Tint $ingotTemplate (HexTone $metal.tint) 1.0 -satScale 1.0) "$($metal.id)_ingot"
}
foreach ($metal in $list) {
  # a metal of its own making takes its tint as it is (its ingot already carries it); the others their ingot's tone
  $tone = if ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  $sats = if ($metal.tint) { 0.78 } else { 0.72 }
  foreach ($part in $metal.parts) {
    if (-not $patterns.ContainsKey($part)) { continue }                 # tool halves: modules.ps1
    $scale = if ($part -eq "wire" -or $part -eq "nails") { 0.72 } else { 0.84 }            # wire and nails are dull
    $whole = $part -eq "rod" -or $part -like "gauntlet*"                                     # a rod, gauntlets: all of it metal
    Part (Tint $patterns[$part] $tone $scale -all:$whole -satScale $sats) "$($metal.id)_$part"
  }
}
# armour worn on the body, for every metal that makes it: our rusty mail and plate first made clean iron (the rust
# recoloured to iron's grey, every shade kept), then put in the metal's tone; dirt and blood masks as they are; the
# plate's raised relief (worn_extras) the same way
$extras = Join-Path $PSScriptRoot "..\..\src\main\resources\assets\iaf\worn_extras"
$ironTone = MetalTone (Vanilla "item/iron_ingot")
foreach ($metal in $list) {
  $tone = if ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  $sats = if ($metal.tint) { 0.78 } else { 0.72 }
  foreach ($piece in "mail_coif", "mail_hauberk", "mail_chausses", "helmet", "cuirass", "vambraces", "greaves", "gauntlets") {
    if ($metal.parts -notcontains $piece) { continue }
    $id = "$($metal.id)_$piece"
    # the look it is made from: our rusty armour (gauntlets: our leather gloves, all of them turned to metal)
    $base = if ($piece -eq "gauntlets") { "leather_gloves" } else { "rusty_$piece" }
    $cleanIron = Tint (Ours "entity/worn/$base") $ironTone 0.78 -all
    Save $(if ($metal.rusted_from -and $piece -ne "gauntlets") { Ours "entity/worn/$base" } elseif ($metal.id -eq "iron") { $cleanIron } else { Tint $cleanIron $tone 1.0 -satScale $sats }) "entity/worn/$id"
    foreach ($mask in "_dirt", "_blood") { Copy-Item "$root\entity\worn\$base$mask.png" "$root\entity\worn\$id$mask.png" -Force }
    if (Test-Path "$extras\$base.json") {
      # the raised relief as it is (never dyed: it is metal)
      (Get-Content "$extras\$base.json" -Raw) -replace '"dyed": true', '"dyed": false' | Set-Content "$extras\$id.json" -Encoding UTF8
      $extraIron = Tint (Ours "entity/worn/${base}_extra") $ironTone 0.78 -all
      Save $(if ($metal.rusted_from) { Ours "entity/worn/${base}_extra" } elseif ($metal.id -eq "iron") { $extraIron } else { Tint $extraIron $tone 1.0 -satScale $sats }) "entity/worn/${id}_extra"
      foreach ($layer in "_extra_dye", "_extra_trim") {
        if (Test-Path "$root\entity\worn\$base$layer.png") { Copy-Item "$root\entity\worn\$base$layer.png" "$root\entity\worn\$id$layer.png" -Force }
      }
    }
  }
}
$zip.Dispose()
"mail textures done"
