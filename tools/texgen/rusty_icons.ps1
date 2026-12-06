# Rusty variants of the metal armour icons (the clean ones stay for the later sets): grey metal pixels darken and take
# on rust, unevenly, with spots of it; leather and cloth parts are left as they are.
Add-Type -AssemblyName System.Drawing
$dir = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\item").Path
$pairs = [ordered]@{ iron_helmet = 'rusty_helmet'; iron_cuirass = 'rusty_cuirass'; iron_greaves = 'rusty_greaves';
  iron_vambraces = 'rusty_vambraces'; mail_coif = 'rusty_mail_coif'; mail_hauberk = 'rusty_mail_hauberk';
  mail_chausses = 'rusty_mail_chausses' }
function Hash($x, $y, $s) { $h = (($x * 73856093) -bxor ($y * 19349663) -bxor ($s * 83492791)) -band 0x7FFFFFFF; return ($h % 1000) / 1000.0 }
$seed = 3
foreach ($src in $pairs.Keys) {
  $seed++
  $b = New-Object System.Drawing.Bitmap((Join-Path $dir "$src.png"))
  $out = New-Object System.Drawing.Bitmap($b.Width, $b.Height, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  for ($y = 0; $y -lt $b.Height; $y++) { for ($x = 0; $x -lt $b.Width; $x++) {
    $c = $b.GetPixel($x, $y)
    if ($c.A -lt 10) { continue }
    $max = [Math]::Max($c.R, [Math]::Max($c.G, $c.B)); $min = [Math]::Min($c.R, [Math]::Min($c.G, $c.B))
    $grey = ($max - $min) -lt 28 -and $max -gt 60
    if ($grey) {
      $n = (Hash $x $y $seed) * 0.5 + (Hash ([int]($x / 2)) ([int]($y / 2)) ($seed + 7)) * 0.5
      $t = if ($n -gt 0.72) { 0.62 } elseif ($n -gt 0.45) { 0.32 } else { 0.14 }
      $v = $max * 0.82
      $r = [int]($v * (1 - $t) + 0x8E * $t); $g = [int]($v * 0.98 * (1 - $t) + 0x4E * $t); $bl = [int]($v * 0.95 * (1 - $t) + 0x26 * $t)
      $c = [System.Drawing.Color]::FromArgb($c.A, [Math]::Min(255, $r), [Math]::Min(255, $g), [Math]::Min(255, $bl))
    }
    $out.SetPixel($x, $y, $c)
  } }
  $b.Dispose()
  $out.Save((Join-Path $dir "$($pairs[$src]).png"), [System.Drawing.Imaging.ImageFormat]::Png)
}
