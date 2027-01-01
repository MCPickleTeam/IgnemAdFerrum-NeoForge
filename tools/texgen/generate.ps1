$s = $PSScriptRoot
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -Path "$s\TexGen.cs", "$s\UiGen.cs"
$out = "$s\out"; New-Item -ItemType Directory -Force "$out\block", "$out\item", "$out\gui\map", "$out\menu" | Out-Null
$T = (Resolve-Path "$s\..\..\src\main\resources\assets\epos\textures").Path
function Pal { [TexGen]::Ramp([string[]]$args) }

$species = [ordered]@{
  aspen    = @(11, (Pal "#6A675E" "#858175" "#A09B8F" "#B8B3A7" "#CDC9BE"), (Pal "#9C8460" "#B39A73" "#C6AE86" "#D5BF98" "#E1CEA9"), (Pal "#8E7A5C" "#A48E6D" "#B8A17E" "#C8B28E" "#D6C19D"), (Pal "#4E5A26" "#62702F" "#788838" "#8DA042" "#A2B44E"))
  baobab   = @(12, (Pal "#554B43" "#695E54" "#7D7165" "#918476" "#A39687"), (Pal "#8A6A48" "#A07D57" "#B49067" "#C4A077" "#D2AF87"), (Pal "#7C6146" "#917356" "#A48465" "#B49473" "#C2A281"), (Pal "#3E4A22" "#4F5D2B" "#617135" "#73843F" "#85974A"))
  cedar    = @(13, (Pal "#44291F" "#573428" "#6A4032" "#7C4C3C" "#8E5946"), (Pal "#8A4F36" "#A05F42" "#B5704F" "#C6815D" "#D4916B"), (Pal "#7A4630" "#8E553B" "#A16446" "#B27352" "#C1825E"), (Pal "#22352E" "#2C4339" "#375244" "#43624F" "#50725B"))
  cypress  = @(14, (Pal "#3B3730" "#4C473E" "#5E574C" "#6F675A" "#807768"), (Pal "#8C7656" "#A18966" "#B49B76" "#C4AB86" "#D2BA96"), (Pal "#806C50" "#94805F" "#A6916E" "#B6A07C" "#C4AE8A"), (Pal "#1F3020" "#283D29" "#324B33" "#3C593D" "#476847"))
  fir      = @(15, (Pal "#302E2B" "#403D38" "#514D46" "#625D55" "#736D63"), (Pal "#8E7656" "#A38866" "#B69A76" "#C6AA86" "#D3B995"), (Pal "#7E684C" "#927A5B" "#A48B69" "#B49A77" "#C2A885"), (Pal "#1C2E28" "#253B33" "#2E483E" "#38564A" "#426456"))
  larch    = @(7,  (Pal "#2E241E" "#3E3027" "#4F3D31" "#614B3B" "#735A47"), (Pal "#6B4A33" "#86603F" "#A0774F" "#B48A5F" "#C49C70"), (Pal "#5E4330" "#77573D" "#8F6A4B" "#A37C59" "#B38C67"), (Pal "#26361E" "#334728" "#425A32" "#536E3D" "#64804A"))
  mahogany = @(16, (Pal "#35201A" "#462A22" "#58352A" "#6A4033" "#7C4C3D"), (Pal "#6A3324" "#80402E" "#954D38" "#A85B43" "#B9694E"), (Pal "#5E2E21" "#733A2A" "#874634" "#99533E" "#AA6049"), (Pal "#1E3A1E" "#274A26" "#305A2F" "#3A6B38" "#447C42"))
  mangrove = @(17, (Pal "#43281F" "#553329" "#683F33" "#7A4B3D" "#8C5848"), (Pal "#7A3F2E" "#904E3A" "#A55D47" "#B76C54" "#C77B61"), (Pal "#6E3A2A" "#844836" "#985642" "#AA644E" "#BA725A"), (Pal "#2B4220" "#365329" "#426532" "#4F773C" "#5C8946"))
  maple    = @(18, (Pal "#463D35" "#584D43" "#6A5E52" "#7C6E60" "#8D7E6F"), (Pal "#8E6A44" "#A47E54" "#B89265" "#C8A378" "#D6B48B"), (Pal "#7E5A36" "#946C43" "#A97F51" "#BA9061" "#C9A173"), (Pal "#6E2E1A" "#863A20" "#9E4828" "#B45831" "#C8683A"))
  beech    = @(22, (Pal "#6E6E69" "#7C7C76" "#8A8A83" "#97978F" "#A4A49B"), (Pal "#936B4C" "#A97E5B" "#BD926B" "#CDA47C" "#DAB48D"), (Pal "#866146" "#9C7453" "#B08762" "#C09771" "#CEA680"), (Pal "#2F4A1E" "#3D5C27" "#4C6F31" "#5C833C" "#6D9648"))
  hornbeam = @(23, (Pal "#54544C" "#64645A" "#747469" "#848478" "#939386"), (Pal "#9A8A6C" "#AF9F7F" "#C2B291" "#D1C2A2" "#DED0B2"), (Pal "#8C7E62" "#A19274" "#B4A585" "#C4B595" "#D2C4A5"), (Pal "#34521F" "#446629" "#557A34" "#668E40" "#78A14D"))
  linden   = @(24, (Pal "#3F3A33" "#504A41" "#625B50" "#746C5F" "#857C6E"), (Pal "#A08A63" "#B59F76" "#C8B289" "#D7C29A" "#E4D1AB"), (Pal "#937E5A" "#A8926B" "#BBA57C" "#CBB58C" "#D8C39B"), (Pal "#40602A" "#507335" "#618741" "#739B4E" "#86AE5D"))
  pine     = @(19, (Pal "#452D20" "#583A29" "#6C4733" "#7F563E" "#926549"), (Pal "#9C7248" "#B28457" "#C59667" "#D4A677" "#E0B587"), (Pal "#8E6640" "#A2784E" "#B4895D" "#C3996B" "#D0A779"), (Pal "#1F3324" "#28412D" "#314F36" "#3B5E40" "#466D4A"))
  redwood  = @(20, (Pal "#52271C" "#663125" "#7B3C2E" "#8F4837" "#A25541"), (Pal "#8E4A34" "#A45A41" "#B86A4F" "#C97A5D" "#D78A6B"), (Pal "#803F2C" "#954E38" "#A85D45" "#B96C52" "#C77B5F"), (Pal "#203A2C" "#294937" "#335843" "#3D6850" "#48785D"))
  willow   = @(21, (Pal "#37352A" "#474435" "#575441" "#68644D" "#787459"), (Pal "#8C8160" "#A1956F" "#B4A87F" "#C3B78E" "#D0C49C"), (Pal "#7E7456" "#928765" "#A49874" "#B3A782" "#C0B490"), (Pal "#3C5426" "#4A672F" "#5A7B39" "#6A8F44" "#7AA24F"))
}
foreach ($name in $species.Keys) {
  $p = $species[$name]; $seed = $p[0]
  [TexGen]::Save([TexGen]::LogSide($seed, $p[1]), "$out\block\${name}_log_side.png")
  [TexGen]::Save([TexGen]::LogTop($seed, $p[1], $p[2]), "$out\block\${name}_log_top.png")
  [TexGen]::Save([TexGen]::Planks($seed, $p[3]), "$out\block\${name}_planks.png")
  [TexGen]::Save([TexGen]::Leaves($seed, $p[4]), "$out\block\${name}_leaves.png")
  [TexGen]::Save([TexGen]::Door($seed, $p[3], $false), "$out\block\${name}_planks_door_bottom.png")
  [TexGen]::Save([TexGen]::Door($seed, $p[3], $true), "$out\block\${name}_planks_door_top.png")
  [TexGen]::Save([TexGen]::Trapdoor($seed, $p[3]), "$out\block\${name}_planks_trapdoor.png")
}

