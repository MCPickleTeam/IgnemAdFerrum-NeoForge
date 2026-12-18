$models = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\models\block").Path
function Box($from, $to, $tex, $faces = "north,south,east,west,up,down", $up = $null) {
  $f = @()
  foreach ($side in $faces.Split(",")) {
    $t = if ($side -eq "up" -and $up) { $up } else { $tex }
    $f += "`"$side`": {`"texture`": `"#$t`"}"
  }
  $inv = [Globalization.CultureInfo]::InvariantCulture                     # a dot, not the locale's comma
  $fs = ($from | ForEach-Object { ([double]$_).ToString($inv) }) -join ", "
  $ts = ($to | ForEach-Object { ([double]$_).ToString($inv) }) -join ", "
  return "    { `"from`": [$fs], `"to`": [$ts], `"faces`": { $($f -join ', ') } }"
}
function Write-Model($name, $textures, $boxes) {
  $tex = ($textures.GetEnumerator() | ForEach-Object { "`"$($_.Key)`": `"$($_.Value)`"" }) -join ", "
  Set-Content -Path "$models\$name.json" -Encoding ascii -Value "{ `"parent`": `"minecraft:block/block`", `"textures`": { $tex },`n  `"elements`": [`n$($boxes -join ",`n")`n  ] }"
}

$forge = @(
  (Box @(0, 0, 0) @(16, 2, 16) "base"),
  (Box @(0.5, 2, 0.5) @(15.5, 8, 15.5) "brick" "north,south,east,west,up" "floor"),
  (Box @(0.5, 8, 0.5) @(15.5, 14, 2) "brick" "north,south,east,west"), (Box @(0.5, 8, 14) @(15.5, 14, 15.5) "brick" "north,south,east,west"),
  (Box @(0.5, 8, 2) @(2, 14, 14) "brick" "east,west"), (Box @(14, 8, 2) @(15.5, 14, 14) "brick" "east,west"),
  (Box @(0, 14, 0) @(16, 16, 2.5) "rim"), (Box @(0, 14, 13.5) @(16, 16, 16) "rim"),
  (Box @(0, 14, 2.5) @(2.5, 16, 13.5) "rim" "north,south,east,west,up,down"), (Box @(13.5, 14, 2.5) @(16, 16, 13.5) "rim" "north,south,east,west,up,down")
)
Get-ChildItem "$models\forge_glow_*.json" -ErrorAction SilentlyContinue | Remove-Item
Write-Model "forge" ([ordered]@{ particle = "minecraft:block/bricks"; base = "minecraft:block/cobbled_deepslate"; brick = "minecraft:block/bricks";
  rim = "minecraft:block/deepslate_bricks"; floor = "minecraft:block/cobbled_deepslate" }) $forge
for ($n = 1; $n -le 8; $n++) {
  foreach ($top in @("ash", "coals_0", "coals_1", "coals_2", "coals_3")) {
    $tex = if ($top -eq "ash") { "iaf:block/forge_ash" } else { "iaf:block/forge_$top" }
    Write-Model "forge_bed_${n}_$top" ([ordered]@{ particle = $tex; bed = $tex }) @((Box @(2, 8, 2) @(14, (8 + $n), 14) "bed" "up"))
  }
}
$parts = @('    { "apply": { "model": "iaf:block/forge" } }')
for ($n = 1; $n -le 8; $n++) {
  $parts += "    { `"when`": { `"fill`": `"$n`", `"ash`": `"true`" }, `"apply`": { `"model`": `"iaf:block/forge_bed_${n}_ash`" } }"
  for ($g = 0; $g -le 3; $g++) {
    $parts += "    { `"when`": { `"fill`": `"$n`", `"ash`": `"false`", `"glow`": `"$g`" }, `"apply`": { `"model`": `"iaf:block/forge_bed_${n}_coals_$g`" } }"
  }
}
Set-Content -Path "$models\..\..\blockstates\forge.json" -Encoding ascii -Value "{ `"multipart`": [`n$($parts -join ",`n")`n] }"

$bloomery = @(
  (Box @(0.5, 0, 0.5) @(15.5, 3, 15.5) "band"),
  (Box @(1.5, 3, 1.5) @(14.5, 10, 14.5) "clay" "north,south,east,west"),
  (Box @(1.3, 6.5, 1.3) @(14.7, 7.5, 14.7) "band" "north,south,east,west"),
  (Box @(2.5, 10, 2.5) @(13.5, 16, 13.5) "clay" "north,south,east,west,down"),
  (Box @(2.3, 13, 2.3) @(13.7, 14, 13.7) "band" "north,south,east,west"),
  (Box @(4, 16, 4) @(12, 21, 12) "clay" "north,south,east,west"),
  (Box @(3.5, 21, 3.5) @(12.5, 23, 12.5) "band" "north,south,east,west,up" "flue"),
  (Box @(4, 0, 0.2) @(12, 7.5, 1.6) "band" "north,east,west,up"),
  (Box @(5, 1, 0.1) @(11, 6, 0.2) "mouth" "north"),
  (Box @(14.5, 4, 7) @(16.2, 6, 9) "band" "north,south,east,up,down")
)
for ($s = 0; $s -le 2; $s++) {
  $name = if ($s -eq 0) { "bloomery" } else { "bloomery_$s" }
  Write-Model $name ([ordered]@{ particle = "minecraft:block/terracotta"; clay = "minecraft:block/terracotta"; band = "minecraft:block/brown_terracotta";
    mouth = "iaf:block/bloomery_mouth_$s"; flue = "iaf:block/bloomery_mouth_$s" }) $bloomery
}
"smithy models done"
