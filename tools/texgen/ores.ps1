# Stage B smithing textures, drawn from the vanilla ore textures and ours so they sit with them: stony ore (small,
# middling, the large block) is the cleaned ore's own shape and shading in grey stone, its ore showing in patches;
# blooms are the vanilla charcoal (porous, spongy) in the tones of their metal; slag is the vanilla raw ore shape
# dark and glassy. And the bloomery's mouth by its stage.
# Cleaned ore is the vanilla raw ore and ours (raw_tin, raw_silver; small: raw_poor_*): nothing new is drawn for it.
# Usage: powershell -NoProfile -File tools/texgen/ores.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($path) {
  $s = $zip.GetEntry("assets/minecraft/textures/$path.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
function Ours($path) { return New-Object System.Drawing.Bitmap((New-Object System.Drawing.Bitmap("$root\$path.png"))) }
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }

# recolours a texture by the lightness of each pixel into a palette of four (dark .. light), the lightness taken
# relative to the texture's own range, so its shading stays; $keep: a scriptblock (x, y) for pixels left as they are
function Recolour($src, $palette, $keep, $extra) {
  $min = 1.0; $max = 0.0
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
    $c = $src.GetPixel($x, $y); if ($c.A -lt 128) { continue }; $l = Lum $c; if ($l -lt $min) { $min = $l }; if ($l -gt $max) { $max = $l }
  } }
  $out = New-Object System.Drawing.Bitmap($src.Width, $src.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
    $c = $src.GetPixel($x, $y)
    if ($c.A -lt 128) { continue }
    if ($keep -and (& $keep $x $y)) { $out.SetPixel($x, $y, $c); continue }
    $t = ((Lum $c) - $min) / [Math]::Max(0.01, $max - $min)
    $n = C $palette[[Math]::Min(3, [int]($t * 4))]
    if ($extra) { $n = & $extra $x $y $n }
    $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, $n.R, $n.G, $n.B))
  } }
  return $out
}

$stone = @("#4A4A4A", "#626262", "#7A7A7A", "#949494")
# ore shows in patches (two-pixel cells), about two in five
$patches = { param($x, $y) (Hash ([int][Math]::Floor($x / 2)) ([int][Math]::Floor($y / 2)) 11) -lt 0.4 }

# a bloom: the vanilla charcoal (porous, spongy, as a bloom is) in seven tones of its metal, dark to light
$bloomTones = @{
  iron   = @("#1A1614", "#241F1C", "#36302C", "#4A433E", "#625A53", "#7E756C", "#A0968A")
  copper = @("#1E0E06", "#2A140A", "#44220F", "#5E3018", "#7C4224", "#9E5A34", "#C47E52")
  gold   = @("#201804", "#2E2206", "#4A360C", "#664C12", "#86661C", "#A8842A", "#D0AC48")
  silver = @("#1C1E22", "#282A2E", "#3C3F44", "#54585E", "#6E737A", "#8C9299", "#B4BAC2")
  tin    = @("#1E1E1A", "#2A2A26", "#3E3E38", "#56564E", "#6E6E64", "#8A8A7E", "#A8A89A")
  steel  = @("#16181C", "#20232A", "#30343C", "#444A54", "#5C636E", "#7A838F", "#A0A8B4")
}
function Bloom($m) {
  $tones = $bloomTones[$m]
  $src = Vanilla "item/charcoal"
  $min = 1.0; $max = 0.0
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -lt 128) { continue }; $l = Lum $c; if ($l -lt $min) { $min = $l }; if ($l -gt $max) { $max = $l } } }
  $b = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = $src.GetPixel($x, $y); if ($c.A -lt 128) { continue }
    $t = ((Lum $c) - $min) / [Math]::Max(0.01, $max - $min)
    $b.SetPixel($x, $y, (C $tones[[Math]::Min(6, [int]($t * 7))]))
  } }
  $b.Save("$root\item\${m}_bloom.png", [System.Drawing.Imaging.ImageFormat]::Png)
}

$metals = [ordered]@{
  iron   = @{ raw = "v:item/raw_iron"; poor = "item/raw_poor_iron"; block = "v:block/raw_iron_block"; bloom = @("#34302E", "#4E4946", "#6C6660", "#8C857C") }
  copper = @{ raw = "v:item/raw_copper"; poor = "item/raw_poor_copper"; block = "v:block/raw_copper_block"; bloom = @("#3E2418", "#5E3622", "#7E4C30", "#A06844") }
  gold   = @{ raw = "v:item/raw_gold"; poor = "item/raw_poor_gold"; block = "v:block/raw_gold_block"; bloom = @("#4A3814", "#6A521C", "#8C6E28", "#AC8C3C") }
  silver = @{ raw = "item/raw_silver"; poor = "item/raw_poor_silver"; block = "block/raw_silver_block"; bloom = @("#3C3E42", "#5A5E62", "#7C8086", "#9EA2AA") }
  tin    = @{ raw = "item/raw_tin"; poor = "item/raw_poor_tin"; block = "block/raw_tin_block"; bloom = @("#3E3E3A", "#5A5A54", "#78786E", "#96968A") }
}
function Load($p) { if ($p.StartsWith("v:")) { return Vanilla $p.Substring(2) } else { return Ours $p } }