[TexGen]::Save([TexGen]::Recolour("$T\block\red_slate.png", (Pal "#7A3A1E" "#93482A" "#AC5734" "#C1673F" "#D4794B")), "$out\block\autumn_slate.png")
[TexGen]::Save([TexGen]::BricksFrom("$out\block\autumn_slate.png", 5, -34), "$out\block\autumn_slate_bricks.png")
[TexGen]::Save([TexGen]::BricksFrom("$T\block\red_slate.png", 3, -30), "$out\block\red_slate_bricks.png")
$moss = New-Object System.Drawing.Bitmap "$T\block\red_slate_bricks_mossy.png"
$bricks = New-Object System.Drawing.Bitmap "$out\block\autumn_slate_bricks.png"
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $m = $moss.GetPixel($x, $y); if ($m.G -gt $m.R + 8 -and $m.G -gt $m.B + 8) { $bricks.SetPixel($x, $y, $m) } } }
$bricks.Save("$out\block\autumn_slate_bricks_mossy.png"); $bricks.Dispose(); $moss.Dispose()

$lime = Pal "#8E8778" "#A39C8C" "#B7B1A1" "#C9C4B5" "#D9D5C8"
foreach ($pair in @(@("grey_granite", "limestone"), @("grey_granite_polished", "limestone_polished"),
                    @("grey_granite_bricks", "limestone_bricks"), @("grey_granite_tiles_bricks", "limestone_tiles_bricks"),
                    @("grey_granite_column", "limestone_column"), @("grey_granite_bricks_mossy", "limestone_bricks_mossy"))) {
  $img = [TexGen]::Recolour("$T\block\$($pair[0]).png", $lime)
  $src = New-Object System.Drawing.Bitmap "$T\block\$($pair[0]).png"
  for ($y = 0; $y -lt $src.Height; $y++) { for ($x = 0; $x -lt $src.Width; $x++) { $m = $src.GetPixel($x, $y); if ($m.G -gt $m.R + 8 -and $m.G -gt $m.B + 8) { $img.SetPixel($x, $y, $m) } } }
  $src.Dispose()
  [TexGen]::Save($img, "$out\block\$($pair[1]).png")
}

[TexGen]::Save([TexGen]::Recolour("$T\item\raw_silver.png", (Pal "#2E3236" "#4E555B" "#6F777E" "#8F979E" "#B1B8BE" "#D2D8DC")), "$out\item\raw_tin.png")

