# Usage: powershell -NoProfile -File tools/texgen/modules.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$assets = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
New-Item -ItemType Directory -Force "$assets\textures\item\part\tool", "$assets\textures\item\part\blade", "$assets\textures\item\part\large", "$assets\textures\item\part\pole", "$assets\models\item\part\tool", "$assets\models\item\part\blade", "$assets\models\item\part\large", "$assets\models\item\part\pole", "$assets\items" | Out-Null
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
$swords = [ordered]@{
  long_sword            = @{ t = 15; l = 31; style = "plain" }
  short_sword           = @{ t = 13; l = 26; style = "plain" }
  hunting_sword         = @{ t = 13; l = 26; style = "oneedge" }
  dagger                = @{ t = 11; l = 22; style = "plain" }
  hunting_sword_moremia = @{ t = 13; l = 27; style = "tesak" }
  long_sword_moremia    = @{ t = 15; l = 31; style = "fuller" }
}
$G = 5; $GL = 10
$iconOf = @{}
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
    $iconOf["${kind}_$m"] = $icon
    if ($swords.Contains($kind)) { continue }
    $own = Join-Path $PSScriptRoot "overrides/item/${m}_$part.png"
    if (Test-Path $own) { Copy-Item $own (Join-Path $assets "textures/item/${m}_$part.png") -Force } else { Save $icon "${m}_$part" }
  }
}
foreach ($m in $metals.Keys) {
  if (-not (Has "war_hammer" $m)) { continue }
  $hammer = $iconOf["hammer_$m"]; $pick = $iconOf["pick_$m"]
  $b = New16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $c = if (($x + $y) -le 15) { $hammer.GetPixel($x, $y) } else { $pick.GetPixel($x, $y) }
    if ($c.A -ge 128) { $b.SetPixel($x, $y, $c) }
  } }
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
  Save $b "stone_${k}_head"
}
# flint heads: the stone ones in vanilla flint's own tones, light by light (no tint, flint is no metal)
$flintKinds = @("pick", "axe", "hoe", "hammer")
$fl = Vanilla "item/flint"; $found = @{}
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $fl.GetPixel($x, $y); if ($c.A -ge 128) { $found[$c.ToArgb()] = $c } } }
$flintTones = @($found.Values | Sort-Object { Lum $_ })
foreach ($k in $flintKinds) {
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\stone_${k}_head.png")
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
  Save $b "flint_${k}_head"
}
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
$wedge = New16
for ($r = 0; $r -lt 6; $r++) { $half = [Math]::Floor(($r + 1) / 2); for ($dx = -$half; $dx -le $half; $dx++) {
  $c = if ($dx -eq -$half) { $light } elseif ($dx -eq $half) { $deep } else { $mid }; $wedge.SetPixel(8 + $dx, 11 - $r, $c) } }
