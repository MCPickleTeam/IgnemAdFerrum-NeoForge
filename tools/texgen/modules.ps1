param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$assets = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos").Path
New-Item -ItemType Directory -Force "$assets\textures\item\part\tool", "$assets\textures\item\part\large", "$assets\textures\item\part\pole", "$assets\textures\item\part\staff", "$assets\textures\item\part\grip", "$assets\models\item\part\grip", "$assets\models\item\part\staff", "$assets\models\item\part\tool", "$assets\models\item\part\large", "$assets\models\item\part\pole", "$assets\items" | Out-Null
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
Add-Type -ReferencedAssemblies System.Drawing -Path "$PSScriptRoot\Arms.cs"
function Vanilla($path) {
  $s = $zip.GetEntry("assets/minecraft/textures/$path.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap($ms)
}
function IsWood($c) { return ($c.R - $c.B) -gt 25 }
function New16() { return New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb) }
function Save($b, $path) { [void][Arms]::Layered($b, $path); $b.Save("$assets\textures\item\$path.png", [System.Drawing.Imaging.ImageFormat]::Png) }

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

$ironTone = MetalTone (Vanilla "item/iron_ingot")
$weaponSteps = [ordered]@{
  hunting_sword = @("under 7 10 bbbb", "axis 6 11 llllll", "edge 6 11 wwwwww", "axis 12 12 w")
  short_sword = @("under 7 11 bbbbb", "axis 6 12 lllllll", "edge 6 11 wwwwww", "axis 13 13 w")
  long_sword = @("under 7 13 bbbbbbb", "axis 6 14 lllllllll", "edge 6 13 wwwwwwww", "axis 15 15 w")
  dagger = @("under 7 9 bbb", "axis 6 10 lllll", "edge 6 9 wwww", "axis 11 11 w")
  spear = @("axis 7 10 gdgd", "under 12 13 bb", "axis 11 14 llll", "edge 11 13 www", "axis 15 15 w")
  cudgel = @("crossw 9 -1 0 gd", "crossw 10 -1 0 bl", "crossw 11 -1 0 bl", "crossw 12 -1 0 gd", "crossw 13 -1 0 bl", "axis 14 14 d")
  mace = @("px 10 5 g", "px 11 4 g", "px 12 1 b", "px 13 1 l", "px 11 2 b", "px 12 2 l", "px 13 2 w", "px 14 2 l", "px 11 3 d", "px 12 3 b", "px 13 3 l", "px 14 3 b", "px 12 4 d", "px 13 4 d")
  hunting_sword_moremia = @("under 7 11 bbbbb", "under2 9 11 ddd", "axis 6 12 lllllll", "edge 6 12 wwwwwww", "axis 13 13 w")
  short_sword_ternus = @("under 7 11 bbbbb", "axis 6 12 lllllll", "edge 6 11 wwwwww", "axis 13 13 w")
  long_sword_kamerlan = @("under 7 13 bbbbbbb", "axis 6 14 lddddddll", "edge 6 13 wwwwwwww", "axis 15 15 w")
  spear_ottorlan = @("axis 7 10 gdgd", "cross 10 -2 2 gdbdg", "under 12 13 bb", "axis 11 14 llll", "edge 11 13 www", "axis 15 15 w")
}
$gridCols = @{ o = "#1A1512"; w = "#C9C5BB"; l = "#A39E92"; b = "#77726A"; d = "#4E4A44"; g = "#3E3A36" }
function BladeGridCols($steps, $cols, $n = 16) { $saved = $script:gridCols; $script:gridCols = $cols; try { return BladeGrid $steps $n } finally { $script:gridCols = $saved } }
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
  hunting_sword_moremia = "moremian_tesak_blade"; long_sword_kamerlan = "kamerlan_long_sword_blade"; spear_ottorlan = "ottorlan_spear_head"; short_sword_ternus = "ternus_sabre_blade"; great_sword_dareolant = "dareolant_great_sword_blade"; broad_axe_rovenolth = "rovenolth_broad_axe_blade"; halberd_rovenolth = "rovenolth_halberd_head" }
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
function Has($kind, $m) { return $m -ne "wooden" -or (($list | Where-Object { $_.id -eq "wooden" }).parts -contains $partOf[$kind]) }
$swords = [ordered]@{
  long_sword            = @{ t = 15; l = 31; style = "plain" }
  short_sword           = @{ t = 13; l = 26; style = "plain" }
  hunting_sword         = @{ t = 13; l = 25; style = "oneedge" }
  dagger                = @{ t = 11; l = 20; style = "dagger" }
  hunting_sword_moremia = @{ t = 13; l = 27; style = "tesak" }
  short_sword_ternus    = @{ t = 13; l = 28; style = "sabre" }
  long_sword_kamerlan    = @{ t = 15; l = 31; style = "fuller" }
  great_sword_dareolant = @{ t = 15; l = 37; style = "great" }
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
$stoneKinds = [ordered]@{ pick = "stone_pickaxe"; axe = "stone_axe"; shovel = "stone_shovel"; hoe = "stone_hoe"; hammer = "stone_axe" }
foreach ($k in $stoneKinds.Keys) {
  $src = Vanilla "item/$($stoneKinds[$k])"
  $b = New16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -lt 128 -or (IsWood $c)) { continue }
    if ($k -eq "hammer") {
      if (($x + $y) -gt 15 -or ($x + $y) -lt 12) { continue }
      $b.SetPixel($x, $y, $c); if (($x + $y) -lt 15) { $b.SetPixel(15 - $y, 15 - $x, $c) }
      continue
    }
    $b.SetPixel($x, $y, $c) } }
  Save $b "stone_${k}_head"
}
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
$stickPx = @(); for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -le 12; $x++) { if ($stick.GetPixel($x, $y).A -ge 128) { $stickPx += , @($x, $y) } } }
function Tone4($palette, $c) { if ($palette -eq $null) { return $c }; return Recolour $c $palette $smin $smax }
$wraps = [ordered]@{ none = $null; leather = @("#3A2416", "#5E3A22"); string = @("#A8A49A", "#E0DCD0") }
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
$largeBase = @'
{ "parent": "minecraft:item/handheld",
  "display": {
    "thirdperson_righthand": { "rotation": [0, -90, 55], "translation": [0, 4.96, 1.18], "scale": [1.175, 1.175, 1.175] },
    "thirdperson_lefthand": { "rotation": [0, 90, -55], "translation": [0, 4.96, 1.18], "scale": [1.175, 1.175, 1.175] },
    "firstperson_righthand": { "rotation": [0, -90, 25], "translation": [1.13, 3.81, 0.84], "scale": [0.94, 0.94, 0.94] },
    "firstperson_lefthand": { "rotation": [0, 90, -25], "translation": [1.13, 3.81, 0.84], "scale": [0.94, 0.94, 0.94] },
    "fixed": { "rotation": [0, 180, 0], "scale": [1.46875, 1.46875, 1.46875] },
    "ground": { "translation": [0, 2, 0], "scale": [0.7, 0.7, 0.7] } } }
