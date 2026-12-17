# Modular tool textures and models (smithing/ModularTools), cut from the vanilla tools: the head halves are the
# vanilla pickaxe's and axe's metal on one side of the handle's line (x + y <= 15; the right half is the left mirrored
# across that line), recoloured by lightness into each metal; the handle is the vanilla tool's wood (bone recoloured),
# a wrap is bands over the grip. The tool's look (items/modular_tool.json) is put together from them by its modules.
# Usage: powershell -NoProfile -File tools/texgen/modules.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$assets = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
New-Item -ItemType Directory -Force "$assets\textures\item\module", "$assets\models\item\module", "$assets\items" | Out-Null
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Vanilla($path) {
  $s = $zip.GetEntry("assets/minecraft/textures/$path.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
function IsWood($c) { return ($c.R - $c.B) -gt 25 }
function New16() { return New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb) }
function Save($b, $path) { $b.Save("$assets\textures\item\$path.png", [System.Drawing.Imaging.ImageFormat]::Png) }

# the metals and their tones, from the generated list (MetalCatalog: run gradlew :common:packGen first): every metal
# that makes tools, coloured in five tones dark .. light taken from its own ingot's texture (iron keeps vanilla's own)
function Ingot($ref) {
  $ns, $path = $ref.Split(":")
  if ($ns -eq "minecraft") { return Vanilla "$path" }
  return New-Object System.Drawing.Bitmap("$assets\textures\$path.png")
}
function Palette($src) {
  $all = @()
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $all += $c } } }
  $sorted = $all | Sort-Object { Lum $_ }
  return @(0.04, 0.25, 0.5, 0.75, 0.96) | ForEach-Object { $sorted[[int]($_ * ($sorted.Count - 1))] }
}
$list = Get-Content "$PSScriptRoot\..\..\src\generated\texgen\metals.json" -Raw | ConvertFrom-Json
# wood, for the training weapons: no metal, but a blade, a spear's head and a guard are cut of it too
$list = @($list) + [pscustomobject]@{ id = "wooden"; kind = "wood"; ingot = "minecraft:block/oak_planks"; tint = $null; parts = @("short_sword_blade", "long_sword_blade", "spear_head", "guard") }
. "$PSScriptRoot\tint.ps1"
$metals = [ordered]@{}
foreach ($metal in $list) {
  if ($metal.parts -notcontains "pick_half" -and $metal.id -ne "wooden") { continue }
  $metals[$metal.id] = $(if ($metal.id -eq "iron") { $null } elseif ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) })
}
function Recolour($c, $palette, $min, $max) {
  if ($palette -eq $null) { return $c }
  $t = ((Lum $c) - $min) / [Math]::Max(0.01, $max - $min)
  $n = $palette[[Math]::Min($palette.Count - 1, [int]($t * $palette.Count))]
  if ($n -is [string]) { return C $n }
  return $n
}

