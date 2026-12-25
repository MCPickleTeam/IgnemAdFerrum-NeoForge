param([string]$sheet)
Add-Type -AssemblyName System.Drawing
$dir = "$PSScriptRoot\..\..\src\main\resources\assets\iaf\textures\entity\banner"
New-Item -ItemType Directory -Force $dir | Out-Null; $dir = (Resolve-Path $dir).Path
$cloth = New-Object 'char[,]' 20, 40
function Half([int]$top, $rows) {
  for ($j = 0; $j -lt $rows.Count; $j++) { for ($i = 0; $i -lt 10; $i++) { $c = $rows[$j][$i]; if ($c -ne '.') { $cloth[$i, ($top + $j)] = $c; $cloth[(19 - $i), ($top + $j)] = $c } } }
}
Half 9 @('.......Y..','......YGY.','.....gYGY.','.....YGgYG','....gYGYgY','....YGYGYG','....gYGYgY','.....YGYGY','......gYGY','.......GYg','........GY','.......RRR','.......rRR','........GG','.......GgG','......GgGg','.....GgG.G','.....g.g.G')
Half 0 @('GGGGGGGGGG','RRKRRKRRKR','RKRKKRKKRK','RRKRRKRRKR','GGGGGGGGGG')
Half 31 @('RRRRRRRRRR','KRKKRRKKRK','RRKRRRRKRR','RKRRKKRRKR','KRRKRRKRRK','RKRRKKRRKR','RRKRRRRKRR','KRKKRRKKRK','RRRRRRRRRR')
$light = New-Object System.Collections.Hashtable ([StringComparer]::Ordinal)
$light['Y'] = 255; $light['G'] = 222; $light['g'] = 176; $light['R'] = 235; $light['r'] = 180; $light['K'] = 230
$parts = [ordered]@{ ternus_gold = 'YGg'; ternus_red = 'Rr'; ternus_black = 'K' }
foreach ($id in $parts.Keys) {
  $b = New-Object System.Drawing.Bitmap 64, 64
  for ($x = 0; $x -lt 20; $x++) { for ($y = 0; $y -lt 40; $y++) {
    $c = [string]$cloth[$x, $y]
    if ($cloth[$x, $y] -ne [char]0 -and $parts[$id].Contains($c)) { $v = $light[$c]; $p = [System.Drawing.Color]::FromArgb(255, $v, $v, $v); $b.SetPixel(1 + $x, 1 + $y, $p); $b.SetPixel(22 + $x, 1 + $y, $p) }
  } }
  $b.Save("$dir\$id.png"); $b.Dispose()
}