for ($dx = -3; $dx -le 3; $dx++) { $wedge.SetPixel(8 + $dx, 5, $dark) }
Save $wedge "wedge"
function Rep($ch, $count) { if ($count -le 0) { return "" }; return ([string]$ch) * $count }
function Run($op, $from, $to, $ch) { if ($to -lt $from) { return $null }; return "$op $from $to $(Rep $ch ($to - $from + 1))" }
function BladeSteps($pos, $style) {
  $g = $pos[1]; $t = $pos[2]; $steps = @()
  $body = if ($style -eq "fuller") { "l" + (Rep "d" ($t - $g - 3)) + "l" } else { Rep "l" ($t - $g - 1) }
  $steps += "axis $($g + 1) $($t - 1) $body"
  $steps += "axis $t $t w"
  $steps += (Run "edge" ($g + 1) ($t - 2) "w")
  if ($style -eq "oneedge") {
    $steps += (Run "under" ($g + 2) ($t - 2) "d")
  } else {
    $steps += (Run "under" ($g + 2) ($t - 3) "b")
  }
  if ($style -eq "tesak") { $steps += (Run "edge2" ([int](($g + $t) / 2)) ($t - 3) "w"); $steps[2] = (Run "edge" ($g + 1) ($t - 2) "l") }
  return $steps | Where-Object { $_ -ne $null }
}
function GuardSteps($pos, $n) { $g = $pos[1]; if ($n -eq 16) { return @("crossw $g -2 2 dbbbd") }; return @("crossw $g -4 4 dbbblbbbd") }
$bladeTone = @{}; foreach ($m in $metals.Keys) { $bladeTone[$m] = $(if ($metals[$m] -ne $null) { $metals[$m] } else { $ironTone }) }
$largeBase = @'
{ "parent": "minecraft:item/handheld",
  "display": {
    "thirdperson_righthand": { "rotation": [0, -90, 55], "translation": [0, 6.0, 1.0], "scale": [1.35, 1.35, 1.35] },
    "thirdperson_lefthand": { "rotation": [0, 90, -55], "translation": [0, 6.0, 1.0], "scale": [1.35, 1.35, 1.35] },
    "firstperson_righthand": { "rotation": [0, -90, 25], "translation": [1.13, 4.6, 1.13], "scale": [1.08, 1.08, 1.08] },
    "firstperson_lefthand": { "rotation": [0, 90, -25], "translation": [1.13, 4.6, 1.13], "scale": [1.08, 1.08, 1.08] } } }
'@
$poleBase = @'
{ "parent": "minecraft:item/handheld",
  "display": {
    "thirdperson_righthand": { "rotation": [0, -90, 55], "translation": [0, 7.5, 1.5], "scale": [1.7, 1.7, 0.85] },
    "thirdperson_lefthand": { "rotation": [0, 90, -55], "translation": [0, 7.5, 1.5], "scale": [1.7, 1.7, 0.85] },
    "firstperson_righthand": { "rotation": [0, -90, 25], "translation": [1.13, 6.2, 1.13], "scale": [1.36, 1.36, 0.68] },
    "firstperson_lefthand": { "rotation": [0, 90, -25], "translation": [1.13, 6.2, 1.13], "scale": [1.36, 1.36, 0.68] } } }
'@
Set-Content -Path "$assets\models\item\part\large_base.json" -Value $largeBase -Encoding ascii
Set-Content -Path "$assets\models\item\part\pole_base.json" -Value $poleBase -Encoding ascii
$ov = Join-Path $PSScriptRoot "overrides\item\part"
$parents = @{ tool = "minecraft:item/handheld"; blade = "minecraft:item/handheld"; large = "iaf:item/part/large_base"; pole = "iaf:item/part/pole_base" }
$made = @{ tool = @{}; blade = @{}; large = @{}; pole = @{} }
function Model($place, $name, $texture) {
  Set-Content -Path "$assets\models\item\part\$place\$name.json" -Encoding ascii -Value "{ `"parent`": `"$($parents[$place])`", `"textures`": { `"layer0`": `"$texture`" } }"
  $made[$place][$name] = 1
}
function Out($b, $place, $name) {
  $own = "$ov\$place\$name.png"; $to = "$assets\textures\item\part\$place\$name.png"
  if (Test-Path $own) { Copy-Item $own $to -Force } else { $b.Save($to, [System.Drawing.Imaging.ImageFormat]::Png) }
  Model $place $name "iaf:item/part/$place/$name"
}
function Sheet($n) { return New-Object System.Drawing.Bitmap($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb) }
$mods = @()
foreach ($dir in "$PSScriptRoot\..\..\src\main\resources\data\iaf\smithing\modules", "$PSScriptRoot\..\..\src\generated\resources\data\iaf\smithing\modules") {
  Get-ChildItem $dir -Filter *.json | ForEach-Object {
    $j = Get-Content $_.FullName -Raw | ConvertFrom-Json
    $mods += [pscustomobject]@{ key = $j.key; slot = $j.slot; kind = $j.kind; style = $j.style; material = $j.material; name = ($j.item -split ':')[1] }
  }
}
function MetalOf($mod) { if ($mod.material -eq "wood") { return "wooden" }; return $mod.material }
function KindOf($mod) { if ($mod.style -eq "moremia") { return "$($mod.kind)_moremia" }; return $mod.kind }

