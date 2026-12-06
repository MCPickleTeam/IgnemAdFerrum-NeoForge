# IAF worn extras: the textures of the raised parts of worn things (rims, ridges, cops, brims, belts), painted from
# the same descriptions the game reads (src/main/resources/assets/iaf/worn_extras/<id>.json).
# Usage: powershell -NoProfile -File tools/texgen/worn_extras.ps1   (writes <id>_extra, _extra_dye, _extra_trim into
# tools/texgen/out/entity/worn; copy into src/main/resources/assets/iaf/textures/entity/worn)
$s = $PSScriptRoot
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -Path "$s\WornPaint.cs", "$s\WornExtras.cs"
$out = "$s\out\entity\worn"; New-Item -ItemType Directory -Force $out | Out-Null
$src = Resolve-Path "$s\..\..\src\main\resources\assets\iaf\worn_extras"
$seed = 60
foreach ($file in Get-ChildItem $src -Filter *.json) {
  $json = Get-Content $file.FullName -Raw -Encoding UTF8 | ConvertFrom-Json
  $w = 64; $h = 32
  if ($json.texture_size) { $w = [int]$json.texture_size[0]; $h = [int]$json.texture_size[1] }
  $id = $file.BaseName
  foreach ($mode in 0, 1, 2) {
    $bmp = New-Object System.Drawing.Bitmap $w, $h
    $i = 0
    foreach ($cube in $json.cubes) {
      $dyed = [bool]$cube.dyed
      [WornExtras]::Box($bmp, [int]$cube.uv[0], [int]$cube.uv[1], [int]$cube.size[0], [int]$cube.size[1], [int]$cube.size[2],
          [string]$cube.material, [string]$cube.color, $seed + $i * 7, $dyed, $mode)
      $i++
    }
    if ($mode -eq 1) { [WornExtras]::Brighten($bmp) }
    $suffix = @("_extra", "_extra_dye", "_extra_trim")[$mode]
    $bmp.Save("$out\$id$suffix.png", [System.Drawing.Imaging.ImageFormat]::Png)
  }
  $seed += 13
}
