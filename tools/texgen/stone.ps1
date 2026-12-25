function Get-Stone([System.Drawing.Bitmap]$bitmap) {
  $all = New-Object System.Collections.ArrayList
  for ($x = 0; $x -lt 16; $x++) { for ($y = 0; $y -lt 16; $y++) { [void]$all.Add($bitmap.GetPixel($x, $y)) } }
  $best = [double]::MaxValue; $core = $all[0]
  foreach ($c in ($all | Sort-Object { $_.ToArgb() } -Unique)) {
    $sum = 0.0
    foreach ($o in $all) { $sum += [Math]::Sqrt(($c.R - $o.R) * ($c.R - $o.R) + ($c.G - $o.G) * ($c.G - $o.G) + ($c.B - $o.B) * ($c.B - $o.B)) }
    if ($sum -lt $best) { $best = $sum; $core = $c }
  }
  $near = @($all | Sort-Object { ($core.R - $_.R) * ($core.R - $_.R) + ($core.G - $_.G) * ($core.G - $_.G) + ($core.B - $_.B) * ($core.B - $_.B) } | Select-Object -First 90)
  $r = ($near | Measure-Object -Property R -Average).Average; $g = ($near | Measure-Object -Property G -Average).Average; $b = ($near | Measure-Object -Property B -Average).Average
  $random = New-Object System.Random 7
  $stone = New-Object 'System.Drawing.Color[,]' 16, 16
  for ($y = 0; $y -lt 16; $y++) { $x = 0; while ($x -lt 16) {
    $c = $near[$random.Next($near.Count)]; $long = 1 + $random.Next(3)
    for ($i = 0; $i -lt $long -and $x -lt 16; $i++) { $stone[$x, $y] = [System.Drawing.Color]::FromArgb(255, [int]($r * 0.65 + $c.R * 0.35), [int]($g * 0.65 + $c.G * 0.35), [int]($b * 0.65 + $c.B * 0.35)); $x++ }
  } }
  return , $stone
}
