# The bandit's skin (64 x 64, the player layout): a weathered face with stubble, a scar and a scowl, dark messy hair,
# a dirty undershirt and trousers under whatever he wears. Also his spawn egg, recoloured from the vanilla pillager's.
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*-merged.jar" | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$b = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
function Shade($c, $f) { [System.Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * $f)), [Math]::Min(255, [int]($c.G * $f)), [Math]::Min(255, [int]($c.B * $f))) }
function Fill($x0, $y0, $w, $h, $col, $seed, $vary) {
  for ($y = $y0; $y -lt $y0 + $h; $y++) { for ($x = $x0; $x -lt $x0 + $w; $x++) {
    $b.SetPixel($x, $y, (Shade $col (1 + ((Hash $x $y $seed) - 0.5) * $vary))) } }
}
$skin = C "#A87A58"; $hair = C "#33251A"; $shirt = C "#6A6052"; $trousers = C "#4C3E32"; $boot = C "#2C2016"
# head: skin all round, hair on top and back and the upper rows of the sides
Fill 0 8 32 8 $skin 1 0.12
Fill 8 0 8 8 $hair 2 0.3; Fill 16 0 8 8 $skin 3 0.1
Fill 24 8 8 8 $hair 4 0.3
foreach ($x0 in 0, 16) { Fill $x0 8 8 3 $hair 5 0.3 }
Fill 8 8 8 2 $hair 6 0.3
# the face (front 8..16, 8..16)
$b.SetPixel(9, 10, $hair); $b.SetPixel(10, 10, $hair); $b.SetPixel(13, 10, $hair); $b.SetPixel(14, 10, $hair)   # brows, low
$b.SetPixel(9, 11, (C "#E4DACA")); $b.SetPixel(10, 11, (C "#2A1E16")); $b.SetPixel(13, 11, (C "#2A1E16")); $b.SetPixel(14, 11, (C "#E4DACA"))
$b.SetPixel(11, 12, (Shade $skin 0.85)); $b.SetPixel(12, 12, (Shade $skin 0.85))                                   # nose shade
for ($x = 8; $x -lt 16; $x++) { for ($y = 13; $y -lt 16; $y++) { if ((Hash $x $y 7) -gt 0.35) { $b.SetPixel($x, $y, (Shade $hair 1.3)) } } }  # stubble
$b.SetPixel(11, 14, (C "#5A3426")); $b.SetPixel(12, 14, (C "#5A3426"))                                             # mouth
$b.SetPixel(14, 12, (C "#D8A884")); $b.SetPixel(15, 13, (C "#D8A884")); $b.SetPixel(14, 13, (C "#C08A6A"))         # scar
foreach ($x0 in 0, 16) { for ($x = $x0; $x -lt $x0 + 8; $x++) { for ($y = 13; $y -lt 16; $y++) { if ((Hash $x $y 8) -gt 0.5) { $b.SetPixel($x, $y, (Shade $hair 1.3)) } } } }
# body: undershirt, a belt
Fill 16 16 24 16 $shirt 9 0.18
for ($x = 16; $x -lt 40; $x++) { $b.SetPixel($x, 30, (C "#3A2818")) }
$b.SetPixel(23, 30, (C "#9A8458"))
# right arm (40,16) and left arm (32,48): sleeves above, skin below
Fill 40 16 16 16 $skin 10 0.12; Fill 40 16 16 8 $shirt 11 0.18
Fill 32 48 16 16 $skin 12 0.12; Fill 32 48 16 8 $shirt 13 0.18
# legs (0,16) and (16,48): trousers, boots below
Fill 0 16 16 16 $trousers 14 0.18; Fill 0 28 16 4 $boot 15 0.2; Fill 8 16 4 4 $boot 15 0.2
Fill 16 48 16 16 $trousers 16 0.18; Fill 16 60 16 4 $boot 17 0.2; Fill 24 48 4 4 $boot 17 0.2
New-Item -ItemType Directory -Force "$tex\entity" | Out-Null
$b.Save("$tex\entity\bandit.png", [System.Drawing.Imaging.ImageFormat]::Png)

# the spawn egg: the vanilla pillager egg recoloured to dull brown and blood red
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
$entry = $zip.GetEntry("assets/minecraft/textures/item/pillager_spawn_egg.png")
$s = $entry.Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close(); $zip.Dispose()
$egg = New-Object System.Drawing.Bitmap($ms)
$out = New-Object System.Drawing.Bitmap($egg.Width, $egg.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $egg.Height; $y++) { for ($x = 0; $x -lt $egg.Width; $x++) {
  $c = $egg.GetPixel($x, $y); if ($c.A -eq 0) { continue }
  $l = ($c.R * 0.3 + $c.G * 0.59 + $c.B * 0.11) / 255.0
  $spot = $c.R -gt $c.G + 10 -or $c.B -gt $c.G + 10
  $t = if ($spot) { C "#8A2A22" } else { C "#7A5A3C" }
  $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, [Math]::Min(255, [int]($t.R * $l * 1.6)), [Math]::Min(255, [int]($t.G * $l * 1.6)), [Math]::Min(255, [int]($t.B * $l * 1.6))))
} }
$out.Save("$tex\item\bandit_spawn_egg.png", [System.Drawing.Imaging.ImageFormat]::Png)