$straw = [TexGen]::Ramp("#8A6A2A", "#A88234", "#C49B40", "#D8B04E", "#E7C462")
$twine = [TexGen]::Ramp("#4A3420", "#64472C", "#7E5B38")
$b = [TexGen]::LogSide(31, $straw)
for ($x = 0; $x -lt 16; $x++) { $b.SetPixel($x, 7, $twine[1]); $b.SetPixel($x, 8, $twine[0]); $b.SetPixel($x, 6, [System.Drawing.Color]::FromArgb(255, [int]($b.GetPixel($x, 6).R * 0.85), [int]($b.GetPixel($x, 6).G * 0.85), [int]($b.GetPixel($x, 6).B * 0.85))) }
$b.SetPixel(10, 7, $twine[2]); $b.SetPixel(11, 7, $twine[2]); $b.SetPixel(10, 8, $twine[1])
[TexGen]::Save($b, "$out\block\farming_straw.png")

function Sprite($name, $rows, $chars, $hexes) {
  $cols = $hexes | ForEach-Object { [System.Drawing.ColorTranslator]::FromHtml($_) }
  [TexGen]::Save([TexGen]::Sprite([string[]]$rows, $chars, $cols), "$out\$name.png")
}
$cattailChars = "osSlLhHtr"
$cattailCols = "#16220F", "#233A1D", "#35502A", "#1C2E17", "#3E5A30", "#33231A", "#4A3424", "#6E6650", "#2C251C"
Sprite "block\cattail_lower" @(
"...s....S...s...", "...s....S...s...", "..ls....S...sL..", "..ls...lS...sL..",
"..ls...lS..lsL..", "...s...lS..ls...", "...sL..lS..ls...", "...sL...S..ls...",
"...sL...S...s...", "..lsL...S...sL..", "..ls...lS...sL..", "..ls...lS..lsL..",
"..lsr..lSr.lsr..", ".rlsrr.lSrrlsrr.", "rr.rrrrrrrrrrrr.", ".r..r..r..r..r..") $cattailChars $cattailCols
Sprite "block\cattail_middle" @(
"....s.....S..s..", "....s....lS..s..", "...ls....lS..sL.", "...ls....lS..sL.",
"...ls.L..lS..sL.", "....s.L...S..s..", "....s.L...S.ls..", "...Ls.L...S.ls..",
"...Ls.....SLls..", "...Ls....lSL.s..", "....s....lSL.s..", "....sl...lS..s..",
"....sl....S..sL.", "...lsl....S..sL.", "...ls.....S..sL.", "...ls.....S..s..") $cattailChars $cattailCols
Sprite "block\cattail_upper" @(
"..........t.....", "....t.....S.....", "....s....hH.....", "...hH....hH..t..",
"...hH....hH..s..", "...hH....hH.hH..", "...hH....hH.hH..", "...hH....hH.hH..",
"...hH.....S.hH..", "....s..L..S.hH..", "....s..L..S..s..", "...ls..L..S..sL.",
"...ls..L.lS..sL.", "...ls..L.lS..sL.", "....s.L..lS..s..", "....s.L...S..s..") $cattailChars $cattailCols
Sprite "item\cattail" @(
"................", "..........oo....", ".........otto...", "........ohHo....",
".......ohhHo....", "......ohhHo..o..", "......ohHHo.oto.", ".....ohhHo.ohHo.",
".....ohHo.ohhHo.", "....oSSo.ohhHo..", "...oSso.ohHo....", "..oLso.oSSo.....",
".oLlsooSso......", ".olsooSso.......", "..ooSSso........", "....ooo.........") $cattailChars $cattailCols

$bulrushChars = "osSbBr"
$bulrushCols = "#16220F", "#253D1E", "#3A5530", "#3F2E1E", "#5A4229", "#2C251C"
Sprite "block\bulrush_lower" @(
"..s.....S....s..", "..s.....S....s..", "..s....sS....s..", "..s....sS...sS..",
"..sS...sS...sS..", "..sS...sS...sS..", "..sS...s....sS..", "..sS...s....s...",
"...S...sS...s...", "...S...sS...s...", "..sS...sS...sS..", "..sS...sS...sS..",
"..sSr..sSr..sSr.", ".rsSrr.sSrrrsSr.", "rr.rrrrrrrrrrrr.", ".r..r..r..r..r..") $bulrushChars $bulrushCols
Sprite "block\bulrush_middle" @(
"...s.....S...s..", "...s.....S...s..", "...sS....S...s..", "...sS...sS...sS.",
"...sS...sS...sS.", "...sS...sS...sS.", "....S...sS...sS.", "....S...s....s..",
"...sS...s....s..", "...sS...sS...s..", "...sS...sS...sS.", "...s....sS...sS.",
"...s....sS...sS.", "...sS...sS...sS.", "...sS...s....s..", "...sS...s....s..") $bulrushChars $bulrushCols
Sprite "block\bulrush_upper" @(
"................", ".........S......", ".........S......", "...s.....S......",
"...s....bS...s..", "...s...BbS...s..", "...sb...bS...s..", "..bsB....S..bs..",
"...sb...sS.BbS..", "...s....sS...s..", "...sS...sS...sS.", "...sS...sS...sS.",
"...sS...sS...sS.", "...sS...s....sS.", "...sS...s....s..", "...sS...s....s..") $bulrushChars $bulrushCols
Sprite "item\bulrush" @(
"................", "...........o....", "..........oSo...", "..........oSo.o.",
".........oSobo..", ".........oSoBo..", "........oSSoo...", "..o....oSSo.....",
".oSo..oSSo......", ".oSSooSSo.......", "..oSSSSo........", "...oSSso........",
"...osso.........", "..oSso..........", "..ooo...........", "................") $bulrushChars $bulrushCols