# the heads, each kind cut from a vanilla iron tool (or our smith's hammer) as drawn, in the metal's tone (Tint keeps
# every shade): a half is the metal on one side of the handle's line (x + y <= 15), its other side the mirror
#   pick, axe: the vanilla pickaxe's and axe's head; one-sided (a poll shows on the other side when it is alone)
#   hatchet: the axe's blade, its far edge taken off: narrow
#   broad_axe: one piece over both sides: the full blade on one, a broad beard (its root half, mirrored) on the other
#   hammer: one piece: a short heavy block either side of the haft: the iron axe's solid root by the eye, both sides
# weapon blades and heads: drawn on the grid our rusty weapons are drawn on (tools/texgen/generate.ps1 Weapon: a line
# along the diagonal, an edge above it, a guard across it), the metal only (no grip, no pommel), clean: the blade's
# light edge and dark fuller, the guard; outlined as the weapons are
$ironTone = MetalTone (Vanilla "item/iron_ingot")
$weaponSteps = [ordered]@{
  # blades three pixels wide, as a well drawn sword is: the shaded side (b), the body (l), the lit edge (w), a point;
  # outlined. The guard, grip and pommel are the handle's and the guard's own
  hunting_sword = @("under 7 10 bbbb", "axis 6 11 llllll", "edge 6 11 wwwwww", "axis 12 12 w")
  short_sword = @("under 7 11 bbbbb", "axis 6 12 lllllll", "edge 6 11 wwwwww", "axis 13 13 w")
  long_sword = @("under 7 13 bbbbbbb", "axis 6 14 lllllllll", "edge 6 13 wwwwwwww", "axis 15 15 w")
  dagger = @("under 7 9 bbb", "axis 6 10 lllll", "edge 6 9 wwww", "axis 11 11 w")
  spear = @("axis 7 10 gdgd", "under 12 13 bb", "axis 11 14 llll", "edge 11 13 www", "axis 15 15 w")
  # a cudgel: a club end shod in iron - a cap w/ two dark hoops round it, a rounded top. plain, historical
  cudgel = @("crossw 9 -1 0 gd", "crossw 10 -1 0 bl", "crossw 11 -1 0 bl", "crossw 12 -1 0 gd", "crossw 13 -1 0 bl", "axis 14 14 d")
  # a real mace: a heavy plain lump of metal on the end of the haft (no spikes, no fantasy): a collar, a short thick
  # rounded head
  mace = @("px 10 5 g", "px 11 4 g", "px 12 1 b", "px 13 1 l", "px 11 2 b", "px 12 2 l", "px 13 2 w", "px 14 2 l", "px 11 3 d", "px 12 3 b", "px 13 3 l", "px 14 3 b", "px 12 4 d", "px 13 4 d")
  # Moremian makes: a tesak (broad, single-edged, its belly swelling toward the point), a long blade with a deep
  # fuller down it, a spear head with lugs
  hunting_sword_moremia = @("under 7 11 bbbbb", "under2 9 11 ddd", "axis 6 12 lllllll", "edge 6 12 wwwwwww", "axis 13 13 w")
  long_sword_moremia = @("under 7 13 bbbbbbb", "axis 6 14 lddddddll", "edge 6 13 wwwwwwww", "axis 15 15 w")
  spear_moremia = @("axis 7 10 gdgd", "cross 10 -2 2 gdbdg", "under 12 13 bb", "axis 11 14 llll", "edge 11 13 www", "axis 15 15 w")
}
$gridCols = @{ o = "#1A1512"; w = "#C9C5BB"; l = "#A39E92"; b = "#77726A"; d = "#4E4A44"; g = "#3E3A36" }
# the grid in colours of one's own (a grip's wood, a pommel's metal)
function BladeGridCols($steps, $cols, $n = 16) { $saved = $script:gridCols; $script:gridCols = $cols; try { return BladeGrid $steps $n } finally { $script:gridCols = $saved } }
# n: the sheet's size (16 for the inventory, 32 for the large in-hand sheets)
function BladeGrid($steps, $n = 16) {
  $g = New-Object 'char[,]' $n, $n
  for ($r = 0; $r -lt $n; $r++) { for ($c = 0; $c -lt $n; $c++) { $g[$r, $c] = '.' } }
  foreach ($step in $steps) {
    $a = $step -split ' '
    switch ($a[0]) {
      'axis' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { $g[($n - 1 - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } }
      'edge' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { if ($t -le $n - 2) { $g[($n - 2 - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } } }
      'under' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { if ($t -ge 1) { $g[($n - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } } }
      'edge2' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { if ($t -le $n - 3) { $g[($n - 3 - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } } }
      'px' { $g[[int]$a[2], [int]$a[1]] = $a[3][0] }
      'under2' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { if ($t -ge 2) { $g[($n + 1 - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } } }
      'crossw' { $t = [int]$a[1]; for ($k = [int]$a[2]; $k -le [int]$a[3]; $k++) { foreach ($dc in 0, 1) { $rr = $n - 1 - $t + $k; $cc = $t + $k + $dc
                if ($rr -ge 0 -and $rr -lt $n -and $cc -ge 0 -and $cc -lt $n) { $g[$rr, $cc] = $a[4][($k - [int]$a[2]) % $a[4].Length] } } } }
      'cross' { $t = [int]$a[1]; for ($k = [int]$a[2]; $k -le [int]$a[3]; $k++) { $rr = $n - 1 - $t + $k; $cc = $t + $k
                if ($rr -ge 0 -and $rr -lt $n -and $cc -ge 0 -and $cc -lt $n) { $g[$rr, $cc] = $a[4][($k - [int]$a[2]) % $a[4].Length] } } }
    }
  }
  $b = New-Object System.Drawing.Bitmap($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($r = 0; $r -lt $n; $r++) { for ($c = 0; $c -lt $n; $c++) {
    $ch = [string]$g[$r, $c]
    if ($ch -eq '.') {
      foreach ($d in @(@(-1, 0), @(1, 0), @(0, -1), @(0, 1))) {
        $nr = $r + $d[0]; $nc = $c + $d[1]
        if ($nr -ge 0 -and $nr -lt $n -and $nc -ge 0 -and $nc -lt $n -and $g[$nr, $nc] -ne '.') { $ch = 'o'; break }
      }
    }
    if ($ch -ne '.') { $v = $gridCols[$ch]; if ($v -is [string]) { $v = C $v }; $b.SetPixel($c, $r, $v) }
  } }
  return $b
}

$kinds = [ordered]@{ pick = "v:item/iron_pickaxe"; axe = "v:item/iron_axe"; hatchet = "v:item/iron_axe"; broad_axe = "v:item/iron_axe"; hammer = "v:item/iron_axe"; shovel = "v:item/iron_shovel"; hoe = "v:item/iron_hoe"; war_hammer = "compose" }
foreach ($w in $weaponSteps.Keys) { $kinds[$w] = "grid" }
$oneSided = @()                                                  # heads are whole now (a pick, an axe as forged, with its poll)
$partOf = @{ war_hammer = "war_hammer_head"; pick = "pick_half"; axe = "axe_half"; shovel = "shovel_head"; hoe = "hoe_head"; hatchet = "hatchet_blade"; broad_axe = "broad_axe_blade"; hammer = "hammer_head"
  hunting_sword = "hunting_sword_blade"; short_sword = "short_sword_blade"; long_sword = "long_sword_blade"; spear = "spear_head"
  dagger = "dagger_blade"; cudgel = "cudgel_head"; mace = "mace_head"
  hunting_sword_moremia = "moremian_tesak_blade"; long_sword_moremia = "moremian_long_sword_blade"; spear_moremia = "moremian_spear_head" }
# wood is no metal of another colour: the stick's own four tones, no lit edge but grain along the piece
$script:woodTones = $null
function Wooden($pattern) {
  if ($script:woodTones -eq $null) {
    $s = Vanilla "item/stick"; $found = @{}
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $s.GetPixel($x, $y); if ($c.A -ge 128) { $found[$c.ToArgb()] = $c } } }
    $script:woodTones = @($found.Values | Sort-Object { Lum $_ })
  }
  $tones = $script:woodTones; $top = $tones.Count - 1
  $out = New-Object System.Drawing.Bitmap($pattern.Width, $pattern.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $pattern.Height; $y++) { for ($x = 0; $x -lt $pattern.Width; $x++) {
    $c = $pattern.GetPixel($x, $y); if ($c.A -lt 128) { continue }
    $l = Lum $c
    $i = if ($l -lt 0.16) { 0 } elseif ($l -lt 0.5) { $top - 2 } elseif ($l -lt 0.7) { $top - 1 } else { $top }   # outline, shaded side, body, lit side
    if ($i -eq $top -and ($x % 4) -eq 1) { $i-- } elseif ($i -eq ($top - 1) -and ($x % 5) -eq 3) { $i-- }            # the grain
    $out.SetPixel($x, $y, $tones[[Math]::Max(0, $i)])
  } }
  return $out
}
function Made($pattern, $m, $tone) { if ($m -eq "wooden") { return Wooden $pattern }; return Tint $pattern $tone 0.95 }
# whether this head is made of this (of wood only a few are)
function Has($kind, $m) { return $m -ne "wooden" -or (($list | Where-Object { $_.id -eq "wooden" }).parts -contains $partOf[$kind]) }
foreach ($kind in $kinds.Keys) {
  $ref = $kinds[$kind]
  if ($ref -eq "compose") { continue }                                # made of others below (the war hammer)
  $src = if ($ref -eq "grid") { BladeGrid $weaponSteps[$kind] } elseif ($ref.StartsWith("v:")) { Vanilla $ref.Substring(2) } else { Ingot $ref }
  foreach ($m in $metals.Keys) {
    if (-not (Has $kind $m)) { continue }
    $left = New16; $right = New16
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
      $c = $src.GetPixel($x, $y)
      if ($c.A -lt 128 -or (IsWood $c)) { continue }
      if ($ref -eq "grid") { $left.SetPixel($x, $y, $c); continue }                                # a blade: one piece, all of it
      if ($kind -eq "hammer") {
        if (($x + $y) -gt 15 -or ($x + $y) -lt 12) { continue }                                     # the root by the eye only
        $left.SetPixel($x, $y, $c); if (($x + $y) -lt 15) { $right.SetPixel(15 - $y, 15 - $x, $c) }   # a block either side
        continue
      }
      if (($x + $y) -gt 15 -and @("pick", "axe", "hatchet", "shovel", "hoe") -notcontains $kind) { continue }   # pick, axe: the whole vanilla head
      if ($kind -eq "hatchet" -and ($x + $y) -lt 11) { continue }                                  # narrow: the far edge off
      $left.SetPixel($x, $y, $c)
      $mirror = $kind -eq "broad_axe" -and ($x + $y) -ge 9 -and ($x + $y) -lt 15
      if ($mirror) { $right.SetPixel(15 - $y, 15 - $x, $c) }                                         # mirrored across the handle's line
    } }
    $tone = if ($metals[$m] -ne $null) { $metals[$m] } elseif ($ref -eq "grid") { $ironTone } else { $null }   # the grid's greys made iron too
    if ($tone -ne $null) { $left = Made $left $m $tone; $right = Made $right $m $tone }
    $sides = @("left", "right")
    $icon = New16
    if ($oneSided -contains $kind) {
      # the poll (обух): a one-sided head is not a blade floating on the haft: the root of it by the eye shows on the
      # other side too (the half's pixels nearest the handle line, mirrored)
      $pollLeft = New16; $pollRight = New16
      for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
        $c = $left.GetPixel($x, $y); if ($c.A -lt 128 -or ($x + $y) -lt $(if ($kind -eq "pick") { 13 } else { 14 })) { continue }
        $pollLeft.SetPixel($x, $y, $c); if (($x + $y) -lt 15) { $pollRight.SetPixel(15 - $y, 15 - $x, $c) }
      } }
      $sides += "poll_left", "poll_right"
      $other = $pollRight
    } else {
      $other = $right                                                      # a head of one piece: both sides are it
    }
    # the part icon: the head as forged (with its eye and poll, or both its sides)
    for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $left.GetPixel($x, $y); if ($c.A -lt 128) { $c = $other.GetPixel($x, $y) }; if ($c.A -ge 128) { $icon.SetPixel($x, $y, $c) } } }
    $part = $partOf[$kind]
    $own = Join-Path $PSScriptRoot "overrides/item/${m}_$part.png"            # an own icon in overrides wins
    if (Test-Path $own) { Copy-Item $own (Join-Path $assets "textures/item/${m}_$part.png") -Force } else { Save $icon "${m}_$part" }
    # the head in the tool: one piece, as forged (its eye and poll, or both its sides, or the blade)
    Save $icon "module/${kind}_${m}_head"
    Set-Content -Path "$assets\models\item\module\${kind}_${m}_head.json" -Encoding ascii `
      -Value "{ `"parent`": `"minecraft:item/handheld`", `"textures`": { `"layer0`": `"iaf:item/module/${kind}_${m}_head`" } }"
  }
}

