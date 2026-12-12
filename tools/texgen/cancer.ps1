# the bog cancer n the bolotnyk: spawn eggs (vanilla spider egg recoloured), n the bolotnyk skin from the cancers
param([string]$jar = (Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*-merged.jar" | Select-Object -First 1).FullName)
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$tex = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures").Path
function C($h) { [System.Drawing.ColorTranslator]::FromHtml($h) }
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
$entry = $zip.GetEntry("assets/minecraft/textures/item/spider_spawn_egg.png")
$s = $entry.Open(); $ms = New-Object System.IO.MemoryStream; $s.CopyTo($ms); $s.Close(); $zip.Dispose()
$egg = New-Object System.Drawing.Bitmap($ms)
$out = New-Object System.Drawing.Bitmap($egg.Width, $egg.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $egg.Height; $y++) { for ($x = 0; $x -lt $egg.Width; $x++) {
  $c = $egg.GetPixel($x, $y); if ($c.A -eq 0) { continue }
  $l = ($c.R * 0.3 + $c.G * 0.59 + $c.B * 0.11) / 255.0
  # the spider egg's red eyes become the cancer's orange ones, the rest its dark reddish shell
  $spot = $c.R -gt $c.G + 30
  $t = if ($spot) { C "#FFA100" } else { C "#5A1A12" }
  $k = if ($spot) { 1.3 } else { 1.9 }
  $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, [Math]::Min(255, [int]($t.R * $l * $k)), [Math]::Min(255, [int]($t.G * $l * $k)), [Math]::Min(255, [int]($t.B * $l * $k))))
} }
$out.Save("$tex\item\cancer_spawn_egg.png", [System.Drawing.Imaging.ImageFormat]::Png)

# the bolotnyk: the cancers own texture, shell gone mossy bog green w/ moss specks, the orange eyes a sick red
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
$src = [System.Drawing.Bitmap]::FromFile("$tex\entity\cancer.png")
$bol = New-Object System.Drawing.Bitmap($src.Width, $src.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$shell = C "#46552A"; $moss = C "#6F7E34"; $eye = C "#C8281A"
for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) {
  $c = $src.GetPixel($x, $y); if ($c.A -eq 0) { continue }
  $l = ($c.R * 0.3 + $c.G * 0.59 + $c.B * 0.11) / 255.0
  if ($c.R -gt 150 -and $c.G -gt 70 -and $c.B -lt 80) { $t = $eye; $k = 0.6 + $l * 0.5 }
  else { $t = if ((Hash $x $y 7) -lt 0.16) { $moss } else { $shell }; $k = 0.38 + $l * 2.4 }
  $bol.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, [Math]::Min(255, [int]($t.R * $k)), [Math]::Min(255, [int]($t.G * $k)), [Math]::Min(255, [int]($t.B * $k))))
} }
$src.Dispose()
$bol.Save("$tex\entity\bolotnyk.png", [System.Drawing.Imaging.ImageFormat]::Png)

# its egg: the spider egg again, moss n red
$out2 = New-Object System.Drawing.Bitmap($egg.Width, $egg.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $egg.Height; $y++) { for ($x = 0; $x -lt $egg.Width; $x++) {
  $c = $egg.GetPixel($x, $y); if ($c.A -eq 0) { continue }
  $l = ($c.R * 0.3 + $c.G * 0.59 + $c.B * 0.11) / 255.0
  $spot = $c.R -gt $c.G + 30
  $t = if ($spot) { $eye } else { $shell }
  $k = if ($spot) { 1.4 } else { 1.8 }
  $out2.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, [Math]::Min(255, [int]($t.R * $l * $k)), [Math]::Min(255, [int]($t.G * $l * $k)), [Math]::Min(255, [int]($t.B * $l * $k))))
} }
$out2.Save("$tex\item\bolotnyk_spawn_egg.png", [System.Drawing.Imaging.ImageFormat]::Png)