'@
$poleBase = @'
{ "parent": "minecraft:item/handheld",
  "display": {
    "thirdperson_righthand": { "rotation": [0, -90, 55], "translation": [0, 7.5, 1.5], "scale": [1.7, 1.7, 0.85] },
    "thirdperson_lefthand": { "rotation": [0, 90, -55], "translation": [0, 7.5, 1.5], "scale": [1.7, 1.7, 0.85] },
    "firstperson_righthand": { "rotation": [0, -90, 25], "translation": [1.13, 6.2, 1.13], "scale": [1.36, 1.36, 0.68] },
    "firstperson_lefthand": { "rotation": [0, 90, -25], "translation": [1.13, 6.2, 1.13], "scale": [1.36, 1.36, 0.68] },
    "fixed": { "rotation": [0, 180, 0], "scale": [2.125, 2.125, 1.0625] },
    "ground": { "translation": [0, 2, 0], "scale": [1.0, 1.0, 1.0] } } }
'@
Set-Content -Path "$assets\models\item\part\large_base.json" -Value $largeBase -Encoding ascii
Set-Content -Path "$assets\models\item\part\pole_base.json" -Value $poleBase -Encoding ascii
$ov = Join-Path $PSScriptRoot "overrides\item\part"
$parents = @{ tool = "minecraft:item/handheld"; large = "epos:item/part/large_base"; pole = "epos:item/part/pole_base"; staff = "epos:item/part/pole_base"; grip = "epos:item/part/large_base" }
$made = @{ tool = @{}; large = @{}; pole = @{}; staff = @{}; grip = @{} }
function Model($place, $name, $texture) {
  Set-Content -Path "$assets\models\item\part\$place\$name.json" -Encoding ascii -Value "{ `"parent`": `"$($parents[$place])`", `"textures`": { `"layer0`": `"$texture`" } }"
  $made[$place][$name] = 1
}
function ItemModel($name, $place) {
  Set-Content -Path "$assets\models\item\$name.json" -Encoding ascii -Value "{ `"parent`": `"$($parents[$place])`", `"textures`": { `"layer0`": `"epos:item/$name`" } }"
}
function Out($b, $place, $name) {
  $own = "$ov\$place\$name.png"; $to = "$assets\textures\item\part\$place\$name.png"
  if (Test-Path $own) { Copy-Item $own $to -Force } else { [void][Arms]::Layered($b, $name); $b.Save($to, [System.Drawing.Imaging.ImageFormat]::Png) }
  Model $place $name "epos:item/part/$place/$name"
}
function Sheet($n) { return New-Object System.Drawing.Bitmap($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb) }
$mods = @()
foreach ($dir in "$PSScriptRoot\..\..\src\main\resources\data\epos\smithing\modules", "$PSScriptRoot\..\..\src\generated\resources\data\epos\smithing\modules") {
  Get-ChildItem $dir -Filter *.json | ForEach-Object {
    $j = Get-Content $_.FullName -Raw | ConvertFrom-Json
    $mods += [pscustomobject]@{ key = $j.key; slot = $j.slot; kind = $j.kind; style = $j.style; material = $j.material; name = ($j.item -split ':')[1]; item = $j.item }
  }
}
$ramps = @{
  iron = "#26282B", "#3E4247", "#595E64", "#7A7F84", "#9A9EA1", "#BFC2C3"
  rusty_iron = "#2B2220", "#43352F", "#5C4B42", "#756358", "#8E7C6F", "#A89789"
  steel = "#2A3037", "#474F59", "#69727C", "#929CA5", "#BCC5CB", "#E6EBED"
  black_steel = "#08090C", "#141519", "#232327", "#36353A", "#504D53", "#7C757A"
  hartstal = "#171B21", "#29313B", "#414C59", "#5E6C7B", "#7F8E9D", "#AEBBC7"
  moralite = "#130D0C", "#241816", "#392421", "#4F322D", "#67443E", "#835F57"
  cursed_moralite = "#0E110C", "#1D2219", "#313A29", "#485239", "#616B4E", "#7F8863"
  bronze = "#3B2412", "#5E3A1B", "#855527", "#AB7436", "#CD9650", "#EBC07E"
  brass = "#4A3212", "#6B4A1B", "#A87A2B", "#C8973C", "#E3B551", "#F6DC92"
  gold = "#6A4210", "#96621A", "#C98D22", "#E8B233", "#F8D558", "#FFF0A6"
  copper = "#4A1F14", "#6E3220", "#97482E", "#BC6443", "#DB8862", "#F4B594"
  silver = "#3A3E46", "#5B616B", "#838A94", "#A9B0B8", "#CFD5DA", "#F4F7F8"
  wooden = "#2A1B10", "#3D2918", "#573A22", "#70502F", "#8B683F", "#A58152"
  bone = "#5E5644", "#8A8270", "#A89F88", "#C6BDA6", "#DDD5BF", "#F2EFE2"
  leather = "#2B1210", "#451915", "#6A2822", "#7A3027", "#8E3B2F", "#A85242"
  stone = "#2E2E2E", "#484848", "#626262", "#7C7C7C", "#979797", "#B2B2B2"
  flint = "#141518", "#23252A", "#34373D", "#474B52", "#5F646C", "#858A92"
  string = "#6B6350", "#8A816A", "#A89E85", "#C4BBA2", "#DAD3BD", "#F0EBDB"
}
function Ramp($id) {
  if ($ramps.ContainsKey($id)) { return [System.Drawing.Color[]]($ramps[$id] | ForEach-Object { C $_ }) }
  $tone = MetalTone2 $id
  $light = [Math]::Max(0.5, [Math]::Min(0.72, $tone.light))
  return [System.Drawing.Color[]](@(0.3, 0.46, 0.66, 0.88, 1.1, 1.32) | ForEach-Object { Hsl2Rgb $tone.hue ($tone.sat * 0.7) ([Math]::Min(0.96, $light * $_)) 255 })
}
function MetalTone2($id) {
  $metal = $list | Where-Object { $_.id -eq $id }
  if ($id -eq "iron" -or $metal -eq $null) { return $ironTone }
  if ($metal.tint) { return HexTone $metal.tint }
  return MetalTone (Ingot $metal.ingot)
}
function Rusty($id) { return $id -like "rusty*" }
function Loose($b, $name) { Save ([Arms]::Loose($b)) $name; ItemModel $name "large" }
function MetalOf($mod) { if ($mod.material -eq "wood") { return "wooden" }; return $mod.material }
function KindOf($mod) { if ($mod.style -and $mod.style -ne "common") { return "$($mod.kind)_$($mod.style)" }; return $mod.kind }

