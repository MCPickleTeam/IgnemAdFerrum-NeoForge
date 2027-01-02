# Ore overlays. The vanilla ores are lifted off their stone, tin and silver take the shape of iron and gold,
# a poor ore keeps only the smaller grains of the rich one.
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = (Resolve-Path "$PSScriptRoot\..\..\src\main\resources\assets\epos\textures\block").Path
$jar = Get-ChildItem "$PSScriptRoot\..\..\build\moddev\artifacts\minecraft-patched-*-merged.jar" | Select-Object -Last 1
$zip = [System.IO.Compression.ZipFile]::OpenRead($jar.FullName)
function Read-Vanilla($name) {
  $stream = $zip.GetEntry("assets/minecraft/textures/block/$name.png").Open()
  $copy = New-Object System.IO.MemoryStream; $stream.CopyTo($copy); $stream.Dispose()
  New-Object System.Drawing.Bitmap($copy)
}
function Get-Lum($c) { 0.3 * $c.R + 0.59 * $c.G + 0.11 * $c.B }
function Get-Chroma($c) { [Math]::Max([Math]::Max($c.R, $c.G), $c.B) - [Math]::Min([Math]::Min($c.R, $c.G), $c.B) }
function Save-Overlay($grid, $name) {
  $out = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
  foreach ($at in $grid.Keys) { $out.SetPixel($at % 16, [Math]::Floor($at / 16), $grid[$at]) }
  $out.Save("$root\$name.png", [System.Drawing.Imaging.ImageFormat]::Png); $out.Dispose()
}
function Get-Poor($grid) {
  $seen = @{}; $grains = @()
  foreach ($start in ($grid.Keys | Sort-Object)) {
    if ($seen[$start]) { continue }
    $grain = New-Object System.Collections.ArrayList; $queue = New-Object System.Collections.Queue
    $queue.Enqueue($start); $seen[$start] = $true
    while ($queue.Count) {
      $at = $queue.Dequeue(); [void]$grain.Add($at); $x = $at % 16; $y = [Math]::Floor($at / 16)
      foreach ($step in @(@(1, 0), @(-1, 0), @(0, 1), @(0, -1))) {
        $nx = $x + $step[0]; $ny = $y + $step[1]; $next = [int]($ny * 16 + $nx)
        if ($nx -ge 0 -and $nx -lt 16 -and $ny -ge 0 -and $ny -lt 16 -and $grid.ContainsKey($next) -and -not $seen[$next]) {
          $seen[$next] = $true; $queue.Enqueue($next)
        }
      }
    }
    $grains += , $grain
  }
  $poor = @{}; $most = $grid.Count * 0.45
  foreach ($grain in ($grains | Sort-Object { $_.Count })) {
    if ($poor.Count -and $poor.Count + $grain.Count -gt $most) { break }
    foreach ($at in $grain) { $poor[$at] = $grid[$at] }
  }
  $poor
}
function Get-Recoloured($grid, $tones) {
  $lums = @($grid.Values | ForEach-Object { Get-Lum $_ } | Sort-Object); $new = @{}
  foreach ($at in $grid.Keys) {
    $lum = Get-Lum $grid[$at]; $rank = @($lums | Where-Object { $_ -lt $lum }).Count / $lums.Count
    $y = [int][Math]::Floor($at / 16)
    $new[[int]($y * 16 + 15 - $at % 16)] = [System.Drawing.ColorTranslator]::FromHtml($tones[[Math]::Min($tones.Count - 1, [int][Math]::Floor($rank * $tones.Count))])
  }
  $new
}
$stone = Read-Vanilla "stone"; $rich = @{}
foreach ($ore in "iron", "copper", "gold", "coal", "redstone", "lapis", "diamond", "emerald") {
  $light = Read-Vanilla "$($ore)_ore"; $deep = Read-Vanilla "deepslate_$($ore)_ore"; $grid = @{}
  foreach ($y in 0..15) { foreach ($x in 0..15) {
    $c = $light.GetPixel($x, $y); if ($c -eq $stone.GetPixel($x, $y)) { continue }
    if ($(if ($ore -eq "coal") { (Get-Lum $c) -lt 75 } else { $c -eq $deep.GetPixel($x, $y) -or (Get-Chroma $c) -gt 30 })) { $grid[[int]($y * 16 + $x)] = $c }
  } }
  $rich[$ore] = $grid
}
$zip.Dispose()
$rich["tin"] = Get-Recoloured $rich["iron"] @("#4F6468", "#6C8A8D", "#8FB0B1", "#B4CFCE", "#DCECEA")
$rich["moralite"] = Get-Recoloured $rich["iron"] @("#2A1613", "#412520", "#59342E", "#71463F", "#8C5D55")
$rich["silver"] = Get-Recoloured $rich["gold"] @("#62625F", "#8B8B8A", "#B2B2B3", "#D8D8DA", "#F6F6F8")
foreach ($ore in $rich.Keys) {
  Save-Overlay $rich[$ore] "$($ore)_ore"
  Save-Overlay (Get-Poor $rich[$ore]) "poor_$($ore)_ore"
}
"ore overlays done"

# The map sign of a deposit: crossed hammers. # ink, o fill
$rows = @(".##.....##.", "#oo#...#oo#", "#ooo#.#ooo#", ".#oo###oo#.", "..###o###..", "....#o#....", "...#o#o#...", "..#o#.#o#..", ".#o#...#o#.", "#o#.....#o#", ".#.......#.")
$sign = New-Object System.Drawing.Bitmap(11, 11, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
foreach ($y in 0..10) { foreach ($x in 0..10) {
  $dot = $rows[$y][$x]; if ($dot -eq '.') { continue }
  $sign.SetPixel($x, $y, $(if ($dot -eq '#') { [System.Drawing.Color]::Black } else { [System.Drawing.Color]::White }))
} }
$sign.Save("$root\..\gui\map\signs\deposit.png", [System.Drawing.Imaging.ImageFormat]::Png)
