# IAF hammers as 3D models: for each, a 32 x 32 texture sheet (wood, leather, iron, bright iron, dark iron, each in its
# own patch) and the model built from boxes, with its bloodied twin. A hammer lies as Kingdom Come Combat's fighting
# mace lies (the haft along +z, the head at the far end, centred on x 8, y 8), with its hand positions, so the heavy
# weapon stances and swings made for it fit.
# Usage: powershell -NoProfile -File tools/texgen/hammers.ps1
Add-Type -AssemblyName System.Drawing
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
function Shade($c, $f) { [System.Drawing.Color]::FromArgb(255, [Math]::Max(0, [Math]::Min(255, [int]($c.R * $f))), [Math]::Max(0, [Math]::Min(255, [int]($c.G * $f))), [Math]::Max(0, [Math]::Min(255, [int]($c.B * $f)))) }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }

# hand positions of Kingdom Come Combat's fighting mace (MIT), for which its heavy weapon animations are made
$display = '{"thirdperson_righthand":{"rotation":[-90,0,0],"translation":[0,3,1.5],"scale":[0.5,0.5,0.5]},"thirdperson_lefthand":{"rotation":[-90,0,0],"translation":[0,3,1.5],"scale":[0.5,0.5,0.5]},"firstperson_righthand":{"rotation":[-95,0,0],"translation":[0,1.25,0],"scale":[0.5,0.5,0.5]},"firstperson_lefthand":{"rotation":[-95,0,0],"translation":[0,1.25,0],"scale":[0.5,0.5,0.5]},"ground":{"rotation":[-30,0,90],"translation":[0,2.5,0],"scale":[0.5,0.5,0.5]},"gui":{"rotation":[-90,45,0],"translation":[-1,-1,0],"scale":[0.4,0.4,0.4]},"head":{"rotation":[50.14,25.75,-27.53],"translation":[-2.5,12.75,-4.5],"scale":[0.5,0.5,0.5]},"fixed":{"rotation":[-90.34,-45.5,-90.23],"translation":[0,0,-1.25],"scale":[0.5,0.5,0.5]}}'

# the patches of the sheet, in pixels: x, y, width, height
$patch = @{
  wood    = @(0, 0, 16, 16)
  leather = @(16, 0, 8, 16)
  iron    = @(24, 0, 8, 16)
  dark    = @(16, 16, 16, 16)
  bright  = @(0, 16, 16, 16)
}

function Paint($material, $u, $v, $bloody) {
  $r = Hash $u $v 7
  switch ($material) {
    'wood' {   # ash: grain along the patch, a darker streak now and then
      $c = if (($v % 5) -eq 0) { C "#6A4A2C" } elseif (($v % 3) -eq 1) { C "#8A6440" } else { C "#7C5836" }
      if ((Hash ([int]($u / 3)) $v 3) -gt 0.86) { $c = C "#5C3E24" }
      return Shade $c (1 + ($r - 0.5) * 0.1)
    }
    'leather' {   # a wound strap, the turns slanting
      $c = if (((($u + $v) % 4) -eq 0)) { C "#3A2416" } else { C "#5E3A22" }
      return Shade $c (1 + ($r - 0.5) * 0.12)
    }
    'iron' { $c = C "#8E8A84"; if ($r -gt 0.8) { $c = C "#7A766F" } }
    'bright' { $c = C "#BDB9B0"; if (($u + $v) % 7 -eq 0) { $c = C "#D2CFC7" }; if ($r -gt 0.85) { $c = C "#A9A59C" } }
    'dark' { $c = C "#55524D"; if ($r -gt 0.75) { $c = C "#47443F" } }
  }
  $c = Shade $c (1 + ($r - 0.5) * 0.12)
  if ($bloody -and (Hash $u $v 23) -lt 0.32) { $c = if ((Hash $u $v 29) -lt 0.5) { C "#5E1010" } else { C "#8E1A16" } }
  return $c
}