foreach ($h in ($mods | Where-Object { $_.slot -eq "head" })) {
  $kk = KindOf $h
  if ($swords.Contains($kk)) {
    $m = MetalOf $h
    if (-not $metals.Contains($m)) { continue }
    $spec = $swords[$kk]
    $own = Join-Path $PSScriptRoot "overrides/item/$($h.name).png"
    if (Test-Path $own) { Copy-Item $own "$assets\textures\item\$($h.name).png" -Force }
    else { Save (Made (BladeGrid (BladeSteps @(0, $G, $spec.t) $spec.style) 16) $m $bladeTone[$m]) $h.name }
    Out (Made (BladeGrid (BladeSteps @(0, $GL, $spec.l) $spec.style) 32) $m $bladeTone[$m]) "large" $h.name
  }
  Model "tool" $h.name "iaf:item/$($h.name)"
  Model "pole" $h.name "iaf:item/$($h.name)"
}

function StickHandle($spec) {
  $b = New16
  foreach ($p in $stickPx) {
    $x = $p[0]; $y = $p[1]
    if ($spec.short -and ($y - $x) -gt 4) { continue }
    $b.SetPixel($x, $y, (Tone4 $spec.palette $stick.GetPixel($x, $y)))
  }
  if ($spec.short) { foreach ($p in $stickPx) { if (($p[1] - $p[0]) -ge 3 -and ($p[1] - $p[0]) -le 4) { $b.SetPixel($p[0], $p[1], (Tone4 $spec.palette $dark)) } } }
  return $b
}
function Grip($spec, $n) {
  $g = if ($n -eq 16) { $G } else { $GL }; $knob = if ($n -eq 16) { 1 } else { 2 }
  $P = if ($spec.short) { if ($n -eq 16) { 1 } else { 3 } } else { 0 }
  $from = if ($spec.short) { $P + $knob } else { 0 }
  $steps = @((Run "axis" $from ($g - 1) "m"), (Run "under" ([Math]::Max(1, $from)) ($g - 1) "k"))
  if ($spec.short) { $steps += (Run "axis" $P ($P + $knob - 1) "p"); $steps += (Run "under" ([Math]::Max(1, $P)) ($P + $knob - 1) "q"); if ($n -eq 32) { $steps += (Run "edge" $P ($P + 1) "q") } }
  $cols = @{ o = "#1A1512"; m = (Tone4 $spec.palette $mid); k = (Tone4 $spec.palette $dark); p = $capLight; q = $cap }
  return BladeGridCols ($steps | Where-Object { $_ -ne $null }) $cols $n
}
foreach ($h in ($mods | Where-Object { $_.slot -eq "handle" })) {
  if ($h.key -eq "haft") {
    $p = Sheet 32
    for ($x = 1; $x -le 24; $x++) {
      $y = 31 - $x
      $p.SetPixel($x, $y - 1, $(if ($x % 3 -eq 0) { $mid } else { $light }))
      $p.SetPixel($x, $y, $(if ($x % 4 -eq 1) { $dark } else { $mid }))
      if ($x -lt 24) { $p.SetPixel($x + 1, $y, $dark) }
    }
    foreach ($x in 21, 22) { $y = 31 - $x; $p.SetPixel($x, $y - 1, $capLight); $p.SetPixel($x, $y, $cap); $p.SetPixel($x + 1, $y, $cap) }
    $p.SetPixel(0, 31, $cap); $p.SetPixel(1, 31, $cap); $p.SetPixel(0, 30, $capLight); $p.SetPixel(1, 30, $cap)
    Out $p "pole" $h.name
    Copy-Item "$assets\textures\item\part\pole\$($h.name).png" "$assets\textures\item\haft.png" -Force
    continue
  }
  $spec = $handles[$h.key]
  if ($spec -eq $null) { continue }
  Out (StickHandle $spec) "tool" $h.name
  Out (Grip $spec 16) "blade" $h.name
  Out (Grip $spec 32) "large" $h.name
}
Copy-Item "$assets\textures\item\part\tool\tool_handle.png" "$assets\textures\item\tool_handle.png" -Force
Copy-Item "$assets\textures\item\part\tool\short_handle.png" "$assets\textures\item\short_handle.png" -Force