# a war hammer (a horseman's hammer, Renaissance): the hammer's face one side, the pick's beak the other
foreach ($m in $metals.Keys) {
  if (-not (Has "war_hammer" $m)) { continue }
  $hammer = New-Object System.Drawing.Bitmap("$assets\textures\item\module\hammer_${m}_head.png")
  $pick = New-Object System.Drawing.Bitmap("$assets\textures\item\module\pick_${m}_head.png")
  $b = New16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = if (($x + $y) -le 15) { $hammer.GetPixel($x, $y) } else { $pick.GetPixel($x, $y) }
    if ($c.A -ge 128) { $b.SetPixel($x, $y, $c) }
  } }
  $hammer.Dispose(); $pick.Dispose()
  Save $b "module/war_hammer_${m}_head"
  Set-Content -Path "$assets\models\item\module\war_hammer_${m}_head.json" -Encoding ascii `
    -Value "{ `"parent`": `"minecraft:item/handheld`", `"textures`": { `"layer0`": `"iaf:item/module/war_hammer_${m}_head`" } }"
  if (-not (Test-Path (Join-Path $PSScriptRoot "overrides/item/${m}_war_hammer_head.png"))) { Save $b "${m}_war_hammer_head" }
}
# stone heads for the start: the vanilla stone tools' own heads (no tint, they're stone already)
$stoneKinds = [ordered]@{ pick = "stone_pickaxe"; axe = "stone_axe"; shovel = "stone_shovel"; hoe = "stone_hoe"; hammer = "stone_axe" }
foreach ($k in $stoneKinds.Keys) {
  $src = Vanilla "item/$($stoneKinds[$k])"
  $b = New16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -lt 128 -or (IsWood $c)) { continue }
    if ($k -eq "hammer") {
      # a hammerstone: the stone axe's solid root by the eye, both sides (as the iron hammer is made)
      if (($x + $y) -gt 15 -or ($x + $y) -lt 12) { continue }
      $b.SetPixel($x, $y, $c); if (($x + $y) -lt 15) { $b.SetPixel(15 - $y, 15 - $x, $c) }
      continue
    }
    $b.SetPixel($x, $y, $c) } }
  Save $b "module/${k}_stone_head"; Save $b "stone_${k}_head"
  Set-Content -Path "$assets\models\item\module\${k}_stone_head.json" -Encoding ascii `
    -Value "{ `"parent`": `"minecraft:item/handheld`", `"textures`": { `"layer0`": `"iaf:item/module/${k}_stone_head`" } }"
}

# flint heads: the stone ones in vanilla flint's own tones, light by light (no tint, flint is no metal)
$flintKinds = @("pick", "axe", "hoe", "hammer")
$fl = Vanilla "item/flint"; $found = @{}
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $fl.GetPixel($x, $y); if ($c.A -ge 128) { $found[$c.ToArgb()] = $c } } }
$flintTones = @($found.Values | Sort-Object { Lum $_ })
foreach ($k in $flintKinds) {
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\${k}_stone_head.png")
  $lo = 1.0; $hi = 0.0
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $l = Lum $c; $lo = [Math]::Min($lo, $l); $hi = [Math]::Max($hi, $l) } } }
  $b = New16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -lt 128) { continue }
    # a lone dark line (the handle's outline in the vanilla hoe) is no part of the head
    if ((Lum $c) -lt 0.12) { $lit = $false; foreach ($d in @(@(1,0),@(-1,0),@(0,1),@(0,-1))) { $n = $src.GetPixel([Math]::Min(15,[Math]::Max(0,$x+$d[0])), [Math]::Min(15,[Math]::Max(0,$y+$d[1]))); if ($n.A -ge 128 -and (Lum $n) -ge 0.12) { $lit = $true } }; if (-not $lit) { continue } }
    $r = if ($hi -gt $lo) { (( Lum $c) - $lo) / ($hi - $lo) } else { 0.5 }
    $r = [Math]::Pow($r, 1.7)   # flint is mostly dark, the light only on the edges
    $b.SetPixel($x, $y, $flintTones[[int][Math]::Round($r * ($flintTones.Count - 1))]) } }
  $src.Dispose()
  Save $b "module/${k}_flint_head"; Save $b "flint_${k}_head"
  Set-Content -Path "$assets\models\item\module\${k}_flint_head.json" -Encoding ascii `
    -Value "{ `"parent`": `"minecraft:item/handheld`", `"textures`": { `"layer0`": `"iaf:item/module/${k}_flint_head`" } }"
}

