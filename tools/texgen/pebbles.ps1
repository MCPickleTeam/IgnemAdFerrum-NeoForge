# Pebble icons: one template filled with the colours of each natural stone (its block's texture). The list is
# pebbles.txt, "<icon>=<block texture>" a line; a new stone needs only a line there.
# Usage: powershell -NoProfile -File tools/texgen/pebbles.ps1
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*.jar" | Where-Object { $_.Name -notmatch 'sources|merged' } | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
function Texture($id) {
  $ns, $path = $id -split ':'
  if ($ns -eq 'iaf') { return New-Object System.Drawing.Bitmap "$tex\$path.png" }
  $s = $zip.GetEntry("assets/minecraft/textures/$path.png").Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close()
  return New-Object System.Drawing.Bitmap $ms
}
# 0 the outline (darkened), 1..4 the stone's own shades, dark to light
$template = @("................", "................", "................", ".....0000.......", "....0344300.....", "...034443320....",
              "...0344333210...", "...0333332210...", "...0233322210...", "....01222110.00.", ".....000000.0340", ".000.......03320",
              "03430......02210", "033210......000.", ".02110..........", "..000...........")
foreach ($line in Get-Content "$PSScriptRoot\pebbles.txt") {
  if (-not $line.Trim()) { continue }
  $name, $source = $line.Trim() -split '='
  $block = Texture $source
  $shades = @(for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $block.GetPixel($x, $y) } }) | Sort-Object { 0.3 * $_.R + 0.59 * $_.G + 0.11 * $_.B }
  $out = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $k = $template[$y][$x]; if ($k -eq '.') { continue }
    $n = [int][string]$k
    $c = $shades[@(8, 24, 90, 170, 245)[$n]]
    # the stones are flat in colour: pull the shades apart a little, so it reads as round
    $f = @(0.5, 0.78, 0.92, 1.05, 1.18)[$n]
    $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * $f)), [Math]::Min(255, [int]($c.G * $f)), [Math]::Min(255, [int]($c.B * $f))))
  } }
  $out.Save("$tex\item\$name.png")
}
$zip.Dispose()