foreach ($w in ($mods | Where-Object { $_.slot -eq "wrap" })) {
  $c = $wraps[$w.key]
  if ($c -eq $null) { continue }
  $b = New16
  foreach ($p in $stickPx) { $u = $p[1] - $p[0]; if ($u -ge 1 -and $u -le 4) { $b.SetPixel($p[0], $p[1], (Col $c[(($p[0] + $p[1]) % 2)])) } }
  Out $b "tool" $w.name
  foreach ($n in 16, 32) {
    $b = Sheet $n
    $range = if ($n -eq 16) { 2..3 } else { 4..8 }
    foreach ($t in $range) { $b.SetPixel($t, $n - 1 - $t, (Col $c[1 - ($t % 2)])); $b.SetPixel($t, $n - $t, (Col $c[0])) }
    Out $b $(if ($n -eq 16) { "blade" } else { "large" }) $w.name
  }
  $b = Sheet 32
  for ($x = 5; $x -le 11; $x++) { $y = 31 - $x; $band = Col $c[$x % 2]; $b.SetPixel($x, $y - 1, $band); $b.SetPixel($x, $y, $band); $b.SetPixel($x + 1, $y, (Col $c[0])) }
  Out $b "pole" $w.name
}

$twine = @((C "#6E5E3A"), (C "#8C7A50"), (C "#A8966A"))
function Lash($n, $at) {
  $b = Sheet $n
  foreach ($t in $at) { $b.SetPixel($t, $n - 1 - $t, $twine[2]); $b.SetPixel($t, $n - $t, $twine[0]); if ($t -le $n - 2) { $b.SetPixel($t, $n - 2 - $t, $twine[1]) } }
  return $b
}
function MetalTone2($id) {
  $metal = $list | Where-Object { $_.id -eq $id }
  if ($id -eq "iron" -or $metal -eq $null) { return $ironTone }
  if ($metal.tint) { return HexTone $metal.tint }
  return MetalTone (Ingot $metal.ingot)
}
foreach ($bd in ($mods | Where-Object { $_.slot -eq "binding" })) {
  if ($bd.key -eq "lashing") {
    $b = New16; foreach ($p in $stickPx) { $u = $p[1] - $p[0]; if ($u -ge -2 -and $u -le -1) { $b.SetPixel($p[0], $p[1], $twine[(($p[0] + $p[1]) % 3)]) } }
    Out $b "tool" $bd.name
    Out (Lash 16 @(($G - 1), ($G - 2))) "blade" $bd.name
    Out (Lash 32 @(($GL - 1), ($GL - 2))) "large" $bd.name
  } elseif ($bd.key -eq "wedge") {
    $b = New16; $top = $stickPx | Sort-Object { $_[1] - $_[0] } | Select-Object -First 2
    foreach ($p in $top) { $b.SetPixel($p[0], $p[1], (C "#D8C090")) }
    Out $b "tool" $bd.name
  } elseif ($bd.key -like "rivets_*") {
    $tone = MetalTone2 $bd.material
    $head = Hsl2Rgb $tone.hue ($tone.sat * 0.8) ([Math]::Min(0.95, $tone.light * 1.25)) 255
    $b = New16; foreach ($p in $stickPx) { $u = $p[1] - $p[0]; if (($u -eq -4 -or $u -eq -6) -and ($p[0] + $p[1]) -eq 15) { $b.SetPixel($p[0], $p[1], $head) } }
    Out $b "tool" $bd.name
    $b = New16; $b.SetPixel($G - 2, 15 - ($G - 2), $head); Out $b "blade" $bd.name
    $b = Sheet 32; foreach ($t in ($GL - 2), ($GL - 5)) { $b.SetPixel($t, 31 - $t, $head) }; Out $b "large" $bd.name
  }
}

