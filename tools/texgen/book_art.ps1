param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*-merged.jar" | Where-Object { $_.Name -notlike "*sources*" } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
Add-Type -ReferencedAssemblies System.Drawing -Path "$PSScriptRoot\BookArt.cs", "$PSScriptRoot\BookScenes.cs"
$vanilla = Join-Path ([IO.Path]::GetTempPath()) "iaf_book_vanilla"
if (-not (Test-Path "$vanilla\block\oak_log.png")) {
    $zip = [IO.Compression.ZipFile]::OpenRead($jar)
    foreach ($e in $zip.Entries) {
        if ($e.FullName -like "assets/minecraft/textures/*.png") {
            $dest = Join-Path $vanilla ($e.FullName.Substring("assets/minecraft/textures/".Length))
            New-Item -ItemType Directory -Force (Split-Path $dest) | Out-Null
            [IO.Compression.ZipFileExtensions]::ExtractToFile($e, $dest, $true)
        }
    }
    $zip.Dispose()
}
$textures = Join-Path $PSScriptRoot "..\..\src\main\resources\assets\iaf\textures"
[BookArt]::Roots($vanilla, (Resolve-Path $textures).Path)
$out = "$textures\book"
New-Item -ItemType Directory -Force $out | Out-Null
Get-ChildItem $out -Filter *.png | Remove-Item
$all = [BookScenes]::All()
foreach ($name in $all.Keys) { $all[$name].Save("$out\$name.png") }
$gui = "$textures\gui\book"
New-Item -ItemType Directory -Force $gui | Out-Null
[BookArt]::Leather().Save("$gui\leather.png")
[BookArt]::Grain().Save("$gui\grain.png")
"$($all.Count) pictures"