$pondChars = "owWs"
$pondCols = "#22361E", "#3C5A2E", "#5E7E42", "#2E4724"
Sprite "block\pondweed" @(
"........ww......", ".......wWw..ww..", "......wWw..wWw..", "......ws...wW...",
".ww...s....s....", "wWww..s...s.....", ".wWw..s..ws.ww..", "..ws...s.wW.wWw.",
"...s...s.ww.wws.", "...s..s...s..s..", "..ws..s...s..s..", ".wWws.s..ws..s..",
"..ww.s...wW.ss..", "....s.s..ss.s...", "....s..s.s..s...", "....s..s.s.s....") $pondChars $pondCols

(Get-ChildItem -Recurse -Filter *.png $out).Count

$saltRamp = [TexGen]::Ramp("#C9C3B8", "#DCD7CE", "#E9E5DE", "#F3F0EB", "#FBFAF7")
$saltCrystal = [TexGen]::Ramp("#9A9184", "#CEC7BB", "#E6E1D8", "#FAF8F4", "#FFFFFF", "#D8D2C7")
[TexGen]::Save([TexGen]::SaltSand(41, $saltRamp), "$out\block\salt_sand.png")
[TexGen]::Save([TexGen]::SaltSandstone(42, $saltRamp), "$out\block\salt_sandstone.png")
[TexGen]::Save([TexGen]::Budding("$out\block\salt_sandstone.png", @(
  @(2, 3, 2, 1), @(10, 2, 3, 1), @(6, 8, 2, 1), @(12, 10, 2, 1), @(2, 12, 3, 1)), $saltCrystal), "$out\block\salt_sandstone_budding.png")
[TexGen]::Save([TexGen]::Crystal(@(,@(5, 12, 4, 1)), $saltCrystal, $false), "$out\block\salt_crystal_size0.png")
[TexGen]::Save([TexGen]::Crystal(@(@(8, 13, 2, 1), @(4, 11, 4, 1)), $saltCrystal, $false), "$out\block\salt_crystal_size1.png")
[TexGen]::Save([TexGen]::Crystal(@(@(9, 7, 3, 1), @(10, 12, 3, 1), @(3, 10, 5, 2)), $saltCrystal, $false), "$out\block\salt_crystal_size2.png")
[TexGen]::Save([TexGen]::Crystal(@(@(7, 3, 4, 1), @(11, 9, 3, 1), @(1, 11, 4, 1), @(5, 8, 6, 2), @(10, 13, 2, 1)), $saltCrystal, $false), "$out\block\salt_crystal_size3.png")
[TexGen]::Save([TexGen]::Crystal(@(@(10, 11, 3, 1), @(3, 6, 7, 3)), $saltCrystal, $true), "$out\item\salt_shard.png")

$oliveBark = Pal "#4A463E" "#5E594F" "#736D61" "#878074" "#9A9386"
$oliveWood = Pal "#8C7A58" "#A08C68" "#B39E79" "#C3AE89" "#D1BD98"
$oliveLeaf = Pal "#46553C" "#5A6B4D" "#6F8060" "#869676" "#9DAB8D"
[TexGen]::Save([TexGen]::LogSide(51, $oliveBark), "$out\block\olive_log_side.png")
[TexGen]::Save([TexGen]::LogTop(51, $oliveBark, $oliveWood), "$out\block\olive_log_top.png")
[TexGen]::Save([TexGen]::Leaves(51, $oliveLeaf), "$out\block\olive_leaves.png")

$palmBark = Pal "#5A4632" "#6E583F" "#836A4C" "#977C5A" "#A98D68"
$palmWood = Pal "#9C8460" "#B09770" "#C2A982" "#D0B892" "#DCC6A2"
$palmLeaf = Pal "#3F5A1F" "#4F6E26" "#61822F" "#749639" "#88A945"
$palm = [TexGen]::LogSide(52, $palmBark)
for ($y = 0; $y -lt 16; $y++) { if ($y % 3 -eq 2) { for ($x = 0; $x -lt 16; $x++) { $c = $palm.GetPixel($x, $y); $palm.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int]($c.R * 0.72), [int]($c.G * 0.72), [int]($c.B * 0.72))) } } elseif ($y % 3 -eq 0) { for ($x = 0; $x -lt 16; $x++) { $c = $palm.GetPixel($x, $y); $palm.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [Math]::Min(255, [int]($c.R * 1.08)), [Math]::Min(255, [int]($c.G * 1.08)), [Math]::Min(255, [int]($c.B * 1.08)))) } } }
[TexGen]::Save($palm, "$out\block\palm_log_side.png")
[TexGen]::Save([TexGen]::LogTop(52, $palmBark, $palmWood), "$out\block\palm_log_top.png")
[TexGen]::Save([TexGen]::Leaves(52, $palmLeaf), "$out\block\palm_leaves.png")