foreach ($h in ($mods | Where-Object { $_.slot -eq "head" })) {
  $kk = KindOf $h
  if ($swords.Contains($kk)) {
    $m = MetalOf $h
    if (-not $metals.Contains($m)) { continue }
    $spec = $swords[$kk]
    if ($spec.style -eq "great") {
      Out ([Arms]::Great(64, 20, 29, $spec.l * 2, (Ramp $m), (Rusty $m))) "large" $h.name
      Loose ([Arms]::Great(32, 20, 27, 61, (Ramp $m), (Rusty $m))) $h.name
      Out ([Arms]::Great(32, 34, 39, 62, (Ramp $m), (Rusty $m))) "staff" $h.name
      continue
    }
    $b = [Arms]::Blade($spec.style, $spec.l, (Ramp $m), (Rusty $m))
    Out $b "large" $h.name
    Loose $b $h.name
    Out ([Arms]::StaffBlade($spec.style, $spec.l, (Ramp $m), (Rusty $m))) "staff" $h.name
    continue
  } elseif ($h.item -like "epos:*") {
    $m = MetalOf $h
    $b = [Arms]::Head($kk, (Ramp $m), (Rusty $m))
    Out $b "tool" $h.name
    Out $b "pole" $h.name
    Save ([Arms]::Loose($b)) $h.name
    ItemModel $h.name "tool"
    continue
  }
  Model "tool" $h.name "epos:item/$($h.name)"
  Model "pole" $h.name "epos:item/$($h.name)"
}

