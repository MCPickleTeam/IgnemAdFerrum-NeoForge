# grey base textures for metals that addons bring: every part of every metal, taken from iron's (steel's or bronze's
# if iron has none), made grey and bright so the game can tint it with the metal's colour (iaf_metals/<id>.json "color").
# also the plain item models for them. run after `gradlew :common:packGen` (reads src/generated/texgen/metals.json)
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*-merged.jar" | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = Resolve-Path "$PSScriptRoot\..\.."
$tex = "$root\src\main\resources\assets\iaf\textures\item"
$models = "$root\src\main\resources\assets\iaf\models\item\metal_base"
New-Item -ItemType Directory -Force "$tex\metal_base", $models | Out-Null

$parts = @{}
foreach ($m in (Get-Content "$root\src\generated\texgen\metals.json" -Raw | ConvertFrom-Json)) { foreach ($p in $m.parts) { $parts[$p] = 1 } }
$parts['ingot'] = 1
$parts['nugget'] = 1

function From-Jar($path) {
  $zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
  $e = $zip.GetEntry($path); $s = $e.Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close(); $zip.Dispose()
  return New-Object System.Drawing.Bitmap($ms)
}

foreach ($p in $parts.Keys) {
  $src = $null
  foreach ($metal in 'iron', 'steel', 'bronze') {
    if (Test-Path "$tex\$($metal)_$p.png") { $src = [System.Drawing.Bitmap]::FromFile("$tex\$($metal)_$p.png"); break }
  }
  if ($src -eq $null -and ($p -eq 'ingot' -or $p -eq 'nugget')) { $src = From-Jar "assets/minecraft/textures/item/iron_$p.png" }
  if ($src -eq $null) { Write-Host "no source for $p"; continue }
  # greyscale, then stretch so the brightest pixel is white: the tint colour shows at full strength
  $max = 1
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
    $c = $src.GetPixel($x, $y); if ($c.A -eq 0) { continue }
    $l = [int]($c.R * 0.3 + $c.G * 0.59 + $c.B * 0.11); if ($l -gt $max) { $max = $l }
  } }
  $out = New-Object System.Drawing.Bitmap($src.Width, $src.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
    $c = $src.GetPixel($x, $y); if ($c.A -eq 0) { continue }
    $l = [Math]::Min(255, [int](($c.R * 0.3 + $c.G * 0.59 + $c.B * 0.11) * 255 / $max))
    $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, $l, $l, $l))
  } }
  $src.Dispose()
  $out.Save("$tex\metal_base\$p.png", [System.Drawing.Imaging.ImageFormat]::Png)
  $out.Dispose()
  Set-Content -Encoding ascii "$models\$p.json" "{ `"parent`": `"minecraft:item/generated`", `"textures`": { `"layer0`": `"iaf:item/metal_base/$p`" } }"
}
Write-Host "bases: $($parts.Count)"