foreach ($gd in ($mods | Where-Object { $_.slot -eq "guard" })) {
  $m = MetalOf $gd
  $tone = MetalTone2 $m
  Out (Made (BladeGrid @("crossw 5 -2 2 blllb")) $m $tone) "tool" $gd.name
  Out (Made (BladeGrid (GuardSteps @(0, $G) 16) 16) $m $tone) "blade" $gd.name
  Out (Made (BladeGrid (GuardSteps @(0, $GL) 32) 32) $m $tone) "large" $gd.name
  $own = Join-Path $PSScriptRoot "overrides/item/$($gd.name).png"
  if (Test-Path $own) { Copy-Item $own "$assets\textures\item\$($gd.name).png" -Force }
  else { Save (Made (BladeGrid @("crossw 7 -3 3 bllwllb")) $m $tone) $gd.name }
}
$zip.Dispose()

$empty = "{ `"type`": `"minecraft:empty`" }"
function Sel($slot, $place) {
  $cases = @()
  foreach ($md in ($mods | Where-Object { $_.slot -eq $slot })) {
    if ($made[$place].Contains($md.name)) { $cases += "{ `"when`": `"$($md.key)`", `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/part/$place/$($md.name)`" } }" }
  }
  if ($slot -eq "handle" -and $made[$place].Contains("tool_handle")) { $cases += "{ `"when`": `"stick`", `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/part/$place/tool_handle`" } }" }
  if ($cases.Count -eq 0) { return $empty }
  return "{ `"type`": `"minecraft:select`", `"property`": `"iaf:part`", `"slot`": `"$slot`", `"cases`": [ " + ($cases -join ", ") + " ], `"fallback`": $empty }"
}
function Layers($handle, $head, $rest) {
  return "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'handle' $handle), $(Sel 'wrap' $rest), $(Sel 'head' $head), $(Sel 'binding' $rest), $(Sel 'guard' $rest) ] }"
}
$toolLook = Layers "tool" "tool" "tool"
$bladeLook = Layers "blade" "tool" "blade"
$largeLook = Layers "large" "large" "large"
$poleHead = "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'head' 'pole') ], `"transformation`": { `"translation`": [0.5, 0.5, 0.25], `"left_rotation`": [0, 0, 0, 1], `"scale`": [0.5, 0.5, 0.5], `"right_rotation`": [0, 0, 0, 1] } }"
$poleLook = "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'handle' 'pole'), $(Sel 'wrap' 'pole'), $poleHead ] }"
$bladeKeys = @($mods | Where-Object { $_.slot -eq "head" -and $swords.Contains((KindOf $_)) } | ForEach-Object { "`"$($_.key)`"" })
$byHead = "{ `"type`": `"minecraft:select`", `"property`": `"iaf:part`", `"slot`": `"head`", `"cases`": [ { `"when`": [ $($bladeKeys -join ', ') ], `"model`": { `"type`": `"minecraft:select`", `"property`": `"minecraft:display_context`", `"cases`": [ { `"when`": [ `"gui`", `"ground`", `"fixed`" ], `"model`": $bladeLook } ], `"fallback`": $largeLook } } ], `"fallback`": $toolLook }"
$tool = "{ `"model`": { `"type`": `"minecraft:select`", `"property`": `"iaf:part`", `"slot`": `"handle`", `"cases`": [ { `"when`": `"haft`", `"model`": $poleLook } ], `"fallback`": $byHead } }"
Set-Content -Path "$assets\items\modular_tool.json" -Value $tool -Encoding ascii
"parts done"