New-Item -ItemType Directory -Force "$assets\textures\item\part\finish", "$assets\models\item\part\finish" | Out-Null
$finishes = [ordered]@{}
function Dots($numbers) { return ($numbers | ForEach-Object { ([double]$_).ToString("0.######", [System.Globalization.CultureInfo]::InvariantCulture) }) -join ", " }
function Moved($models, $move, $size) {
  return "{ `"type`": `"minecraft:composite`", `"models`": [ $models ], `"transformation`": { `"translation`": [$(Dots $move)], `"left_rotation`": [0, 0, 0, 1], `"scale`": [$(Dots $size)], `"right_rotation`": [0, 0, 0, 1] } }"
}
function Great($kk, $place, $model) { if ($place -eq "large" -and $kk -and $swords.Contains($kk) -and $swords[$kk].style -eq "great") { return Moved $model @(0, 0, 0) @(2, 2, 1) }; return $model }
foreach ($h in ($mods | Where-Object { $_.slot -eq "head" -and $_.item -like "epos:steel_*" })) {
  $kk = KindOf $h; $blade = $swords.Contains($kk)
  foreach ($from in $(if ($blade) { @("large", "staff") } else { @("tool") })) {
    $src = New-Object System.Drawing.Bitmap("$assets\textures\item\part\$from\$($h.name).png")
    $tail = $(if ($from -eq "staff") { "_staff" } else { "" })
    foreach ($of in "worn", "shine") { foreach ($step in 1..3) {
      $b = if ($of -eq "worn") { [Arms]::Worn($src, $step) } else { [Arms]::Shine($src, $step) }
      $n = "${kk}_$of$step"
      $b.Save("$assets\textures\item\part\finish\$n$tail.png", [System.Drawing.Imaging.ImageFormat]::Png)
      foreach ($place in $(if ($blade) { @($from) } else { @("tool", "pole") })) {
        Set-Content -Path "$assets\models\item\part\finish\${n}_$place.json" -Encoding ascii -Value "{ `"parent`": `"$($parents[$place])`", `"textures`": { `"layer0`": `"epos:item/part/finish/$n$tail`" } }"
        $look = "{ `"type`": `"minecraft:model`", `"model`": `"epos:item/part/finish/${n}_$place`" }"; $look = Great $kk $place $look
        $finishes["$place $of"] = @($finishes["$place $of"] | Where-Object { $_ }) + "{ `"when`": `"$n`", `"model`": $look }"
      }
    } }
    $src.Dispose()
  }
}
function Finish($place) {
  $both = foreach ($of in "shine", "worn") { "{ `"type`": `"minecraft:select`", `"property`": `"epos:finish`", `"of`": `"$of`", `"cases`": [ $($finishes["$place $of"] -join ", ") ], `"fallback`": { `"type`": `"minecraft:empty`" } }" }
  return $both -join ", "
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
    foreach ($top in 17, 24) {
    $p = Sheet 32
    for ($x = 1; $x -le $top; $x++) {
      $y = 31 - $x
      $p.SetPixel($x, $y - 1, $(if ($x % 3 -eq 0) { $mid } else { $light }))
      $p.SetPixel($x, $y, $(if ($x % 4 -eq 1) { $dark } else { $mid }))
      if ($x -lt $top) { $p.SetPixel($x + 1, $y, $dark) }
    }
    foreach ($x in ($top - 3), ($top - 2)) { $y = 31 - $x; $p.SetPixel($x, $y - 1, $capLight); $p.SetPixel($x, $y, $cap); $p.SetPixel($x + 1, $y, $cap) }
    $p.SetPixel(0, 31, $cap); $p.SetPixel(1, 31, $cap); $p.SetPixel(0, 30, $capLight); $p.SetPixel(1, 30, $cap)
    Out $p $(if ($top -eq 24) { "pole" } else { "staff" }) $h.name
    }
    Copy-Item "$assets\textures\item\part\pole\$($h.name).png" "$assets\textures\item\haft.png" -Force
    continue
  }
  $spec = $handles[$h.key]
  if ($spec -eq $null) { continue }
  $wood = if ($h.key -eq "bone") { "bone" } elseif ($h.key -like "*_rod") { $h.key -replace "_rod$", "" } else { "wooden" }
  Out ([Arms]::Shaft((Ramp $wood), $(if ($spec.short) { 18 } else { 4 }))) "tool" $h.name
  if ($spec.short) { $b = [Arms]::Grip((Ramp $(if ($h.key -eq "bone") { "bone" } else { "wooden" }))); Out $b "large" $h.name; if ($h.key -eq "short_handle") { Loose $b $h.name } }
  else { Out ([Arms]::Hold((Ramp $wood))) "large" $h.name; Out ([Arms]::LongHold((Ramp $wood))) "grip" $h.name }
}
Copy-Item "$assets\textures\item\part\tool\tool_handle.png" "$assets\textures\item\tool_handle.png" -Force

