Add-Type -AssemblyName System.Drawing
$dir = Join-Path $PSScriptRoot '..\..\src\main\resources\assets\iaf\textures\block'
foreach ($wood in 'aspen','baobab','cedar','cypress','fir','larch','mahogany','mangrove','maple','pine','redwood','willow','olive','palm') {
    $planks = New-Object Drawing.Bitmap (Join-Path $dir "${wood}_planks.png")
    $rings = New-Object Drawing.Bitmap (Join-Path $dir "${wood}_log_top.png")
    $n = $planks.Width; $sum = @(0, 0, 0); $all = @()
    for ($x = 0; $x -lt $n; $x++) { for ($y = 0; $y -lt $n; $y++) { $p = $planks.GetPixel($x, $y); $all += $p; $sum[0] += $p.R; $sum[1] += $p.G; $sum[2] += $p.B } }
    $mean = $sum | ForEach-Object { $_ / ($n * $n) }; $light = ($mean | Measure-Object -Sum).Sum
    $rows = 0..($n - 1) | Where-Object { $y = $_; $s = 0; for ($x = 0; $x -lt $n; $x++) { $p = $planks.GetPixel($x, $y); $s += $p.R + $p.G + $p.B }; $s / $n -gt $light * 0.93 }
    $side = New-Object Drawing.Bitmap $n, $n; $top = New-Object Drawing.Bitmap $n, $n
    for ($x = 0; $x -lt $n; $x++) {
        $row = $rows[($x * 5) % $rows.Count]
        for ($y = 0; $y -lt $n; $y++) {
            $p = $planks.GetPixel($y, $row); $s = $p.R + $p.G + $p.B
            $rgb = @($p.R, $p.G, $p.B); if ($s -lt $light * 0.85) { $rgb = $mean }
            $k = 1.03; if ($x -eq 0 -or $x -eq $n - 1) { $k = 0.86 } elseif ($x % 5 -eq 2) { $k = 0.95 }
            $c = $rgb | ForEach-Object { [int][Math]::Min(255, $_ * $k) }
            $side.SetPixel($x, $y, [Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2]))
            $q = $rings.GetPixel($x, $y); $edge = [Math]::Min([Math]::Min($x, $y), [Math]::Min($n - 1 - $x, $n - 1 - $y))
            if ($edge -eq 0) { $c = $mean | ForEach-Object { [int]($_ * 0.82) }; $q = [Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2]) }
            $top.SetPixel($x, $y, $q)
        }
    }
    $side.Save((Join-Path $dir "stripped_${wood}_log_side.png")); $top.Save((Join-Path $dir "stripped_${wood}_log_top.png"))
    $planks.Dispose(); $rings.Dispose(); $side.Dispose(); $top.Dispose()
}