# handles, in two makes, by what is on them:
#   under a tool's head (a pick, an axe, a hammer, a spear, a mace): the vanilla stick itself (its own pixels and
#   tones), cut at the head; a short handle only its upper part, its foot showing end grain; bone and metal rods the
#   same stick recoloured by lightness
#   under a blade: a grip on the blades' grid, two pixels wide, darker wood with a lit side, and a pommel at its foot (a
#   short grip), or a longer grip to the corner (a common handle: a hand-and-a-half hilt)
# a wrap is bands wound round the lower grip.
$stick = Vanilla "item/stick"
$tones = @(); for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $stick.GetPixel($x, $y); if ($c.A -ge 128) { $tones += $c } } }
$tones = $tones | Sort-Object { Lum $_ }
$smin = Lum $tones[0]; $smax = Lum $tones[-1]
$dark = $tones[[int][Math]::Floor(0.1 * ($tones.Count - 1))]; $mid = $tones[[int][Math]::Floor(0.5 * ($tones.Count - 1))]; $light = $tones[[int][Math]::Floor(0.9 * ($tones.Count - 1))]
$deep = [System.Drawing.Color]::FromArgb(255, [int]($dark.R * 0.7), [int]($dark.G * 0.7), [int]($dark.B * 0.7))
$ironTones = @(); $ip = Vanilla "item/iron_pickaxe"; for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $ip.GetPixel($x, $y); if ($c.A -ge 128 -and -not (IsWood $c)) { $ironTones += $c } } }
$ironTones = $ironTones | Sort-Object { Lum $_ }
$cap = $ironTones[[int][Math]::Floor(0.2 * ($ironTones.Count - 1))]; $capLight = $ironTones[[int][Math]::Floor(0.6 * ($ironTones.Count - 1))]
function Col($v) { if ($v -is [string]) { return C $v }; return $v }
# the stick's pixels (x, y), cut at the head (x <= 12)
$stickPx = @(); for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -le 12; $x++) { if ($stick.GetPixel($x, $y).A -ge 128) { $stickPx += , @($x, $y) } } }
function Tone4($palette, $c) { if ($palette -eq $null) { return $c }; return Recolour $c $palette $smin $smax }
$wraps = [ordered]@{ none = $null; leather = @("#3A2416", "#5E3A22"); string = @("#A8A49A", "#E0DCD0") }
# each handle: its length (short starts higher up), the stick's tones recoloured (null: the stick's own)
$handles = [ordered]@{}
$handles["handle"] = @{ short = $false; palette = $null }
$handles["short_handle"] = @{ short = $true; palette = $null }
$handles["bone"] = @{ short = $true; palette = @("#8A8270", "#A8A08A", "#D8D2BE", "#F2EFE2") }
foreach ($metal in $list) {
  $tone = if ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  if ($metal.parts -contains "rod") {
    $handles["$($metal.id)_rod"] = @{ short = $false; palette = @((Hsl2Rgb $tone.hue ($tone.sat * 0.6) ($tone.light * 0.42) 255),
      (Hsl2Rgb $tone.hue ($tone.sat * 0.6) ($tone.light * 0.6) 255), (Hsl2Rgb $tone.hue ($tone.sat * 0.7) ($tone.light * 0.85) 255),
      (Hsl2Rgb $tone.hue ($tone.sat * 0.7) ([Math]::Min(0.92, $tone.light * 1.12)) 255)) }
  }
  if ($metal.parts -contains "wire" -and $metal.parts -notcontains "chains") {
    $wraps["$($metal.id)_wire"] = @((Hsl2Rgb $tone.hue ($tone.sat * 0.6) ($tone.light * 0.55) 255), (Hsl2Rgb $tone.hue ($tone.sat * 0.7) ([Math]::Min(0.9, $tone.light * 0.95)) 255))
  }
}
function ToolHandle($h, $w) {
  $b = New16; $spec = $handles[$h]
  foreach ($p in $stickPx) {
    $x = $p[0]; $y = $p[1]; $u = $y - $x
    if ($spec.short -and $u -gt 4) { continue }                                  # a short handle: only its upper part
    $c = Tone4 $spec.palette $stick.GetPixel($x, $y)
    $low = if ($spec.short) { 1 } else { 7 }; $high = $low + 4                    # the grip, where a wrap goes
    if ($wraps[$w] -ne $null -and $u -ge $low -and $u -le $high) { $c = Col $wraps[$w][(($x + $y) % 2)] }
    $b.SetPixel($x, $y, $c)
  }
  if ($spec.short) { foreach ($p in $stickPx) { if (($p[1] - $p[0]) -ge 3 -and ($p[1] - $p[0]) -le 4) { $b.SetPixel($p[0], $p[1], (Tone4 $spec.palette $dark)) } } }   # end grain
  return $b
}
# a blade's grip on the blades' grid (t along the blade's line): wood two pixels wide, a pommel at its foot
function BladeHandle($h, $w) {
  $spec = $handles[$h]
  $from = if ($spec.short) { 2 } else { 0 }
  $steps = @("axis $from 5 " + ("m" * (6 - $from)), "under $([Math]::Max(1, $from)) 5 " + ("k" * (6 - [Math]::Max(1, $from))))
  if ($spec.short) { $steps += "axis 0 1 pp", "under 1 1 q", "edge 0 1 q" }       # the pommel, a knob of metal
  $grid = BladeGridCols $steps @{ o = "#1A1512"; m = (Tone4 $spec.palette $mid); k = (Tone4 $spec.palette $dark); p = $capLight; q = $cap }
  if ($wraps[$w] -ne $null) {
    for ($t = $from + 1; $t -le 4; $t++) { $grid.SetPixel($t, 15 - $t, (Col $wraps[$w][1])); $grid.SetPixel($t, 16 - $t, (Col $wraps[$w][0])) }
  }
  return $grid
}
function SaveModel($name) {
  Set-Content -Path "$assets\models\item\module\$name.json" -Encoding ascii `
    -Value "{ `"parent`": `"minecraft:item/handheld`", `"textures`": { `"layer0`": `"iaf:item/module/$name`" } }"
}
foreach ($h in $handles.Keys) { foreach ($w in $wraps.Keys) {
  $name = if ($w -eq "none") { "handle_$h" } else { "handle_${h}_$w" }
  Save (ToolHandle $h $w) "module/$name"; SaveModel $name
  Save (BladeHandle $h $w) "module/${name}_blade"; SaveModel "${name}_blade"
} }
# the carved handles' own icons, and a wedge: a short taper of the stick's wood, its broad end up
Copy-Item "$assets\textures\item\module\handle_handle.png" "$assets\textures\item\tool_handle.png" -Force
Copy-Item "$assets\textures\item\module\handle_short_handle.png" "$assets\textures\item\short_handle.png" -Force
$wedge = New16
for ($r = 0; $r -lt 6; $r++) { $half = [Math]::Floor(($r + 1) / 2); for ($dx = -$half; $dx -le $half; $dx++) {
  $c = if ($dx -eq -$half) { $light } elseif ($dx -eq $half) { $deep } else { $mid }; $wedge.SetPixel(8 + $dx, 11 - $r, $c) } }
for ($dx = -3; $dx -le 3; $dx++) { $wedge.SetPixel(8 + $dx, 5, $dark) }
Save $wedge "wedge"