foreach ($w in ($mods | Where-Object { $_.slot -eq "wrap" })) {
  $c = $wraps[$w.key]
  if ($c -eq $null) { continue }
  $ramp = Ramp ($w.key -replace "_wire$", ""); $step = $(if ($w.key -eq "leather") { 4 } else { 2 })
  Out ([Arms]::Wrap($ramp, $step, 20, 29)) "tool" $w.name
  Out ([Arms]::Wrap($ramp, $step, 9, 17)) "large" $w.name
  Out ([Arms]::Wrap($ramp, $step, 9, 25)) "grip" $w.name
  $b = Sheet 32
  for ($x = 5; $x -le 11; $x++) { $y = 31 - $x; $band = Col $c[$x % 2]; $b.SetPixel($x, $y - 1, $band); $b.SetPixel($x, $y, $band); $b.SetPixel($x + 1, $y, (Col $c[0])) }
  Out $b "pole" $w.name
  Out $b "staff" $w.name
}

$twine = @((C "#6E5E3A"), (C "#8C7A50"), (C "#A8966A"))
function Lash($n, $at) {
  $b = Sheet $n
  foreach ($t in $at) { $b.SetPixel($t, $n - 1 - $t, $twine[2]); $b.SetPixel($t, $n - $t, $twine[0]); if ($t -le $n - 2) { $b.SetPixel($t, $n - 2 - $t, $twine[1]) } }
  return $b
}
foreach ($bd in ($mods | Where-Object { $_.slot -eq "binding" })) {
  if ($bd.key -eq "lashing") {
    Out ([Arms]::Lash((Ramp "string"))) "tool" $bd.name
    Out (Lash 32 @(($GL - 1), ($GL - 2))) "large" $bd.name
  } elseif ($bd.key -eq "wedge") {
    Out ([Arms]::Wedge((Ramp "bone"))) "tool" $bd.name
  } elseif ($bd.key -like "rivets_*") {
    Out ([Arms]::Studs((Ramp $bd.material))) "tool" $bd.name
    Out ([Arms]::Nails((Ramp $bd.material))) "large" $bd.name
  }
}

