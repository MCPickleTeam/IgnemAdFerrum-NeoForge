Add-Type -AssemblyName System.Drawing
$assets = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
$out = "$assets\textures\item\part\tongs"; $models = "$assets\models\item\part\tongs"
New-Item -ItemType Directory -Force $out, $models | Out-Null
$n = 32; $long = 33.0; $pivot = 0.6
function Lum($c) { return (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 }
function Tones($path, $light = 1.0) {
  $src = New-Object System.Drawing.Bitmap("$assets\textures\item\$path.png"); $all = @()
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) { $c = $src.GetPixel($x, $y); if ($c.A -ge 128) { $all += $c } } }
  $src.Dispose(); $sorted = @($all | Sort-Object { Lum $_ })
  $i = 0
  return @(0.06, 0.45, 0.72, 0.97) | ForEach-Object {
    $c = $sorted[[int]($_ * ($sorted.Count - 1))]; $f = @(1.15, 1.45, 1.7, 1.9)[$i++] * $light
    [System.Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * $f)), [Math]::Min(255, [int]($c.G * $f)), [Math]::Min(255, [int]($c.B * $f)))
  }
}
function Side([double]$t, $wood) {
  if ($t -lt $pivot) { $u = ($pivot - $t) / $pivot; return 4.0 * [Math]::Pow($u, 0.8) - $(if ($u -gt 0.85 -and -not $wood) { ($u - 0.85) * 6 } else { 0 }) }
  $u = ($t - $pivot) / (1 - $pivot)
  return -(3.6 * [Math]::Sin([Math]::PI * [Math]::Min(1.0, $u * 1.12) * 0.88) + 0.9 * $u)
}
function Arm([double]$sign, $wood) {
  $g = New-Object 'int[,]' $n, $n
  for ($y = 0; $y -lt $n; $y++) { for ($x = 0; $x -lt $n; $x++) {
    $px = $x - 3.5; $py = ($n - 1 - $y) - 3.5
    $a = ($px + $py) / [Math]::Sqrt(2) / $long; $s = ($px - $py) / [Math]::Sqrt(2)
    if ($a -lt 0 -or $a -gt 1) { continue }
    $slope = ((Side ([Math]::Min(1.0, $a + 0.02)) $wood) - (Side ([Math]::Max(0.0, $a - 0.02)) $wood)) / (0.04 * $long)
    $off = ($s - $sign * (Side $a $wood)) / [Math]::Sqrt(1 + $slope * $slope)
    $half = $(if ($wood) { 1.25 } elseif ($a -gt $pivot) { 1.35 } else { 1.05 })
    if ([Math]::Abs($off) -le $half) { $g[$x, $y] = $(if ($off -lt -0.35) { 3 } elseif ($off -gt 0.55) { 1 } else { 2 }) }
  } }
  return ,$g
}
function Outlined($g, $tones, $wood) {
  $b = New-Object System.Drawing.Bitmap($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $n; $y++) { for ($x = 0; $x -lt $n; $x++) {
    $v = $g[$x, $y]
    if ($v -eq 0) {
      foreach ($d in @(@(1, 0), @(0, 1), @(-1, 0), @(0, -1))) { $i = $x + $d[0]; $j = $y + $d[1]
        if ($i -ge 0 -and $j -ge 0 -and $i -lt $n -and $j -lt $n -and $g[$i, $j] -gt 0 -and ($d[0] + $d[1]) -lt 0) { $b.SetPixel($x, $y, $tones[0]) } }
    } else {
      if ($wood -and $v -gt 1 -and (($x * 3 + $y * 5) % 11) -eq 0) { $v-- }
      $b.SetPixel($x, $y, $tones[$v])
    }
  } }
  return $b
}
function Save($b, $name, $base) {
  $b.Save("$out\$name.png", [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
  Set-Content "$models\$name.json" "{ `"parent`": `"iaf:item/part/tongs/$base`", `"textures`": { `"layer0`": `"iaf:item/part/tongs/$name`" } }" -Encoding ascii
}
function Base($name, $z) {
  $t = { param($r, $m, $s) "{ `"rotation`": [$r], `"translation`": [$m], `"scale`": [$s, $s, $([Math]::Round($s * $z, 3).ToString([Globalization.CultureInfo]::InvariantCulture))] }" }
  $json = "{ `"parent`": `"minecraft:item/handheld`",`n  `"display`": {`n" + (@(
    "    `"thirdperson_righthand`": $(& $t '0, -90, 55' '0, 5.0, 1.0' '1.1')"
    "    `"thirdperson_lefthand`": $(& $t '0, 90, -55' '0, 5.0, 1.0' '1.1')"
    "    `"firstperson_righthand`": $(& $t '-60.7, -16.3, 64.4' '-1.0, 2.2, -2.0' '0.72')"
    "    `"firstperson_lefthand`": $(& $t '-60.7, -16.3, -25.6' '-1.0, 2.2, -2.0' '0.72')"
    "    `"gui`": $(& $t '0, 0, 0' '0, 0, 0' '1.0')"
    "    `"fixed`": $(& $t '0, 180, 0' '0, 0, 0' '1.3')"
    "    `"ground`": $(& $t '0, 0, 0' '0, 2, 0' '0.7')") -join ",`n") + " } }"
  Set-Content "$models\$name.json" $json -Encoding ascii
}
Base "base_half" 1.0; Base "base_pair" 0.7; Base "base_binding" 1.35
$halves = [ordered]@{ handle = "part/large/stick"; bronze_rod = "part/large/bronze_rod"; iron_rod = "part/large/iron_rod"; rusty_iron_rod = "part/large/rusty_iron_rod"; steel_rod = "part/large/steel_rod" }
foreach ($key in $halves.Keys) {
  $wood = $key -eq "handle"; $tones = Tones $halves[$key]
  $front = Outlined (Arm 1 $wood) $tones $wood
  if (-not $wood) { $front.SetPixel(17, 14, $tones[3]); $front.SetPixel(16, 14, $tones[0]); $front.SetPixel(17, 15, $tones[0]) }
  Save $front "${key}_half" "base_half"
  Save (Outlined (Arm -1 $wood) $tones $wood) "${key}_pair" "base_pair"
}
foreach ($m in "iron", "steel") {
  $tones = Tones "${m}_spring" 0.6; $b = New-Object System.Drawing.Bitmap($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($i = 0; $i -le 80; $i++) {
    $u = $i / 80.0; $s = -2.9 + 5.8 * $u; $a = 0.24 * $long + 1.6 * [Math]::Sin($u * [Math]::PI * 7)
    $x = [int][Math]::Round(3.5 + ($a + $s) / [Math]::Sqrt(2)); $y = [int][Math]::Round($n - 1 - 3.5 - ($a - $s) / [Math]::Sqrt(2))
    $b.SetPixel($x, $y, $tones[$(if ([Math]::Cos($u * [Math]::PI * 7) -gt 0) { 3 } else { 1 })])
  }
  Save $b "${m}_spring" "base_binding"
}
$tones = Tones "part/large/fiber_twine" 0.65; $b = New-Object System.Drawing.Bitmap($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $n; $y++) { for ($x = 0; $x -lt $n; $x++) {
  $px = $x - 3.5; $py = ($n - 1 - $y) - 3.5; $a = ($px + $py) / [Math]::Sqrt(2) - $pivot * $long; $s = ($px - $py) / [Math]::Sqrt(2)
  if ([Math]::Abs($a) -le 3.0 -and [Math]::Abs($s) -le 2.6) { $b.SetPixel($x, $y, $tones[$(if (($x + $n - $y) % 3 -eq 0) { 1 } elseif ($s -lt 0) { 3 } else { 2 })]) }
} }
Save $b "lashing" "base_binding"

function Pick($slot, $keys, $suffix) {
  $cases = $keys | ForEach-Object { "{ `"when`": `"$_$(if ($suffix -eq '_pair') { '_pair' })`", `"model`": { `"type`": `"minecraft:model`", `"model`": `"iaf:item/part/tongs/$_$suffix`" } }" }
  return "{ `"type`": `"minecraft:select`", `"property`": `"iaf:part`", `"slot`": `"$slot`", `"cases`": [ $($cases -join ', ') ], `"fallback`": { `"type`": `"minecraft:empty`" } }"
}
$look = "$(Pick 'pair' $halves.Keys '_pair'), $(Pick 'handle' $halves.Keys '_half'), $(Pick 'binding' @('lashing', 'iron_spring', 'steel_spring') '')"
$held = "{ `"type`": `"iaf:held_piece`", `"base`": `"iaf:item/part/tongs/base_half`", `"at`": [0.84, 0.84, 0.5], `"size`": 0.62 }"
foreach ($item in "tongs", "wooden_tongs") {
  Set-Content "$assets\items\$item.json" "{ `"model`": { `"type`": `"minecraft:composite`", `"models`": [ $held, $look ] } }" -Encoding ascii
}
$file = "$assets\items\modular_tool.json"; $tool = (Get-Content $file -Raw).Trim()
if ($tool -notmatch '"slot": "pair"') {
  $keys = ($halves.Keys | ForEach-Object { "`"${_}_pair`"" }) -join ", "
  $rest = $tool.Substring($tool.IndexOf(":") + 1).Trim(); $rest = $rest.Substring(0, $rest.LastIndexOf("}")).Trim()
  Set-Content $file "{ `"model`": { `"type`": `"minecraft:select`", `"property`": `"iaf:part`", `"slot`": `"pair`", `"cases`": [ { `"when`": [ $keys ], `"model`": { `"type`": `"minecraft:composite`", `"models`": [ $look ] } } ], `"fallback`": $rest } }" -Encoding ascii
}
"tongs done"