# the haft: a long handle that makes the tool a polearm. Everywhere (in the inventory, on the bench, in the hand) the
# same long sheet (32 px): the head on a shaft twice as long, an iron collar under the head and a cap at the foot, a
# wrap round the lower grip
New-Item -ItemType Directory -Force "$assets\textures\item\module\pole" | Out-Null
foreach ($w in $wraps.Keys) {
  $p = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($x = 1; $x -le 24; $x++) {
    $y = 31 - $x
    $p.SetPixel($x, $y - 1, $(if ($x % 3 -eq 0) { $mid } else { $light }))
    $p.SetPixel($x, $y, $(if ($x % 4 -eq 1) { $dark } else { $mid }))
    if ($x -lt 24) { $p.SetPixel($x + 1, $y, $dark) }
    if ($wraps[$w] -ne $null -and $x -ge 5 -and $x -le 11) {
      $band = Col $wraps[$w][$x % 2]; $p.SetPixel($x, $y - 1, $band); $p.SetPixel($x, $y, $band); $p.SetPixel($x + 1, $y, (Col $wraps[$w][0]))
    }
  }
  foreach ($x in 21, 22) { $y = 31 - $x; $p.SetPixel($x, $y - 1, $capLight); $p.SetPixel($x, $y, $cap); $p.SetPixel($x + 1, $y, $cap) }   # collar
  $p.SetPixel(0, 31, $cap); $p.SetPixel(1, 31, $cap); $p.SetPixel(0, 30, $capLight); $p.SetPixel(1, 30, $cap)                          # foot cap
  $pname = if ($w -eq "none") { "haft" } else { "haft_$w" }
  $p.Save("$assets\textures\item\module\pole\$pname.png", [System.Drawing.Imaging.ImageFormat]::Png)
}
Copy-Item "$assets\textures\item\module\pole\haft.png" "$assets\textures\item\haft.png" -Force   # the haft alone: as long as it is
foreach ($k in $stoneKinds.Keys) {
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\${k}_stone_head.png")
  $p = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $p.SetPixel($x + 16, $y, $c) } } }
  $src.Dispose()
  $p.Save("$assets\textures\item\module\pole\${k}_stone_head.png", [System.Drawing.Imaging.ImageFormat]::Png)
}
foreach ($k in $flintKinds) {
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\${k}_flint_head.png")
  $p = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $p.SetPixel($x + 16, $y, $c) } } }
  $src.Dispose()
  $p.Save("$assets\textures\item\module\pole\${k}_flint_head.png", [System.Drawing.Imaging.ImageFormat]::Png)
}
foreach ($k in $kinds.Keys) { foreach ($m in $metals.Keys) {
  if (-not (Has $k $m)) { continue }
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\${k}_${m}_head.png")
  $p = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $p.SetPixel($x + 16, $y, $c) } } }
  $src.Dispose()
  $p.Save("$assets\textures\item\module\pole\${k}_${m}_head.png", [System.Drawing.Imaging.ImageFormat]::Png)
} }

# swords n daggers, LOTR style: each kind its own proportions, not one grid for all. t runs along the diagonal from
# the bottom-left corner; P where the pommel sits, G the guard, T the point. two sheets each:
#   16 px for the inventory (the long sword reaches the corner, the dagger's barely half way)
#   32 px "large" for the hand (like our polearms): blade twice as long, the SAME width (3 px) -> long n slim, not a plank
# blade: the shaded side (b), the body (l), the lit edge (w), a point; a hunting sword is one-edged (a thick dark back);
# a tesak swells toward the point; the moremian long sword has a fuller down it.
$swords = [ordered]@{
  long_sword            = @{ s = @(0, 4, 15); l = @(0, 8, 31); style = "plain" }
  short_sword           = @{ s = @(1, 5, 13); l = @(3, 10, 26); style = "plain" }
  hunting_sword         = @{ s = @(1, 5, 13); l = @(3, 10, 26); style = "oneedge" }
  dagger                = @{ s = @(3, 6, 11); l = @(7, 13, 22); style = "plain" }
  hunting_sword_moremia = @{ s = @(1, 5, 13); l = @(3, 10, 27); style = "tesak" }
  long_sword_moremia    = @{ s = @(0, 4, 15); l = @(0, 8, 31); style = "fuller" }
}
function Rep($ch, $count) { if ($count -le 0) { return "" }; return ([string]$ch) * $count }
function Run($op, $from, $to, $ch) { if ($to -lt $from) { return $null }; return "$op $from $to $(Rep $ch ($to - $from + 1))" }
function BladeSteps($pos, $style) {
  $g = $pos[1]; $t = $pos[2]; $steps = @()
  $body = if ($style -eq "fuller") { "l" + (Rep "d" ($t - $g - 3)) + "l" } else { Rep "l" ($t - $g - 1) }
  $steps += "axis $($g + 1) $($t - 1) $body"
  $steps += "axis $t $t w"
  $steps += (Run "edge" ($g + 1) ($t - 2) "w")
  if ($style -eq "oneedge") {
    $steps += (Run "under" ($g + 2) ($t - 2) "d")                      # the back: thick, straight, dark
  } else {
    $steps += (Run "under" ($g + 2) ($t - 3) "b")
  }
  if ($style -eq "tesak") { $steps += (Run "edge2" ([int](($g + $t) / 2)) ($t - 3) "w"); $steps[2] = (Run "edge" ($g + 1) ($t - 2) "l") }
  return $steps | Where-Object { $_ -ne $null }
}
function GuardSteps($pos, $n) { $g = $pos[1]; if ($n -eq 16) { return @("crossw $g -2 2 dbbbd") }; return @("crossw $g -4 4 dbbblbbbd") }
$bladeTone = @{}; foreach ($m in $metals.Keys) { $bladeTone[$m] = $(if ($metals[$m] -ne $null) { $metals[$m] } else { $ironTone }) }
New-Item -ItemType Directory -Force "$assets\textures\item\module\large" | Out-Null
$largeBase = @'
{ "parent": "minecraft:item/handheld",
  "display": {
    "thirdperson_righthand": { "rotation": [0, -90, 55], "translation": [0, 6.0, 1.0], "scale": [1.35, 1.35, 1.35] },
    "thirdperson_lefthand": { "rotation": [0, 90, -55], "translation": [0, 6.0, 1.0], "scale": [1.35, 1.35, 1.35] },
    "firstperson_righthand": { "rotation": [0, -90, 25], "translation": [1.13, 4.6, 1.13], "scale": [1.08, 1.08, 1.08] },
    "firstperson_lefthand": { "rotation": [0, 90, -25], "translation": [1.13, 4.6, 1.13], "scale": [1.08, 1.08, 1.08] } } }
