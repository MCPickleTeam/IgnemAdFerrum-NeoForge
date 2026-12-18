Add-Type -AssemblyName System.Drawing
$vanilla = Join-Path ([IO.Path]::GetTempPath()) "iaf_book_vanilla"
$textures = Join-Path $PSScriptRoot "..\..\src\main\resources\assets\iaf\textures"

function Gray($src, $dst, [double]$light, [int]$r, [int]$g, [int]$b) {
    $in = [System.Drawing.Bitmap]::FromFile($src)
    $out = New-Object System.Drawing.Bitmap $in.Width, $in.Height
    for ($y = 0; $y -lt $in.Height; $y++) { for ($x = 0; $x -lt $in.Width; $x++) {
        $c = $in.GetPixel($x, $y)
        $l = (0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B) / 255.0 * $light
        $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, [Math]::Min(255, [int]($r * $l)), [Math]::Min(255, [int]($g * $l)), [Math]::Min(255, [int]($b * $l))))
    } }
    $out.Save($dst, [System.Drawing.Imaging.ImageFormat]::Png); $in.Dispose(); $out.Dispose()
}

Gray "$vanilla\block\snow.png" "$textures\block\ash_layer.png" 0.62 255 248 240

$stick = [System.Drawing.Bitmap]::FromFile("$vanilla\item\stick.png")
$string = [System.Drawing.Bitmap]::FromFile("$vanilla\item\string.png")
$drill = New-Object System.Drawing.Bitmap 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $a = $stick.GetPixel($x, $y)
    if ($a.A -gt 0) { $drill.SetPixel($x, $y, $a) }
} }
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
    $b = $stick.GetPixel(15 - $x, $y)
    if ($b.A -gt 0 -and $y -ge 6) { $drill.SetPixel($x, $y, $b) }
} }
for ($y = 5; $y -lt 11; $y++) { for ($x = 5; $x -lt 11; $x++) {
    $s = $string.GetPixel($x, $y)
    if ($s.A -gt 0 -and $drill.GetPixel($x, $y).A -gt 0) { $drill.SetPixel($x, $y, $s) }
} }
$drill.Save("$textures\item\fire_drill.png", [System.Drawing.Imaging.ImageFormat]::Png)
"hearth textures"