$lavChars = "osSpPq"
$lavCols = "#2F3A2B", "#56664C", "#74846A", "#5B3F86", "#7C5BAE", "#A58AD3"
Sprite "block\lavender" @(
"....q.....q.....", "...qP....qP..q..", "...PP....PP.qP..", "..qPp...qPp.PP..",
"...Pp....Pp.Pp.q", "..qPp.q..Pp.Pp.P", "...ps.P...s.ps.P", "...s.qP...s..s.p",
"...s.Pp..s...s.s", "....sPp..s..s..s", "....sp...S..s.S.", "....S.s..S.S..S.",
".....SS.S..S.S..", ".....S.SS..SS...", "......S.S..S....", "......SSS.S.....") $lavChars $lavCols

(Get-ChildItem -Recurse -Filter *.png $out).Count

$fgChars = "osSfFw"
$fgCols = "#4A5236", "#6E7650", "#8E956A", "#A9A894", "#C9C7B6", "#E6E4D8"
Sprite "block\feather_grass" @(
"......wF........", "....FF..Ff..w...", "...F.....fF.F...", "..f...F...f.F...",
".f...F.f..sfFf..", ".f..F..f..s.f.f.", "w..f...s.s..f..f", "...f..s..s...f.w",
"..w..s..s.....F.", ".....s.s........", "....Ss.s..S.....", "....S.sS.S......",
"...S..sSsS......", "...S.SoSoS......", "....SoooS.......", "....oooo........") $fgChars $fgCols

foreach ($w in @(@("olive", 51, (Pal "#7E6D50" "#927F5F" "#A5916F" "#B5A17E" "#C3AF8C")), @("palm", 52, (Pal "#8A7352" "#9E8661" "#B19871" "#C0A780" "#CDB58E")))) {
  [TexGen]::Save([TexGen]::Planks($w[1], $w[2]), "$out\block\$($w[0])_planks.png")
  [TexGen]::Save([TexGen]::Door($w[1], $w[2], $false), "$out\block\$($w[0])_planks_door_bottom.png")
  [TexGen]::Save([TexGen]::Door($w[1], $w[2], $true), "$out\block\$($w[0])_planks_door_top.png")
  [TexGen]::Save([TexGen]::Trapdoor($w[1], $w[2]), "$out\block\$($w[0])_planks_trapdoor.png")
}

$scChars = "opPsirR"
$scCols = "#3E2A1A", "#E6D6B0", "#C9B488", "#A48D62", "#6B5236", "#A0282A", "#6E1A1C"
Sprite "item\map_scroll" @(
"................", "................", "................", "..oooooooooooo..",
".oPppppppppppPPo", "oPpPppippiprpPPo", "oPppiippppRrRpso", "oPpppppiprRrRpso",
"oPppippppppRpPso", "oPPPPPPPPPrRPPso", ".oossssssrRsssPo", "..ooooooorRoooo.",
".........rR.....", "........rR......", "................", "................") $scChars $scCols

[UiGen]::Table(41).Save("$out\gui\map\table.png")
$glyphs = @(
"..........|....##....|....##....|....##....|.########.|.########.|....##....|....##....|....##....|..........",
"..........|..........|..........|..........|.########.|.########.|..........|..........|..........|..........",
"###....###|#........#|#........#|..........|..........|..........|..........|#........#|#........#|###....###",
"....##....|..######..|.##....##.|.#..##..#.|###.##.###|###.##.###|.#..##..#.|.##....##.|..######..|....##....",
"..........|...#......|..##......|.#########|##########|.#########|..##......|...#......|..........|..........",
"##########|#........#|#.######.#|#.#....#.#|#.#....#.#|#.#....#.#|#.#....#.#|#.######.#|#........#|##########",
"....#.....|....#.....|...###....|...###....|..#####...|.#######..|.###+###..|.##+####..|..#####...|...###....",
"...####...|..##..##..|.##....##.|.##....##.|.########.|.##....##.|.##....##.|.##....##.|.##....##.|..........",
".#........|.#######..|.########.|.#######..|.######...|.#........|.#........|.#........|.#........|###.......",
"....##....|...####...|....##....|..######..|.#.####.#.|...####...|...#..#...|...#..#...|..##..##..|..........",
"..........|...####...|.##....##.|#...##...#|#..####..#|#...##...#|.##....##.|...####...|..........|..........",
".#........|.#####....|.######...|.#####.#..|.####.###.|.#.....#..|.#........|.#........|.#........|###.......",
"..........|.##....##.|..##..##..|...####...|....##....|...####...|..##..##..|.##....##.|..........|..........",
"........##|.......###|......###.|.....###..|....###...|...###....|..##+.....|.##.......|##........|#.........",
".....#####|.......###|......##.#|.....##..#|##..##....|#..##.....|#.........|#.........|#.......#.|#########.",
"..........|..........|..........|#........#|.##....##.|...####...|..#.#..#..|.#..#...#.|..........|..........",
"..........|...###....|..#####.#.|.########.|##########|##########|.########.|..........|..........|..........")
[UiGen]::Glyphs([string[]]$glyphs).Save("$out\gui\map\icons.png")
[UiGen]::Compass().Save("$out\gui\map\compass.png")
$markers = @(
"....oooo....|...offffo...|..offffffo..|..offffffo..|..offffffo..|...offffo...|...offffo...|....offo....|....offo....|.....oo.....|............|............",
"..oo........|..ofoooooo..|..offffffo..|..offfffo...|..offfffo...|..offffffo..|..ooooooo...|..o.........|..o.........|..o.........|.ooo........|............",
"....oooo....|..oo.ff.oo..|.o...ff...o.|.o...ff...o.|o....ff....o|offffffffffo|offffffffffo|o....ff....o|.o...ff...o.|.o...ff...o.|..oo.ff.oo..|....oooo....")
[UiGen]::Markers([string[]]$markers).Save("$out\gui\map\markers.png")
[UiGen]::StripTiles("$s\sources\menu_icons_tiles.png").Save("$out\menu\menu_icons.png")