'@
Set-Content -Path "$assets\models\item\module\large_base.json" -Value $largeBase -Encoding ascii
function SaveLarge($b, $name) {
  $b.Save("$assets\textures\item\module\large\$name.png", [System.Drawing.Imaging.ImageFormat]::Png)
  Set-Content -Path "$assets\models\item\module\large_$name.json" -Encoding ascii `
    -Value "{ `"parent`": `"iaf:item/module/large_base`", `"textures`": { `"layer0`": `"iaf:item/module/large/$name`" } }"
}
$twine = @((C "#6E5E3A"), (C "#8C7A50"), (C "#A8966A"))
$swordGuards = @(); foreach ($metal in $list) { if ($metal.parts -contains "guard") { $swordGuards += $metal.id } }
foreach ($k in $swords.Keys) {
  $spec = $swords[$k]
  # the blade, in every metal (the inventory head replaces the grid one; its part icon too unless overridden)
  foreach ($m in $metals.Keys) {
    if (-not (Has $k $m)) { continue }
    $small = Made (BladeGrid (BladeSteps $spec.s $spec.style) 16) $m $bladeTone[$m]
    Save $small "module/${k}_${m}_head"; SaveModel "${k}_${m}_head"
    $part = $partOf[$k]
    if (-not (Test-Path (Join-Path $PSScriptRoot "overrides/item/${m}_$part.png"))) { Save $small "${m}_$part" }
    SaveLarge (Made (BladeGrid (BladeSteps $spec.l $spec.style) 32) $m $bladeTone[$m]) "${k}_${m}_head"
  }
  # the guard, where this blade has it
  foreach ($gm in $swordGuards) {
    $tone = if ($gm -eq "iron") { $ironTone } else { $bladeTone[$gm] }
    if ($tone -eq $null) { $tone = $ironTone }
    Save (Made (BladeGrid (GuardSteps $spec.s 16) 16) $gm $tone) "module/guard_${gm}_$k"; SaveModel "guard_${gm}_$k"
    SaveLarge (Made (BladeGrid (GuardSteps $spec.l 32) 32) $gm $tone) "guard_${gm}_$k"
  }
  # grips: a short grip ends in a pommel; a common handle is a longer, hand-and-a-half grip; wraps bands round it
  foreach ($h in $handles.Keys) { foreach ($w in $wraps.Keys) {
    foreach ($size in 16, 32) {
      $pos = if ($size -eq 16) { $spec.s } else { $spec.l }
      $P = $pos[0]; $G = $pos[1]; $knob = if ($size -eq 16) { 1 } else { 2 }
      $short = $handles[$h].short
      $from = if ($short) { $P + $knob } else { [Math]::Max(0, $P - $knob) }
      $steps = @((Run "axis" $from ($G - 1) "m"), (Run "under" ([Math]::Max(1, $from)) ($G - 1) "k"))
      $pommelAt = if ($short) { $P } else { $from - $knob }
      if ($pommelAt -ge 0) { $steps += (Run "axis" $pommelAt ($pommelAt + $knob - 1) "p"); $steps += (Run "under" ([Math]::Max(1, $pommelAt)) ($pommelAt + $knob - 1) "q"); if ($size -eq 32) { $steps += (Run "edge" $pommelAt ($pommelAt + 1) "q") } }
      $cols = @{ o = "#1A1512"; m = (Tone4 $handles[$h].palette $mid); k = (Tone4 $handles[$h].palette $dark); p = $capLight; q = $cap }
      $grid = BladeGridCols ($steps | Where-Object { $_ -ne $null }) $cols $size
      if ($wraps[$w] -ne $null) {
        for ($t = $from + $knob - 1; $t -le $G - 2; $t++) { if ($t -lt 1) { continue }; $grid.SetPixel($t, $size - 1 - $t, (Col $wraps[$w][1 - ($t % 2)])); $grid.SetPixel($t, $size - $t, (Col $wraps[$w][0])) }
      }
      $name = $(if ($w -eq "none") { "handle_$h" } else { "handle_${h}_$w" }) + "_$k"
      if ($size -eq 16) { Save $grid "module/$name"; SaveModel $name } else { SaveLarge $grid $name }
    }
  } }
  # bindings on the grip: a lashing just under the guard, rivet heads through it (the tang's pins)
  foreach ($size in 16, 32) {
    $pos = if ($size -eq 16) { $spec.s } else { $spec.l }; $G = $pos[1]
    $lash = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    foreach ($t in @(($G - 1), ($G - 2))) { if ($t -lt 1) { continue }; $lash.SetPixel($t, $size - 1 - $t, $twine[2]); $lash.SetPixel($t, $size - $t, $twine[0]); if ($t -le $size - 2) { $lash.SetPixel($t, $size - 2 - $t, $twine[1]) } }
    if ($size -eq 16) { Save $lash "module/binding_lashing_$k"; SaveModel "binding_lashing_$k" } else { SaveLarge $lash "binding_lashing_$k" }
    foreach ($metal in $list) {
      if ($metal.parts -notcontains "nails") { continue }
      $tone = if ($metal.id -eq "iron") { $ironTone } elseif ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
      $headCol = Hsl2Rgb $tone.hue ($tone.sat * 0.8) ([Math]::Min(0.95, $tone.light * 1.25)) 255
      $riv = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
      $at = if ($size -eq 16) { @(($G - 2)) } else { @(($G - 2), ($G - 5)) }
      foreach ($t in $at) { if ($t -ge 1) { $riv.SetPixel($t, $size - 1 - $t, $headCol) } }
      $rn = "binding_rivets_$($metal.id)_$k"
      if ($size -eq 16) { Save $riv "module/$rn"; SaveModel $rn } else { SaveLarge $riv $rn }
    }
    $none = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    if ($size -eq 16) { Save $none "module/binding_wedge_$k"; SaveModel "binding_wedge_$k" } else { SaveLarge $none "binding_wedge_$k" }
  }
}

# guards: a stout cross bar, two pixels thick, over a short grip under a blade, in each metal's tone; its icon the same
$guardMetals = @(); foreach ($metal in $list) { if ($metal.parts -contains "guard") { $guardMetals += $metal } }
foreach ($metal in $guardMetals) {
  $tone = if ($metal.id -eq "iron") { $ironTone } elseif ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  $g = Made (BladeGrid @("crossw 5 -2 2 blllb")) $metal.id $tone
  Save $g "module/guard_$($metal.id)"; SaveModel "guard_$($metal.id)"
  $own = Join-Path $PSScriptRoot "overrides/item/$($metal.id)_guard.png"
  if (Test-Path $own) { Copy-Item $own (Join-Path $assets "textures/item/$($metal.id)_guard.png") -Force }
  else { Save (Made (BladeGrid @("crossw 7 -3 3 bllwllb")) $metal.id $tone) "$($metal.id)_guard" }
}

# bindings, where head and handle meet, in the two makes:
#   tool: a lashing of twine wound just under the head; a wedge's fresh end in the top of the eye; rivet heads below
#   the head (a socket)
#   blade: a lashing round the grip under the guard; rivet heads through the grip (the tang's pins)
$twine = @((C "#6E5E3A"), (C "#8C7A50"), (C "#A8966A"))
$bindings = [ordered]@{}
$b = New16; foreach ($p in $stickPx) { $u = $p[1] - $p[0]; if ($u -ge -2 -and $u -le -1) { $b.SetPixel($p[0], $p[1], $twine[(($p[0] + $p[1]) % 3)]) } }
$t2 = New16; foreach ($t in 4, 5) { $t2.SetPixel($t, 15 - $t, $twine[2]); $t2.SetPixel($t, 16 - $t, $twine[0]); $t2.SetPixel($t, 14 - $t, $twine[1]) }
$bindings["lashing"] = @($b, $t2)
$b = New16; $top = $stickPx | Sort-Object { $_[1] - $_[0] } | Select-Object -First 2
foreach ($p in $top) { $b.SetPixel($p[0], $p[1], (C "#D8C090")) }
$bindings["wedge"] = @($b, (New16))
foreach ($metal in $list) {
  if ($metal.parts -notcontains "nails") { continue }
  $tone = if ($metal.id -eq "iron") { $ironTone } elseif ($metal.tint) { HexTone $metal.tint } else { MetalTone (Ingot $metal.ingot) }
  $head = Hsl2Rgb $tone.hue ($tone.sat * 0.8) ([Math]::Min(0.95, $tone.light * 1.25)) 255
  $b = New16; foreach ($p in $stickPx) { $u = $p[1] - $p[0]; if (($u -eq -4 -or $u -eq -6) -and ($p[0] + $p[1]) -eq 15) { $b.SetPixel($p[0], $p[1], $head) } }
  $t2 = New16; foreach ($t in 3, 4) { $t2.SetPixel($t, 15 - $t, $head) }
  $bindings["rivets_$($metal.id)"] = @($b, $t2)
}
foreach ($k in $bindings.Keys) {
  Save $bindings[$k][0] "module/binding_$k"; SaveModel "binding_$k"
  Save $bindings[$k][1] "module/binding_${k}_blade"; SaveModel "binding_${k}_blade"
}