foreach ($gd in ($mods | Where-Object { $_.slot -eq "guard" })) {
  $m = MetalOf $gd
  $tone = MetalTone2 $m
  Out (Made (BladeGrid @("crossw 5 -2 2 blllb")) $m $tone) "tool" $gd.name
  $shape = if ($m -eq "wooden") { "wood" } elseif ($gd.name -like "*_curved_guard") { "curved" } elseif ($gd.name -like "*_ornate_guard") { "ornate" } else { "straight" }
  $b = [Arms]::Guard($shape, (Ramp $m), (Ramp "gold"), (Rusty $m))
  Out $b "large" $gd.name
  Loose $b $gd.name
}
foreach ($pm in ($mods | Where-Object { $_.slot -eq "pommel" })) {
  $shape = if ($pm.name -like "*jewelled*") { "jewel" } elseif ($pm.name -like "*disc*") { "disc" } else { "knob" }
  $b = [Arms]::Pommel($shape, (Ramp $pm.material), (Rusty $pm.material))
  Out $b "large" $pm.name
  Loose $b $pm.name
}
$zip.Dispose()

$bases = @{ "tool" = "minecraft:item/handheld"; "large" = "epos:item/part/large_base"; "pole" = "epos:item/part/pole_base"; "staff" = "epos:item/part/pole_base"; "grip" = "epos:item/part/large_base" }
$shift = @{ "pole" = "[0.5, 0.5, 0.25]|0.5"; "staff" = "[0.323, 0.323, 0.167]|0.667" }
function Sel($slot, $place) {
  $cases = @()
  foreach ($md in ($mods | Where-Object { $_.slot -eq $slot })) {
    if (-not $made[$place].Contains($md.name)) { continue }
    $look = "{ `"type`": `"minecraft:model`", `"model`": `"epos:item/part/$place/$($md.name)`" }"; $look = Great (KindOf $md) $place $look
    $cases += "{ `"when`": `"$($md.key)`", `"model`": $look }"
  }
  if ($slot -eq "handle" -and $made[$place].Contains("tool_handle")) { $cases += "{ `"when`": `"stick`", `"model`": { `"type`": `"minecraft:model`", `"model`": `"epos:item/part/$place/tool_handle`" } }" }
  $own = "{ `"type`": `"epos:own_part`", `"slot`": `"$slot`", `"base`": `"$($bases[$place])`" }"
  if ($slot -eq "head" -and $shift.ContainsKey($place)) {
    $move, $size = $shift[$place] -split "\|"
    $own = "{ `"type`": `"minecraft:composite`", `"models`": [ $own ], `"transformation`": { `"translation`": $move, `"left_rotation`": [0, 0, 0, 1], `"scale`": [$size, $size, $size], `"right_rotation`": [0, 0, 0, 1] } }"
  }
  if ($cases.Count -eq 0) { return $own }
  return "{ `"type`": `"minecraft:select`", `"property`": `"epos:part`", `"slot`": `"$slot`", `"cases`": [ " + ($cases -join ", ") + " ], `"fallback`": $own }"
}
function Layers($handle, $head, $rest) {
  return "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'handle' $handle), $(Sel 'pommel' $rest), $(Sel 'wrap' $rest), $(Sel 'head' $head), $(Finish $head), $(Sel 'binding' $rest), $(Sel 'guard' $rest) ] }"
}
$toolLook = Layers "tool" "tool" "tool"
function When($keys) { return ($keys | ForEach-Object { "`"$_`"" }) -join ", " }
$sticks = When ($mods | Where-Object { $_.slot -eq "handle" -and $made["grip"].Contains($_.name) } | ForEach-Object { $_.key })
$greats = When ($mods | Where-Object { $_.slot -eq "head" -and $swords.Contains((KindOf $_)) -and $swords[(KindOf $_)].style -eq "great" } | ForEach-Object { $_.key })
$low = 4                                                            # a stick reaches this many pixels below a short grip: room for the second hand
function ByStick($stick, $short) { return "{ `"type`": `"minecraft:select`", `"property`": `"epos:part`", `"slot`": `"handle`", `"cases`": [ { `"when`": [ $sticks ], `"model`": $stick } ], `"fallback`": $short }" }
function Lower($look) { return Moved $look @((-$low / 32), (-$low / 32), 0) @(1, 1, 1) }
function Fit($look, $from, $to) { $s = [Math]::Round(32 / ($to - $from + 1), 4); return Moved $look @((-$from * $s / 32), (-$from * $s / 32), ((1 - $s) / 2)) @($s, $s, $s) }
$largeLook = "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'head' 'large'), $(Finish 'large'), $(ByStick (Lower (Sel 'handle' 'grip')) (Sel 'handle' 'large')), $(ByStick (Lower (Sel 'pommel' 'large')) (Sel 'pommel' 'large')), $(ByStick (Lower (Sel 'wrap' 'grip')) (Sel 'wrap' 'large')), $(Sel 'binding' 'large'), $(Sel 'guard' 'large') ] }"
$inSlot = "{ `"type`": `"minecraft:select`", `"property`": `"epos:part`", `"slot`": `"head`", `"cases`": [ { `"when`": [ $greats ], `"model`": $(ByStick (Fit $largeLook (-$low) 37) (Fit $largeLook 0 37)) } ], `"fallback`": $(ByStick (Fit $largeLook (-$low) 31) $largeLook) }"
$largeLook = "{ `"type`": `"minecraft:select`", `"property`": `"minecraft:display_context`", `"cases`": [ { `"when`": `"gui`", `"model`": $inSlot } ], `"fallback`": $largeLook }"
$poleHead = "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'head' 'pole'), $(Finish 'pole') ] }"
$poleLook = "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'handle' 'pole'), $(Sel 'wrap' 'pole'), $poleHead ] }"
$staffLook = "{ `"type`": `"minecraft:composite`", `"models`": [ $(Sel 'head' 'staff'), $(Finish 'staff'), $(Sel 'handle' 'staff'), $(Sel 'wrap' 'staff') ] }"
$poleLook = "{ `"type`": `"minecraft:condition`", `"property`": `"epos:blade`", `"on_true`": $staffLook, `"on_false`": $poleLook }"
$byHead = "{ `"type`": `"minecraft:condition`", `"property`": `"epos:blade`", `"on_true`": $largeLook, `"on_false`": $toolLook }"
$tool = "{ `"model`": { `"type`": `"minecraft:condition`", `"property`": `"epos:pole`", `"on_true`": $poleLook, `"on_false`": $byHead } }"
Set-Content -Path "$assets\items\modular_tool.json" -Value $tool -Encoding ascii
"parts done"
. "$PSScriptRoot\tongs.ps1"
