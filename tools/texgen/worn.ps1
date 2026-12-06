# IAF worn looks: the textures drawn on the body for each worn thing, painted face by face (WornPaint, WornLooks),
# with their dirt and blood masks (WornGen.Soil).
# Usage: powershell -NoProfile -File tools/texgen/worn.ps1   (writes tools/texgen/out/entity/worn; copy into
# src/main/resources/assets/iaf/textures/entity/worn)
$s = $PSScriptRoot
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -Path "$s\WornGen.cs", "$s\WornPaint.cs", "$s\WornLooks.cs"
$out = "$s\out\entity\worn"; New-Item -ItemType Directory -Force $out | Out-Null
[WornLooks]::Generate((Resolve-Path $out).Path)
