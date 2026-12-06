# The blood mask laid over bodies that bleed (players and humanoid foes, the 64 x 64 skin layout): blotches and
# runs of dark red on the head, body, arms and legs, thickest on the torso; alpha is how soon a pixel shows.
Add-Type -AssemblyName System.Drawing
$out = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\entity").Path + "\body_blood.png"
$b = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
# regions of the skin (x, y, w, h, weight): head, body, right arm, right leg, left leg, left arm
$regions = @(@(0, 0, 32, 16, 0.85), @(16, 16, 24, 16, 1.0), @(40, 16, 16, 16, 0.95), @(0, 16, 16, 16, 0.8),
  @(16, 48, 16, 16, 0.8), @(32, 48, 16, 16, 0.95))
$rnd = New-Object System.Random 77
function Hash($x, $y, $s) { $h = [uint32](($x * 374761393 + $y * 668265263 + $s * 1442695041) -band 0x7FFFFFFF); $h = ($h -bxor ($h -shr 13)) * 1274126177; return (($h -bxor ($h -shr 16)) -band 0xFFFF) / 65535.0 }
foreach ($r in $regions) {
  for ($y = $r[1]; $y -lt $r[1] + $r[3]; $y++) { for ($x = $r[0]; $x -lt $r[0] + $r[2]; $x++) {
    $blot = (Hash ([int]($x / 3)) ([int]($y / 3)) 5) * 0.65 + (Hash $x $y 9) * 0.35
    $run = (Hash $x 0 13) -gt 0.82 -and ((Hash $x ([int]($y / 2)) 17) -gt 0.3)      # a run of blood down the piece
    $v = [Math]::Max($blot * $r[4], $(if ($run) { 0.75 * $r[4] } else { 0 }))
    if ($v -lt 0.38) { continue }
    $a = [int]([Math]::Min(1.0, ($v - 0.38) / 0.45) * 255)
    $c = if ((Hash $x $y 21) -gt 0.5) { [System.Drawing.Color]::FromArgb($a, 0x6E, 0x0E, 0x0A) } else { [System.Drawing.Color]::FromArgb($a, 0x8C, 0x16, 0x10) }
    $b.SetPixel($x, $y, $c)
  } }
}
$b.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
