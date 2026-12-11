# IAF shields: for each, its face and back textures (32 x 32, one pixel to one unit of the model) and its model, built
# from the same boxes so the shape and the picture always agree. The plate lies as Kingdom Come Combat's shield lies
# (flat, face up, at y 14.5..15.5, the top of the shield towards +x, its width along z), so the hand positions and the
# guard and stance animations made for it fit (the arm raises the shield; there is no separate raised model).
# Usage: powershell -NoProfile -File tools/texgen/shields.ps1
Add-Type -AssemblyName System.Drawing
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Shade($c, $f) { [System.Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * $f)), [Math]::Min(255, [int]($c.G * $f)), [Math]::Min(255, [int]($c.B * $f))) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }

# hand positions of Kingdom Come Combat's shield (MIT), for which its stance and guard animations are made
$display = '{"thirdperson_righthand":{"rotation":[180,0,-90],"translation":[-1.75,-4.25,1.75],"scale":[0.6,0.6,0.6]},"thirdperson_lefthand":{"rotation":[0,0,-90],"translation":[-1.75,-4.25,1.75],"scale":[0.6,0.6,0.6]},"firstperson_righthand":{"rotation":[-76,-91,-3],"translation":[4.25,-5.25,-1],"scale":[0.7,0.7,0.7]},"firstperson_lefthand":{"rotation":[-81,89,11],"translation":[3.75,-4,0.75],"scale":[0.7,0.7,0.7]},"ground":{"rotation":[0,0,53],"scale":[0.6,0.6,0.6]},"gui":{"rotation":[90,62,0],"translation":[-1,-1.75,0],"scale":[0.6,0.6,0.6]},"fixed":{"rotation":[-90,-90,0],"translation":[0,-2.75,6.25]}}'

# a box is @(x1, x2, z1, z2) on the plate; texture pixel (px, py) is model (x = px - 2 .. px - 1, z = py - 2 .. py - 1)
$O = 2
function Inside($boxes, $px, $py) {
  $x = $px - $O + 0.5; $z = $py - $O + 0.5
  foreach ($b in $boxes) { if ($x -gt $b[0] -and $x -lt $b[1] -and $z -gt $b[2] -and $z -lt $b[3]) { return $true } }
  return $false
}

function Edge($boxes, $px, $py) {
  foreach ($d in @(@(-1, 0), @(1, 0), @(0, -1), @(0, 1))) { if (-not (Inside $boxes ($px + $d[0]) ($py + $d[1]))) { return $true } }
  return $false
}

function UV($a, $b, $c, $d) { return '[' + (($a + $O) / 2) + ',' + (($b + $O) / 2) + ',' + (($c + $O) / 2) + ',' + (($d + $O) / 2) + ']' }

function Shield($id, $boxes, $face, $back, $edge, $boss) {
  $f = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  $k = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($py = 0; $py -lt 32; $py++) { for ($px = 0; $px -lt 32; $px++) {
    if (Inside $boxes $px $py) {
      $e = Edge $boxes $px $py
      $f.SetPixel($px, $py, (& $face $px $py $e)); $k.SetPixel($px, $py, (& $back $px $py $e))
    }
  } }
  $f.Save("$root\textures\item\$id.png", [System.Drawing.Imaging.ImageFormat]::Png)
  $k.Save("$root\textures\item\${id}_back.png", [System.Drawing.Imaging.ImageFormat]::Png)
  $edgeUv = UV $edge[0] $edge[1] ($edge[0] + 1) ($edge[1] + 1)
  $els = @()
  foreach ($b in $boxes) {
    $x1 = $b[0]; $x2 = $b[1]; $z1 = $b[2]; $z2 = $b[3]
    $els += '{"from":[' + $x1 + ',14.5,' + $z1 + '],"to":[' + $x2 + ',15.5,' + $z2 + '],"faces":{' +
      '"up":{"uv":' + (UV $x1 $z1 $x2 $z2) + ',"texture":"#face"},' +
      '"down":{"uv":' + (UV $x1 $z2 $x2 $z1) + ',"texture":"#back"},' +
      '"north":{"uv":' + $edgeUv + ',"texture":"#face"},"south":{"uv":' + $edgeUv + ',"texture":"#face"},' +
      '"east":{"uv":' + $edgeUv + ',"texture":"#face"},"west":{"uv":' + $edgeUv + ',"texture":"#face"}}}'
  }
  if ($boss) {   # an iron boss standing out of the face
    $bx = $boss[0]; $bz = $boss[1]
    $els += '{"from":[' + ($bx - 1) + ',15.5,' + ($bz - 1) + '],"to":[' + ($bx + 1) + ',16.2,' + ($bz + 1) + '],"faces":{"up":{"uv":' + (UV ($bx - 1) ($bz - 1) ($bx + 1) ($bz + 1)) + ',"texture":"#face"},"north":{"uv":' + (UV $bx $bz ($bx + 1) ($bz + 1)) + ',"texture":"#face"},"south":{"uv":' + (UV $bx $bz ($bx + 1) ($bz + 1)) + ',"texture":"#face"},"east":{"uv":' + (UV $bx $bz ($bx + 1) ($bz + 1)) + ',"texture":"#face"},"west":{"uv":' + (UV $bx $bz ($bx + 1) ($bz + 1)) + ',"texture":"#face"}}}'
  }
  # the grip under the plate (towards the arm)
  $gx = $boxes[0][0] + ($boxes[0][1] - $boxes[0][0]) / 2; $gz = 8
  $els += '{"from":[' + ($gx - 2) + ',13.8,' + ($gz - 1) + '],"to":[' + ($gx + 2) + ',14.5,' + ($gz + 1) + '],"faces":{"down":{"uv":' + (UV ($gx - 2) ($gz - 1) ($gx + 2) ($gz + 1)) + ',"texture":"#back"},"north":{"uv":' + (UV $gx $gz ($gx + 1) ($gz + 1)) + ',"texture":"#back"},"south":{"uv":' + (UV $gx $gz ($gx + 1) ($gz + 1)) + ',"texture":"#back"},"east":{"uv":' + (UV $gx $gz ($gx + 1) ($gz + 1)) + ',"texture":"#back"},"west":{"uv":' + (UV $gx $gz ($gx + 1) ($gz + 1)) + ',"texture":"#back"}}}'
  $textures = '"textures":{"face":"iaf:item/' + $id + '","back":"iaf:item/' + $id + '_back","particle":"iaf:item/' + $id + '"}'
  $model = '{"gui_light":"front","texture_size":[32,32],' + $textures + ',"elements":[' + ($els -join ',') + '],"display":' + $display + '}'
  Set-Content -Path "$root\models\item\$id.json" -Value $model -Encoding ascii
  Remove-Item -ErrorAction SilentlyContinue "$root\models\item\${id}_blocking.json"
  Write-Output "$id done"
}
New-Item -ItemType Directory -Force "$root\models\item" | Out-Null
$boards = "#8A6A42", "#7A5C38", "#96764A", "#806240"