$lbChars = "olLdpPgr"
$lbCols = "#1E120C", "#4A1E18", "#6A2A20", "#84382A", "#E6D6B0", "#BFA982", "#D8C8A0", "#A0282A"
Sprite "item\lore_book" @(
"................", "...oooooooooo...", "..oLLLLLLLLLLo..", "..oLddddddddLoo.",
"..oLdLLLLLLdLoPo", "..oLdLggggLdLoPo", "..oLdLgllgLdLoPo", "..oLdLggggLdLopo",
"..oLdLLLLLLdLoPo", "..oLddddddddLoPo", "..oLLLLLLLLLLoPo", "..olllllllllloPo",
"..oooooooooooopo", "....r.oPPPPPPPo.", "....r..ooooooo..", "................") $lbChars $lbCols

function Cloth($name, $rows, $cols) { Sprite "item\$name" $rows "oabcs" $cols }
Cloth "gambeson" @(
"................", "....oooooooo....", "..oobbbsbbbbo...", ".obbcbbsbbcbbbo.", "obcbbbbsbbbbcbbo", "obbb.obsbbo.bbbo",
"obss.obsbbo.ssbo", ".oo..obsbbo..oo.", ".....ocsbco.....", ".....obsbbo.....", ".....ocsbco.....", ".....obsbbo.....",
".....oassaao....", ".....ooooooo....", "................", "................") @("#3A3020", "#7A6A48", "#948258", "#AE9A6C", "#5A4A30")

$wChars = "olbdrRhHgwW"
$wCols = "#1A1512", "#A39E92", "#77726A", "#4E4A44", "#94522A", "#62341C", "#5E3E24", "#3C2616", "#3E3A36", "#7E5E3A", "#523C24"
function Flip($lines) { return @($lines | ForEach-Object { -join ($_.ToCharArray()[($_.Length - 1)..0]) }) }
function Weapon($name, $steps, $n = 16, $mirror = $false) {
  $g = New-Object 'char[,]' $n, $n
  for ($r = 0; $r -lt $n; $r++) { for ($c = 0; $c -lt $n; $c++) { $g[$r, $c] = '.' } }
  foreach ($step in $steps) {
    $a = $step -split ' '
    switch ($a[0]) {
      'axis' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { $g[($n - 1 - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } }
      'edge' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { if ($t -le $n - 2) { $g[($n - 2 - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } } }
      'under' { for ($t = [int]$a[1]; $t -le [int]$a[2]; $t++) { if ($t -ge 1) { $g[($n - $t), $t] = $a[3][($t - [int]$a[1]) % $a[3].Length] } } }
      'crossw' { $t = [int]$a[1]; for ($k = [int]$a[2]; $k -le [int]$a[3]; $k++) { foreach ($dc in 0, 1) { $rr = $n - 1 - $t + $k; $cc = $t + $k + $dc
                if ($rr -ge 0 -and $rr -lt $n -and $cc -ge 0 -and $cc -lt $n) { $g[$rr, $cc] = $a[4][($k - [int]$a[2]) % $a[4].Length] } } } }
      'cross' { $t = [int]$a[1]; for ($k = [int]$a[2]; $k -le [int]$a[3]; $k++) { $rr = $n - 1 - $t + $k; $cc = $t + $k
                if ($rr -ge 0 -and $rr -lt $n -and $cc -ge 0 -and $cc -lt $n) { $g[$rr, $cc] = $a[4][($k - [int]$a[2]) % $a[4].Length] } } }
    }
  }
  $rows = @()
  for ($r = 0; $r -lt $n; $r++) {
    $line = ''
    for ($c = 0; $c -lt $n; $c++) {
      $ch = $g[$r, $c]
      if ($ch -eq '.') {
        foreach ($d in @(@(-1, 0), @(1, 0), @(0, -1), @(0, 1))) {
          $nr = $r + $d[0]; $nc = $c + $d[1]
          if ($nr -ge 0 -and $nr -lt $n -and $nc -ge 0 -and $nc -lt $n -and $g[$nr, $nc] -ne '.' -and $g[$nr, $nc] -ne 'o') { $ch = 'o'; break }
        }
      }
      $line += $ch
    }
    $rows += $line
  }
  Sprite "item\$name" $(if ($mirror) { Flip $rows } else { $rows }) $wChars $wCols
}
Sprite "item\linen_bandage" @(
"................", "................", "................", ".....oooooo.....", "....obbcccbo....", "...obcccccccbo..",
"...obccaaaccbo..", "...obcab..acbo..", "...obca....bo...", "...obcca..abo...", "...obbcccccbooo.", "....obbbbbbbcco.",
".....oooooo.obco", "............oaao", ".............oo.", "................") "oabcs" @("#4E4232", "#9C8E70", "#CDBF9C", "#E8DDC0", "#7A6A50")
Sprite "item\fencing_manual" @(
"................", "...oooooooooo...", "..obbbbbbbbbbo..", "..obcbbbbbbbbo..", "..obcbbbsbbbbpo.", "..obcbbbsbbbbpo.",
"..obcbbbsbbbbpo.", "..obcbbsssbbbpo.", "..obcbbbsbbbbpo.", "..obcbbbabbbbpo.", "..obcbbbabbbbqo.", "..obcbbbbbbbbqo.",
"..obbbbbbbbbbqo.", "..oaaaaaaaaaaoo.", "...oooooooooo...", "................") "oabcpqs" @("#2E2216", "#4A2E1A", "#6E4528", "#8E5C36", "#E8DDC0", "#BFAF8C", "#C8CCD0")
$g = New-Object 'char[,]' 16, 16
for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) {
  $body = $y -ge 2 -and $y -le 14 -and $x -ge 3 -and $x -le 12
  $sleeve = $y -ge 3 -and $y -le 9 -and ($x -le 2 -or $x -ge 13) -and $x -ge 1 -and $x -le 14
  $ch = '.'
  if ($body -or $sleeve) {
    $ch = if ((($x + $y) % 3) -eq 0 -or ((($x - $y) % 3 + 3) % 3) -eq 0) { 's' } elseif ($x -lt 7 -and $y -lt 9) { 'c' } else { 'b' }
    if ($y -eq 2 -and $x -ge 6 -and $x -le 9) { $ch = 'l' }
    if ($y -eq 14 -and $body) { $ch = 'a' }
    if ($y -eq 9 -and $sleeve) { $ch = 'l' }
  }
  $g[$y, $x] = $ch
} }
$rows = @()
for ($y = 0; $y -lt 16; $y++) { $line = ''; for ($x = 0; $x -lt 16; $x++) {
  $ch = $g[$y, $x]
  if ($ch -eq '.') { foreach ($d in @(@(-1, 0), @(1, 0), @(0, -1), @(0, 1))) { $ny = $y + $d[0]; $nx = $x + $d[1]
      if ($ny -ge 0 -and $ny -lt 16 -and $nx -ge 0 -and $nx -lt 16 -and $g[$ny, $nx] -ne '.') { $ch = 'o'; break } } }
  $line += $ch } ; $rows += $line }