# rust: iron n steel heads/guards gone rusty (for bandits' n mobs' junk). same pixels, recoloured: most of it rust
# brown by its own lightness, patches of dark pitted metal left; the outline stays. re-forging cleans it in game.
function RustHash($x, $y, $s) { $h = [Math]::Sin($x * 12.9898 + $y * 78.233 + $s * 37.719) * 43758.5453; return $h - [Math]::Floor($h) }
$rustTones = @((C "#2E1A12"), (C "#4E2A18"), (C "#6E3A20"), (C "#8E4E28"), (C "#A8673A"))
function Rusty($src, $seed) {
  $b = New-Object System.Drawing.Bitmap($src.Width, $src.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
    $c = $src.GetPixel($x, $y); if ($c.A -lt 128) { continue }
    $l = Lum $c
    if ($l -lt 0.16) { $b.SetPixel($x, $y, $c); continue }                         # the outline
    if ((RustHash $x $y $seed) -lt 0.3) {
      $g = [int](45 + 70 * $l); $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $g, $g - 4, $g - 8)); continue   # pitted metal
    }
    $b.SetPixel($x, $y, $rustTones[[Math]::Min(4, [int][Math]::Floor($l * 5.2))])
  } }
  return $b
}
$rustMetals = @($metals.Keys | Where-Object { $_ -eq "iron" -or $_ -eq "steel" })
foreach ($k in $kinds.Keys) { foreach ($m in $rustMetals) {
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\${k}_${m}_head.png"); $r = Rusty $src 1; $src.Dispose()
  Save $r "module/${k}_${m}_head_rusty"; SaveModel "${k}_${m}_head_rusty"
  $p = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $r.GetPixel($x, $y); if ($c.A -ge 128) { $p.SetPixel($x + 16, $y, $c) } } }
  $p.Save("$assets\textures\item\module\pole\${k}_${m}_head_rusty.png", [System.Drawing.Imaging.ImageFormat]::Png)
  # the loose part: its icon rusty when it's rusted (the item def picks it by the iaf:rusted component)
  $part = "${m}_$($partOf[$k])"
  $icon = New-Object System.Drawing.Bitmap("$assets\textures\item\$part.png"); Save (Rusty $icon 2) "${part}_rusty"; $icon.Dispose()
  Set-Content -Path "$assets\models\item\${part}_rusty.json" -Encoding ascii -Value "{ `"parent`": `"minecraft:item/handheld`", `"textures`": { `"layer0`": `"iaf:item/${part}_rusty`" } }"
  Set-Content -Path "$assets\items\$part.json" -Encoding ascii -Value "{ `"model`": { `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:rusted`", `"cases`": [ { `"when`": true, `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/${part}_rusty`" } } ], `"fallback`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/$part`" } } }"
} }
# the swords' own sheets (16 n large) rusty too: blades n their guards
foreach ($k in $swords.Keys) {
  foreach ($m in $rustMetals) {
    $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\large\${k}_${m}_head.png"); SaveLarge (Rusty $src 1) "${k}_${m}_head_rusty"; $src.Dispose()
  }
  foreach ($gm in $swordGuards) { if ($rustMetals -notcontains $gm) { continue }
    $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\guard_${gm}_$k.png"); Save (Rusty $src 3) "module/guard_${gm}_${k}_rusty"; $src.Dispose(); SaveModel "guard_${gm}_${k}_rusty"
    $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\large\guard_${gm}_$k.png"); SaveLarge (Rusty $src 3) "guard_${gm}_${k}_rusty"; $src.Dispose()
  }
}
# a rusty iron ingot: our iron ingot, rusty (it bakes back to plain iron in the forge, a bit worse for it)
$ingot = New-Object System.Drawing.Bitmap("$assets\textures\item\iron_ingot.png"); Save (Rusty $ingot 5) "rusty_iron_ingot"; $ingot.Dispose()
foreach ($metal in $guardMetals) { if ($rustMetals -notcontains $metal.id) { continue }
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\module\guard_$($metal.id).png"); Save (Rusty $src 3) "module/guard_$($metal.id)_rusty"; $src.Dispose()
  SaveModel "guard_$($metal.id)_rusty"
  $part = "$($metal.id)_guard"
  $icon = New-Object System.Drawing.Bitmap("$assets\textures\item\$part.png"); Save (Rusty $icon 4) "${part}_rusty"; $icon.Dispose()
  Set-Content -Path "$assets\models\item\${part}_rusty.json" -Encoding ascii -Value "{ `"parent`": `"minecraft:item/generated`", `"textures`": { `"layer0`": `"iaf:item/${part}_rusty`" } }"
  Set-Content -Path "$assets\items\$part.json" -Encoding ascii -Value "{ `"model`": { `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:rusted`", `"cases`": [ { `"when`": true, `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/${part}_rusty`" } } ], `"fallback`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/$part`" } } }"
}

# the long sheets' models: held as a handheld tool, twice as large in the hand; in the inventory the whole sheet
$poleBase = @'
{ "parent": "minecraft:item/handheld",
  "display": {
    "thirdperson_righthand": { "rotation": [0, -90, 55], "translation": [0, 7.5, 1.5], "scale": [1.7, 1.7, 0.85] },
    "thirdperson_lefthand": { "rotation": [0, 90, -55], "translation": [0, 7.5, 1.5], "scale": [1.7, 1.7, 0.85] },
    "firstperson_righthand": { "rotation": [0, -90, 25], "translation": [1.13, 6.2, 1.13], "scale": [1.36, 1.36, 0.68] },
    "firstperson_lefthand": { "rotation": [0, 90, -25], "translation": [1.13, 6.2, 1.13], "scale": [1.36, 1.36, 0.68] } } }
'@
Set-Content -Path "$assets\models\item\module\pole_base.json" -Value $poleBase -Encoding ascii
Get-ChildItem "$assets\textures\item\module\pole" -Filter *.png | ForEach-Object {
  Set-Content -Path "$assets\models\item\module\pole_$($_.BaseName).json" -Encoding ascii `
    -Value "{ `"parent`": `"iaf:item/module/pole_base`", `"textures`": { `"layer0`": `"iaf:item/module/pole/$($_.BaseName)`" } }"
}
$zip.Dispose()

