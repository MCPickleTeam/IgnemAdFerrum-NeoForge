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
$overrides = "$PSScriptRoot\overrides\item"
function Override($name) { $b = New-Object System.Drawing.Bitmap("$overrides\$name.png"); $c = New-Object System.Drawing.Bitmap($b); $b.Dispose(); return $c }
function Part($bitmap, $name) {
  if (Test-Path "$overrides\$name.png") { Copy-Item "$overrides\$name.png" "$root\item\$name.png" -Force } else { Save $bitmap "item/$name" }
}

$plate = Vanilla "item/chainmail_chestplate"
$edge = $plate.GetPixel(6, 14)
$sheet = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 3; $y -le 12; $y++) { for ($x = 2; $x -le 13; $x++) {
  if ($y -eq 3 -or $y -eq 12 -or $x -eq 2 -or $x -eq 13) { $sheet.SetPixel($x, $y, $edge); continue }
  $sheet.SetPixel($x, $y, $plate.GetPixel(4 + (($x - 3) % 8), 7 + (($y - 4) % 6)))
} }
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
function Segment($bitmap) {
  $out = New-Object System.Drawing.Bitmap($bitmap.Width, $bitmap.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $bitmap.Height; $y++) { for ($x = 0; $x -lt 8; $x++) { $c = $bitmap.GetPixel($x, $y); if ($c.A -ge 128) { $out.SetPixel($x + 4, $y, $c) } } }
  return $out
}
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
$list = Get-Content "$PSScriptRoot\..\..\src\generated\texgen\metals.json" -Raw | ConvertFrom-Json
$ingotTemplate = Ours "item/iron_ingot"
function Shade($hex, $k) { $c = C $hex; if ($k -lt 1) { return [System.Drawing.Color]::FromArgb(255, [int]($c.R * $k), [int]($c.G * $k), [int]($c.B * $k)) }; $t = $k - 1; return [System.Drawing.Color]::FromArgb(255, [int]($c.R + (255 - $c.R) * $t), [int]($c.G + (255 - $c.G) * $t), [int]($c.B + (255 - $c.B) * $t)) }
foreach ($metal in $list) {
  if ($metal.tint -eq $null) { continue }
  Part (Tint $ingotTemplate (HexTone $metal.tint) 1.0 -satScale 1.0) "$($metal.id)_ingot"
}
foreach ($metal in $list) {
  $tone = if ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  $sats = if ($metal.tint) { 0.78 } else { 0.72 }
  foreach ($part in $metal.parts) {
    if (-not $patterns.ContainsKey($part)) { continue }                 # tool halves: modules.ps1
    $scale = if ($part -eq "wire" -or $part -eq "nails") { 0.72 } else { 0.84 }            # wire and nails are dull
    $whole = $part -eq "rod" -or $part -like "gauntlet*"                                     # a rod, gauntlets: all of it metal
    Part (Tint $patterns[$part] $tone $scale -all:$whole -satScale $sats) "$($metal.id)_$part"
  }
}
$extras = Join-Path $PSScriptRoot "..\..\src\main\resources\assets\iaf\worn_extras"
$ironTone = MetalTone (Vanilla "item/iron_ingot")
foreach ($metal in $list) {
  $tone = if ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  $sats = if ($metal.tint) { 0.78 } else { 0.72 }
  foreach ($piece in "mail_coif", "mail_hauberk", "mail_chausses", "helmet", "cuirass", "vambraces", "greaves", "gauntlets") {
    if ($metal.parts -notcontains $piece) { continue }
    $id = "$($metal.id)_$piece"
    $base = if ($piece -eq "gauntlets") { "leather_gloves" } else { "rusty_$piece" }
    $cleanIron = Tint (Ours "entity/worn/$base") $ironTone 0.78 -all
    Save $(if ($metal.rusted_from -and $piece -ne "gauntlets") { Ours "entity/worn/$base" } elseif ($metal.id -eq "iron") { $cleanIron } else { Tint $cleanIron $tone 1.0 -satScale $sats }) "entity/worn/$id"
    foreach ($mask in "_dirt", "_blood") { Copy-Item "$root\entity\worn\$base$mask.png" "$root\entity\worn\$id$mask.png" -Force }
    if (Test-Path "$extras\$base.json") {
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