foreach ($m in $metals.Keys) {
  $d = $metals[$m]
  (Recolour (Load $d.raw) $stone $patches $null).Save("$root\item\stony_${m}_ore.png", [System.Drawing.Imaging.ImageFormat]::Png)
  (Recolour (Load $d.poor) $stone $patches $null).Save("$root\item\small_stony_${m}_ore.png", [System.Drawing.Imaging.ImageFormat]::Png)
  (Recolour (Load $d.block) $stone $patches $null).Save("$root\block\stony_${m}_ore_block.png", [System.Drawing.Imaging.ImageFormat]::Png)
  $pal = $d.bloom
  Bloom $m
}
# steel blooms (from the cementation crucible), and charcoal beaten to dust: the vanilla gunpowder in black
Bloom "steel"
(Recolour (Vanilla "item/gunpowder") @("#121010", "#1E1B1A", "#2C2826", "#3C3734") $null $null).Save("$root\item\charcoal_dust.png", [System.Drawing.Imaging.ImageFormat]::Png)
# ash: what burnt coal leaves in the forge (the item from gunpowder as the charcoal dust; the bed from gravel)
(Recolour (Vanilla "item/gunpowder") @("#5E5A56", "#78736E", "#938E88", "#AEA9A2") $null $null).Save((Join-Path $root "item/ash.png"), [System.Drawing.Imaging.ImageFormat]::Png)
# plant fiber: vanilla string's strands in grass greens (fresh) n straw (dried on the rack)
(Recolour (Vanilla "item/string") @("#2E4A1E", "#3F6428", "#58823A", "#7AA04E") $null $null).Save((Join-Path $root "item/plant_fiber.png"), [System.Drawing.Imaging.ImageFormat]::Png)
(Recolour (Vanilla "item/string") @("#6E5A34", "#8C7444", "#A88E58", "#C4AA70") $null $null).Save((Join-Path $root "item/dried_fiber.png"), [System.Drawing.Imaging.ImageFormat]::Png)
# green-wood tongs: our iron tongs in the stick's wood; holding a piece, the glowing piece kept
$woodPal = @("#3E2A16", "#5E4222", "#7E5C30", "#9C7840")
(Recolour (Ours "item/tongs") $woodPal $null $null).Save((Join-Path $root "item/wooden_tongs.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$srcT = Ours "item/tongs_holding"
$hot = { param($x, $y) $p = $srcT.GetPixel($x, $y); ([Math]::Max($p.R, [Math]::Max($p.G, $p.B)) - [Math]::Min($p.R, [Math]::Min($p.G, $p.B))) -gt 40 }
(Recolour $srcT $woodPal $hot $null).Save((Join-Path $root "item/wooden_tongs_holding.png"), [System.Drawing.Imaging.ImageFormat]::Png)
# a raw clay crucible: the fired one's wall in raw clay's greys
(Recolour (Ours "item/crucible_fireclay") @("#7E8290", "#949AA8", "#A8AEBC", "#BCC2CE") $null $null).Save((Join-Path $root "item/crucible_raw_clay.png"), [System.Drawing.Imaging.ImageFormat]::Png)
(Recolour (Vanilla "block/gravel") @("#55514D", "#6C6863", "#86817B", "#A09A93") $null $null).Save((Join-Path $root "block/forge_ash.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$glass = { param($x, $y, $n) if ((Hash $x $y 29) -gt 0.88) { return C "#6A6E82" }; return $n }
(Recolour (Vanilla "item/raw_iron") @("#141214", "#221E24", "#322C36", "#463F4C") $null $glass).Save("$root\item\slag.png", [System.Drawing.Imaging.ImageFormat]::Png)

# the bloomery's mouth: a dark hole (0), the red glow of ore reacting (1), the white glow of blooms done (2)
$mouth = @(@("#1A1412", "#241C18"), @("#8E2A0E", "#C8501A"), @("#FFC060", "#FFF0C0"))
for ($s = 0; $s -le 2; $s++) {
  $b = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = C $mouth[$s][[int][Math]::Floor((Hash $x $y 41) * 1.99)]   # floor: [int] rounds past the end
    if ($y -lt 3) { $c = [System.Drawing.Color]::FromArgb(255, [int]($c.R * 0.6), [int]($c.G * 0.6), [int]($c.B * 0.6)) }
    $b.SetPixel($x, $y, $c)
  } }
  $b.Save("$root\block\bloomery_mouth_$s.png", [System.Drawing.Imaging.ImageFormat]::Png)
}
$zip.Dispose()
"ore textures done"