Sprite "item\gambeson" $rows "oabcsl" @("#3A2A18", "#6E5634", "#A88E5A", "#C4AA78", "#7C6440", "#5A4030")
Sprite "item\waffenrock" @(
"................", "....oo....oo....", "...oyyo..oyyo...", "..oRRRyyyyRRRo..", "..oRhRRRRRRRro..", "..oRhRRRRRRRro..",
"..oRhRRRRRRRro..", "..obbbbkkbbbbo..", "..oRhRRRRRRRro..", ".oRRhRRRRRRRrro.", ".oRRhRRRRRRRrro.", "oRRRhRRrRRRRrrro",
"oRRRhRRrRRRRrrro", "oyyyyyyyyyyyyyyo", ".oooooooooooooo.", "................") "orRhybk" @("#3A3428", "#7E7460", "#B4A88A", "#CABE9E", "#C8A048", "#3E2A1A", "#D8C080")
Sprite "item\padded_coif" @(
"................", "................", ".....oooooo.....", "....obcbcbbo....", "...obcsbsbsbo...", "...obsbcbsbbo...",
"..obcbsbsbsbbo..", "..obso....osbo..", "..obso....osbo..", "..obbo....obbo..", "..oabo....obao..", "..oabto..otbao..",
"...oato..otao...", "....ot....to....", "....o......o....", "................") "oabcst" @("#4A3E2C", "#A89C7C", "#D2C6A4", "#E6DCC0", "#9A8E6E", "#8A7A5A")
Sprite "item\wool_cotte" @(
"................", "....oooooooo....", "...oyyyyyyyyo...", "..obbbbbbbbbbo..", ".obbcbbbbbbbbbo.", "obbbcbbbbbbbbbbo",
"obbbcbbbbbbbbbbo", "obbocbbbbbbbobbo", "oyyocbbbbbbboyyo", ".ooossssssssooo.", "...obcbbbbbbo...", "...obcbbbbbbo...",
"...obcbbbbbbo...", "...oaaaaaaaao...", "...oooooooooo...", "................") "oabcsy" @("#3A3024", "#6E6250", "#A8987A", "#BEAE90", "#4E4434", "#C8A860")
Sprite "item\wool_hose" @(
"................", "..oooooooooooo..", "..oyyyyyyyyyyo..", "..obbbbbbbbbbo..", "..obcbbbbbbcbo..", "..obcbboobbcbo..",
"..obcbo..obcbo..", "..obcbo..obcbo..", "..obcbo..obcbo..", "..obabo..obabo..", "..obcbo..obcbo..", "..obcbo..obcbo..",
"..obcbo..obcbo..", "..oaaao..oaaao..", "..ooooo..ooooo..", "................") "oabcy" @("#262018", "#4E463A", "#7A6E5C", "#948872", "#C8B88A")
Sprite "item\aketon" @(
"................", "....oooooooo....", "...oaaaaaaaao...", "..obsbsbkbsbso..", ".obsbsbskbsbsbo.", "obsbsbsbkbsbsbso",
"obsbsbsbsbsbsbso", "obsosbsbkbsbobso", "oaaosbsbsbsboaao", ".ooosbsbkbsbooo.", "...osbsbsbsbo...", "...osbsbkbsbo...",
"...osbsbsbsbo...", "...oaaaaaaaao...", "...oooooooooo...", "................") "oabsk" @("#3E3626", "#9A8E6E", "#CFC3A0", "#AFA27E", "#7A6440")
Sprite "item\shoulder_mantle" @(
"................", "................", "......oooo......", ".....obkkbo.....", "....obbccbbo....", "...obbcbbcbbo...",
"..obbcbbbbcbbo..", ".obbcbbbbbbcbbo.", "obbcbbbbbbbbcbbo", "obbbbbbbbbbbbbbo", "oyyyyyyyyyyyyyyo", ".oooooooooooooo.",
"................", "................", "................", "................") "oabcyk" @("#22201C", "#4A443C", "#6E665A", "#867E70", "#B8A070", "#D8C890")
Sprite "item\tabard" @(
"................", "...oooo..oooo...", "..oyyyyooyyyyo..", ".oyccbbddbbccyo.", ".oyyybbddbbyyyo.", "...oybbddbbyo...",
"...oybcddbbyo...", "...oybcddbbyo...", "...oybcddbbyo...", "...oybbddbbyo...", "...oybbddbbyo...", "...oybbddbbyo...",
"...oybbddbbyo...", "...oyyyyyyyyo...", "...oooooooooo...", "................") "oabcdy" @("#3E3828", "#9A8E70", "#C2B696", "#D4CAAE", "#A89C7E", "#D8C890")

