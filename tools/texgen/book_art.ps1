Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -Path "$PSScriptRoot\BookArt.cs", "$PSScriptRoot\BookScenes.cs"
$out = Join-Path $PSScriptRoot "..\..\src\main\resources\assets\iaf\textures\book"
New-Item -ItemType Directory -Force $out | Out-Null
$all = [BookScenes]::All()
foreach ($name in $all.Keys) { $all[$name].Save("$out\$name.png"); }
"$($all.Count) pictures"
$gui = Join-Path $PSScriptRoot "..\..\src\main\resources\assets\iaf\textures\gui\book"
New-Item -ItemType Directory -Force $gui | Out-Null
[BookArt]::Leather().Save("$gui\leather.png")
[BookArt]::Grain().Save("$gui\grain.png")
