$s = $PSScriptRoot
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -Path "$s\WornGen.cs", "$s\WornPaint.cs", "$s\WornLooks.cs"
$out = "$s\out\entity\worn"; New-Item -ItemType Directory -Force $out | Out-Null
[WornLooks]::Generate((Resolve-Path $out).Path)