# a round wooden shield (18 across, centred at x 10, z 8): boards running up and down it, a leather-bound rim with
# nails, an iron boss
$round = @(@(5, 15, -1, 17), @(3, 5, 0, 16), @(15, 17, 0, 16), @(2, 3, 1, 15), @(17, 18, 1, 15), @(1, 2, 3, 13), @(18, 19, 3, 13))
Shield "wooden_round_shield" $round {
  param($px, $py, $e)
  if ($e) { if ((($px + $py) % 4) -eq 0) { return C "#B8B0A0" }; return Shade (C "#4A3220") (1 + ((Hash $px $py 3) - 0.5) * 0.15) }   # rim, nails
  if ([Math]::Abs($px - 11.5) -le 1.5 -and [Math]::Abs($py - 9.5) -le 1.5) { if ($px -eq 11 -and $py -eq 9) { return C "#B8B2A6" }; return C "#7E766C" }   # boss
  $c = C $boards[[int][Math]::Floor($py / 3) % 4]
  if (($py % 3) -eq 0) { $c = Shade $c 0.72 }                                                                 # board seams
  return Shade $c (1 + ((Hash $px $py 5) - 0.5) * 0.12)
} {
  param($px, $py, $e)
  if ($e) { return C "#3A2618" }
  if ($px -eq 12 -or $px -eq 13) { return C "#5A3E26" }                                                       # the strap across
  $c = Shade (C $boards[[int][Math]::Floor($py / 3) % 4]) 0.82
  if (($py % 3) -eq 0) { $c = Shade $c 0.72 }
  return $c
} @(1, 8) @(10, 8)

# a five-sided shield of the heater kind (21 high, 16 wide, its point towards -x): a plain painted field for the banners
# to come, a rusted iron rim with rivets
$heater = @(@(9, 20, 0, 16), @(6, 9, 1, 15), @(3, 6, 3, 13), @(1, 3, 5, 11), @(0, 1, 6, 10), @(-1, 0, 7, 9))
Shield "rusty_pentagonal_shield" $heater {
  param($px, $py, $e)
  if ($e) {
    if ((($px * 3 + $py) % 5) -eq 0) { return C "#C8BCA6" }                                                   # rivets
    $c = C "#7E766C"; if ((Hash $px $py 11) -gt 0.55) { $c = C "#8C4E28" }                                  # rusted iron
    return Shade $c (1 + ((Hash $px $py 13) - 0.5) * 0.2)
  }
  $c = C "#B4AA96"                                                                                           # the field, worn paint
  if ((Hash $px $py 17) -gt 0.86) { $c = C "#8A7A60" }
  return Shade $c (1 + ((Hash $px $py 19) - 0.5) * 0.1)
} {
  param($px, $py, $e)
  if ($e) { return C "#6A5A48" }
  if ($px -eq 15 -or $px -eq 16) { return C "#5A3E26" }
  $c = Shade (C $boards[[int][Math]::Floor($py / 3) % 4]) 0.8
  if (($py % 3) -eq 0) { $c = Shade $c 0.72 }
  return $c
} @(19, 8) $null