function Sheet($path, $bloody) {
  $bmp = New-Object System.Drawing.Bitmap(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  foreach ($m in $patch.Keys) {
    $p = $patch[$m]
    for ($y = 0; $y -lt $p[3]; $y++) { for ($x = 0; $x -lt $p[2]; $x++) {
      # blood only on the iron of the head
      $bmp.SetPixel($p[0] + $x, $p[1] + $y, (Paint $m $x $y ($bloody -and $m -ne 'wood' -and $m -ne 'leather')))
    } }
  }
  $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
}

# a face of size du x dv (model units, one pixel each) on a material's patch; long wooden or leather faces turned so
# the grain runs along them
function Face($material, $du, $dv) {
  $p = $patch[$material]
  $rot = ($dv -gt $du) -and ($material -eq 'wood' -or $material -eq 'leather')
  $w = if ($rot) { $dv } else { $du }; $h = if ($rot) { $du } else { $dv }
  $w = [Math]::Max(0.5, [Math]::Min($w, $p[2])); $h = [Math]::Max(0.5, [Math]::Min($h, $p[3]))
  $uv = '[' + ($p[0] / 2) + ',' + ($p[1] / 2) + ',' + (($p[0] + $w) / 2) + ',' + (($p[1] + $h) / 2) + ']'
  return '{"uv":' + $uv + $(if ($rot) { ',"rotation":90' } else { '' }) + ',"texture":"#t"}'
}

# a box: @(x1, y1, z1, x2, y2, z2, material)
function Box($b) {
  $dx = $b[3] - $b[0]; $dy = $b[4] - $b[1]; $dz = $b[5] - $b[2]; $m = $b[6]
  return '{"from":[' + $b[0] + ',' + $b[1] + ',' + $b[2] + '],"to":[' + $b[3] + ',' + $b[4] + ',' + $b[5] + '],"faces":{' +
    '"north":' + (Face $m $dx $dy) + ',"south":' + (Face $m $dx $dy) + ',' +
    '"east":' + (Face $m $dz $dy) + ',"west":' + (Face $m $dz $dy) + ',' +
    '"up":' + (Face $m $dx $dz) + ',"down":' + (Face $m $dx $dz) + '}}'
}

function Hammer($id, $boxes, $shift = 0) {
  # shifted along the haft (z) to keep within the -16..32 a model may use
  $boxes = @($boxes | ForEach-Object { ,@($_[0], $_[1], ($_[2] + $shift), $_[3], $_[4], ($_[5] + $shift), $_[6]) })
  New-Item -ItemType Directory -Force "$root\models\item" | Out-Null
  $els = ($boxes | ForEach-Object { Box $_ }) -join ','
  foreach ($state in '', '_bloody') {
    Sheet "$root\textures\item\$id$state.png" ($state -ne '')
    $tex = 'iaf:item/' + $id + $state
    $model = '{"texture_size":[32,32],"textures":{"t":"' + $tex + '","particle":"' + $tex + '"},"elements":[' + $els + '],"display":' + $display + '}'
    Set-Content -Path "$root\models\item\$id$state.json" -Value $model -Encoding ascii
  }
  Write-Output "$id done"
}

# a smith's hammer: a short ash haft, a square head with a flared striking face and a cross peen
Hammer "smith_hammer" @(
  @(7.3, 7.3, -7, 8.7, 8.7, 19, 'wood'),
  @(4, 6.5, 17, 12.5, 9.5, 21, 'iron'),
  @(12.5, 6.25, 16.75, 13.5, 9.75, 21.25, 'bright'),
  @(2.5, 7, 17.75, 4, 9, 20.25, 'dark'),
  @(1.5, 7.5, 18.25, 2.5, 8.5, 19.75, 'bright')
)

# a war hammer: a long haft with a leather grip and an iron butt, iron langets up to a head with a hammer face, a
# beak to pierce armour behind it and a spike on top
Hammer "war_hammer" @(
  @(7.25, 7.25, -8, 8.75, 8.75, 27, 'wood'),
  @(6.75, 6.75, -9.5, 9.25, 9.25, -7.5, 'dark'),
  @(7, 7, -6, 9, 9, 6, 'leather'),
  @(7, 7, 17, 9, 9, 24, 'dark'),
  @(6.5, 6.5, 24, 9.5, 9.5, 28.5, 'iron'),
  @(9.5, 6.75, 24.5, 12, 9.25, 28, 'iron'),
  @(12, 6.5, 24.25, 12.75, 9.5, 28.25, 'bright'),
  @(4.5, 7.1, 25, 6.5, 8.9, 27.5, 'iron'),
  @(2.5, 7.4, 25.5, 4.5, 8.6, 27, 'iron'),
  @(0.75, 7.7, 25.9, 2.5, 8.3, 26.6, 'bright'),
  @(7.3, 7.3, 28.5, 8.7, 8.7, 31, 'iron'),
  @(7.65, 7.65, 31, 8.35, 8.35, 33, 'bright')
) -1