# the tool's look: its handle (by its wrap, and by the head: a blade's grip or a tool's stick), its head, its binding
# (by the head too), its guard; on a haft, everywhere, the long sheet
function Model($m) { return "{ `"type`": `"minecraft:model`", `"model`": `"iaf:item/module/$m`" }" }
$empty = "{ `"type`": `"minecraft:empty`" }"
function Pick($component, $cases, $fallback = $empty) {
  return "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:$component`", `"cases`": [ " + ($cases -join ", ") + " ], `"fallback`": $fallback }"
}
$bladeKinds = @("hunting_sword", "short_sword", "long_sword", "dagger", "hunting_sword_moremia", "long_sword_moremia")
$bladeKeys = @(); foreach ($k in $bladeKinds) { foreach ($m in $metals.Keys) { if (Has $k $m) { $bladeKeys += "`"$($k -replace '_moremia$', '_moremia')_$m`"" } } }
# a model by the head: the blade make for blades, the tool make for the rest
function ByHead($make) {
  return "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:head_left`", `"cases`": [ { `"when`": [ " + ($bladeKeys -join ", ") + " ], `"model`": $(& $make '_blade') } ], `"fallback`": $(& $make '') }"
}
function Handles($wrap, $suffix) {
  $cases = @()
  foreach ($h in $handles.Keys) { $cases += "{ `"when`": `"$h`", `"model`": $(Model $(if ($wrap) { "handle_${h}_$wrap$suffix" } else { "handle_$h$suffix" })) }" }
  $cases += "{ `"when`": `"stick`", `"model`": $(Model $(if ($wrap) { "handle_handle_$wrap$suffix" } else { "handle_handle$suffix" })) }"   # an older tool's stick
  return Pick "handle" $cases
}
function ByWrap($make) {
  $cases = @(); foreach ($w in $wraps.Keys) { if ($w -ne "none") { $cases += "{ `"when`": `"$w`", `"model`": $(& $make $w) }" } }
  return "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:wrap`", `"cases`": [ " + ($cases -join ", ") + " ], `"fallback`": $(& $make $null) }"
}
function Heads($prefix) {
  $cases = @(); foreach ($k in $kinds.Keys) { foreach ($m in $metals.Keys) { if (-not (Has $k $m)) { continue }; $cases += "{ `"when`": `"${k}_$m`", `"model`": $(Model "$prefix${k}_${m}_head") }" } }
  foreach ($k in $stoneKinds.Keys) { $cases += "{ `"when`": `"${k}_stone`", `"model`": $(Model "$prefix${k}_stone_head") }" }
  foreach ($k in $flintKinds) { $cases += "{ `"when`": `"${k}_flint`", `"model`": $(Model "$prefix${k}_flint_head") }" }
  $rusty = @(); foreach ($k in $kinds.Keys) { foreach ($m in $rustMetals) { $rusty += "{ `"when`": `"${k}_$m`", `"model`": $(Model "$prefix${k}_${m}_head_rusty") }" } }
  # a rusty head (iaf:head_rust) its rusty look, else the clean one
  return "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:head_rust`", `"cases`": [ { `"when`": true, `"model`": $(Pick "head_left" $rusty) } ], `"fallback`": $(Pick "head_left" $cases) }"
}
$guardCases = @(); foreach ($metal in $guardMetals) { $guardCases += "{ `"when`": `"guard_$($metal.id)`", `"model`": $(Model "guard_$($metal.id)") }" }
$guardRusty = @(); foreach ($metal in $guardMetals) { if ($rustMetals -contains $metal.id) { $guardRusty += "{ `"when`": `"guard_$($metal.id)`", `"model`": $(Model "guard_$($metal.id)_rusty") }" } }
$guardModel = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:guard_rust`", `"cases`": [ { `"when`": true, `"model`": $(Pick 'guard' $guardRusty) } ], `"fallback`": $(Pick 'guard' $guardCases) }"
function Bindings($suffix) { $cases = @(); foreach ($k in $bindings.Keys) { $cases += "{ `"when`": `"$k`", `"model`": $(Model "binding_$k$suffix") }" }; return Pick 'binding' $cases }
$handleModel = ByHead { param($s) ByWrap { param($w) Handles $w $s } }
$small = "{ `"type`": `"minecraft:composite`", `"models`": [ $handleModel, $(Heads ''), $(ByHead { param($s) Bindings $s }), $guardModel ] }"
$long = "{ `"type`": `"minecraft:composite`", `"models`": [ $(ByWrap { param($w) Model $(if ($w) { "pole_haft_$w" } else { "pole_haft" }) }), $(Heads 'pole_') ] }"
# a sword's look: its own grip, blade, binding n guard for that kind; the large sheets in the hand, 16 px elsewhere
function SwordModel($k, $m, $prefix) {
  $handle = ByWrap { param($w)
    $cases = @(); foreach ($h in $handles.Keys) { $cases += "{ `"when`": `"$h`", `"model`": $(Model "$prefix$(if ($w) { "handle_${h}_$w" } else { "handle_$h" })_$k") }" }
    $cases += "{ `"when`": `"stick`", `"model`": $(Model "$prefix$(if ($w) { "handle_handle_$w" } else { "handle_handle" })_$k") }"
    Pick "handle" $cases }
  $clean = Model "$prefix${k}_${m}_head"
  $head = if ($rustMetals -contains $m) { "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:head_rust`", `"cases`": [ { `"when`": true, `"model`": $(Model "$prefix${k}_${m}_head_rusty") } ], `"fallback`": $clean }" } else { $clean }
  $bcases = @(); foreach ($b in $bindings.Keys) { $bcases += "{ `"when`": `"$b`", `"model`": $(Model "${prefix}binding_${b}_$k") }" }
  $gclean = @(); $grust = @()
  foreach ($gm in $swordGuards) {
    $gclean += "{ `"when`": `"guard_$gm`", `"model`": $(Model "${prefix}guard_${gm}_$k") }"
    if ($rustMetals -contains $gm) { $grust += "{ `"when`": `"guard_$gm`", `"model`": $(Model "${prefix}guard_${gm}_${k}_rusty") }" }
  }
  $guard = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:guard_rust`", `"cases`": [ { `"when`": true, `"model`": $(Pick 'guard' $grust) } ], `"fallback`": $(Pick 'guard' $gclean) }"
  return "{ `"type`": `"minecraft:composite`", `"models`": [ $handle, $head, $(Pick 'binding' $bcases), $guard ] }"
}
$swordCases = @()
foreach ($k in $swords.Keys) { foreach ($m in $metals.Keys) {
  if (-not (Has $k $m)) { continue }
  $swordCases += "{ `"when`": `"${k}_$m`", `"model`": { `"type`": `"minecraft:select`", `"property`": `"minecraft:display_context`", `"cases`": [ { `"when`": [ `"gui`", `"ground`", `"fixed`" ], `"model`": $(SwordModel $k $m '') } ], `"fallback`": $(SwordModel $k $m 'large_') } }"
} }
$small = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:head_left`", `"cases`": [ " + ($swordCases -join ", ") + " ], `"fallback`": $small }"
$tool = "{ `"model`": { `"type`": `"minecraft:select`", `"property`": `"minecraft:component`", `"component`": `"iaf:handle`", `"cases`": [ { `"when`": `"haft`", `"model`": $long } ], `"fallback`": $small } }"
# the parts are read off the tool's one assembly component (client PartProperty), by slot
$tool = $tool -replace '"property": "minecraft:component", "component": "iaf:(head|guard)_rust"', '"property": "iaf:part_rust", "slot": "$1"'
$tool = $tool -replace '"property": "minecraft:component", "component": "iaf:head_left"', '"property": "iaf:part", "slot": "head"'
$tool = $tool -replace '"property": "minecraft:component", "component": "iaf:(handle|wrap|binding|guard)"', '"property": "iaf:part", "slot": "$1"'
Set-Content -Path "$assets\items\modular_tool.json" -Value $tool -Encoding ascii
"modules done"