New-Item -ItemType Directory -Force "$out\gui\map\signs", "$out\gui\map\shapes" | Out-Null
function MapSign($name, $rows) { Sprite "gui\map\$name" $rows "#." @("#000000", "#FFFFFF") }
MapSign "signs\homestead" @("   #   ", "  ###  ", " ##### ", "#######", " #...# ", " #.#.# ", " #.#.# ", " ##### ")
MapSign "signs\hamlet" @(
"   #         ", "  ###        ", " #####    #  ", "#######  ### ", " #...#  #####", " #.#.#   #.# ", " #.#.#   #.# ", " #####   ### ")
MapSign "signs\village" @(
"       #       ", "      ###      ", "     #####     ", "    #######    ", "  #  #...#  #  ", " ### #.#.# ### ",
"######.#.######", " #.# ##### #.# ", " #.#       #.# ", " ###       ### ")
MapSign "signs\church_hamlet" @(
"    #         ", "   ###        ", "   #.#        ", "   ###        ", "  #####    #  ", " #######  ### ",
"  #...#  #####", "  #.#.#   #.# ", "  #.#.#   #.# ", "  #####   ### ")
MapSign "signs\abandoned_homestead" @("   #   ", "  #.#  ", " #.  # ", "#.    #", " #   # ", " ## #. ", " #.##  ", " ##### ")
MapSign "signs\abandoned_hamlet" @(
"   #         ", "  #.#        ", " #.  #    #  ", "#.    #  # # ", " #   #  #   #", " ## #    #   ", " #.##    ### ", " #####   ### ")
MapSign "signs\abandoned_village" @(
"       #       ", "      #.#      ", "     #.  #     ", "    #.    #    ", "  #  #   #  #  ", " # # ## #. # # ",
"#  # #.## #   #", " ##  ##### #.# ", " #.#       ##  ", " ###       ### ")
MapSign "signs\charcoal_burners" @(
"     #     ", "    #      ", "     #     ", "           ", "    ###    ", "   #...#   ", "  #..#..#  ", " #...#...# ", "#....#....#", "###########")
MapSign "signs\roadside_camp" @("    #    ", "   ##    ", "   #.#   ", "  #..#   ", "  #.#.#  ", "  #...#  ", "   ###   ", " ##   ## ", "   ###   ", " ##   ## ")
MapSign "signs\monastery" @(
"       #       ", "      ###      ", "       #       ", "      ###      ", "     #...#     ", "  #  #.#.#  #  ", " ### #...# ### ", "######.#.######", "#.#.#.....#.#.#", "#.....###.....#", "#.#.#.###.#.#.#", "###############")
MapSign "signs\camp" @(
"      #      ", "      ###    ", "      #      ", "     ###     ", "    #...#    ", "   #.....#   ", "  #...#...#  ", " #...###...# ", "#############")
MapSign "signs\fortress" @(
"     #####     ", "    #######    ", "     #...#     ", "# # ##...## # #", "###############", "#.#.#.....#.#.#", "#.#.#.###.#.#.#", "#.#.#.###.#.#.#", "###############")
MapSign "signs\watchtower" @(
"    #    ", "   ###   ", "  #####  ", " ####### ", "  #...#  ", " ####### ", "  #...#  ", "  #.#.#  ", "  #...#  ", "  #.#.#  ", " ####### ")
MapSign "shapes\circle" @("  ###  ", " #...# ", "#.....#", "#.....#", "#.....#", " #...# ", "  ###  ")
MapSign "shapes\square" @("#######", "#.....#", "#.....#", "#.....#", "#.....#", "#.....#", "#######")
MapSign "shapes\triangle" @("    #    ", "   #.#   ", "   #.#   ", "  #...#  ", "  #...#  ", " #.....# ", " #.....# ", "#########")
