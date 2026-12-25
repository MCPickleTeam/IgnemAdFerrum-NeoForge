$root = Resolve-Path "$PSScriptRoot\..\.."
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System; using System.Drawing;
public class Plant {
  public Bitmap B = new Bitmap(16, 16), G = new Bitmap(16, 16); Random r; public bool Wrap;
  public Plant(int seed) { r = new Random(seed); }
  public static Color[] Ramp(params string[] hex) { var c = new Color[hex.Length]; for (int i = 0; i < hex.Length; i++) c[i] = ColorTranslator.FromHtml(hex[i]); return c; }
  public static readonly Color[] Leaf = Ramp("#16240F", "#223616", "#30491D", "#426126", "#587C32", "#769A42", "#9BB85C");
  public static readonly Color[] Grey = Ramp("#4A4A4A", "#5C5C5C", "#707070", "#868686", "#9E9E9E", "#B6B6B6", "#CECECE");
  public static readonly Color[] Cool = Ramp("#10241C", "#183426", "#234A32", "#31623E", "#477D4A", "#699A5A", "#93B874");
  public static readonly Color[] Dry = Ramp("#2A2612", "#40391A", "#5A5226", "#786E34", "#988C48", "#B8AB66", "#D6CB8C");
  public static readonly Color[] Wood = Ramp("#1E1510", "#30221A", "#463226", "#5E4634", "#7A5E46", "#967858");
  public void Dot(double x, double y, Color[] ramp, double tone) {
    int px = (int)Math.Round(x), py = (int)Math.Round(y); if (Wrap) { px = (px + 32) % 16; py = (py + 32) % 16; }
    if (px < 0 || py < 0 || px > 15 || py > 15) return; Color c = ramp[Math.Max(0, Math.Min(ramp.Length - 1, (int)Math.Round(tone)))]; bool grass = ramp == Leaf || ramp == Cool;
    B.SetPixel(px, py, c); G.SetPixel(px, py, grass ? Grey[Math.Max(0, Math.Min(6, (int)Math.Round(tone)))] : Color.Transparent);
  }
  public bool Split() { bool any = false; for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { if (G.GetPixel(x, y).A > 0) B.SetPixel(x, y, Color.Transparent); else if (B.GetPixel(x, y).A > 0) any = true; } return any; }
  public double N(double a) { return (r.NextDouble() * 2 - 1) * a; }
  public double U(double a, double b) { return a + (b - a) * r.NextDouble(); }
  public int I(int n) { return r.Next(n); }
  public double[] Blade(double x, double h, double lean, Color[] ramp, double tone) {
    double px = x; for (int i = 0; i < h; i++) { double t = i / h; px = x + lean * t * t; Dot(px, 15 - i, ramp, tone - 1.8 + t * 3.0 + N(0.9)); if (t < 0.35 && r.NextDouble() < 0.6) Dot(px + (lean > 0 ? -1 : 1), 15 - i, ramp, tone - 2.2 + N(0.6)); }
    return new double[] { px, 16 - h };
  }
  public void Tuft(int n, double centre, double width, double low, double high, double lean, Color[] ramp) {
    for (int i = 0; i < n; i++) { double back = 1 - i / (double)n, off = N(1); Blade(centre + off * width, U(low, high) * (1 - Math.Abs(off) * 0.35), off * lean + N(1.5), ramp, 3.6 - back * 1.8 + N(0.5)); }
  }
  public void Leaflet(double x, double y, int dir, Color[] ramp, double tone) {
    Dot(x, y, ramp, tone); Dot(x + dir, y, ramp, tone + 1); Dot(x + dir, y - 1, ramp, tone + 2); Dot(x, y + 1, ramp, tone - 1.4); if (r.NextDouble() < 0.5) Dot(x + 2 * dir, y, ramp, tone + 0.4);
  }
  public void Bush(double cx, double cy, double rx, double ry, int n, Color[] ramp) {
    for (int i = 0; i < n; i++) { double t = i / (double)n, a = r.NextDouble() * Math.PI * 2, d = Math.Sqrt(r.NextDouble()) * (1.05 - t * 0.2), x = Math.Cos(a) * d, y = Math.Sin(a) * d;
      Leaflet(cx + x * rx, cy + y * ry, x + N(0.5) > 0 ? 1 : -1, ramp, 0.7 + t * 2.4 - y * 1.0 - x * 0.4 + N(0.6)); }
  }
  public void Berry(double x, double y, Color[] ramp) { Dot(x, y, ramp, 3); Dot(x + 1, y, ramp, 2); Dot(x, y + 1, ramp, 1); Dot(x + 1, y + 1, ramp, 0); }
  public void Strand(double x, double tone, Color[] ramp, Plant tip, int end) {
    double phase = U(0, 6.28), amp = U(0.5, 1.0); int side = r.Next(2) * 2 - 1;
    for (int y = 0; y < 16; y++) { double px = x + Math.Sin(phase + y * Math.PI / 8) * amp, t = tone - 1.0 + N(0.6); bool hangs = y < end; Dot(px, y, ramp, t); if (hangs) tip.Dot(px, y, ramp, t + 0.8 * y / end);
      if (y % 2 == 0 || r.NextDouble() < 0.2) { side = -side; double leaf = tone + 1.0 + N(0.8); hangs = y < end - 2; Dot(px + side, y, ramp, leaf); Dot(px + side, y + 1, ramp, leaf - 1); if (hangs) { tip.Dot(px + side, y, ramp, leaf); if (y < end - 4) tip.Dot(px + side, y + 1, ramp, leaf - 1); } } }
  }
  public void Foliage(int n, Color[] ramp) {
    for (int i = 0; i < n; i++) { double t = i / (double)n, x = U(0, 16), y = U(0, 16), lean = N(0.35), tone = 0.4 + t * 3.6 + N(0.9); int length = 3 + r.Next(3);
      for (int k = 0; k < length; k++) { Dot(x + lean * k, y + k, ramp, tone + (k == 0 ? -0.8 : k == length - 1 ? -0.6 : 0.5) + N(0.4)); if (k > 0 && k < length - 1 && r.NextDouble() < 0.35) Dot(x + lean * k + 1, y + k, ramp, tone - 1.5); } }
  }
  public void Patch(double cx, double cy, double rx, double ry, Color[] ramp, double fill, double tone) {
    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { double dx = (x - cx) / rx, dy = (y - cy) / ry, d = Math.Sqrt(dx * dx + dy * dy) + N(0.28); if (d < 1 && r.NextDouble() < fill) Dot(x, y, ramp, tone - (dx + dy) * 1.3 - d * 0.6 + N(1.0)); }
  }
  public void Vine(double x, double y, double heading, int length, int leaves, Color[] ramp) {
    for (int i = 0; i < length; i++) { heading += N(0.55); x += Math.Cos(heading); y += Math.Sin(heading); Dot(x, y, Wood, 2 + N(1)); if (i % leaves == 0) { double t = U(2.0, 4.4); int s = r.Next(2) * 2 - 1; Dot(x + s, y, ramp, t); Dot(x + s, y - 1, ramp, t + 1.4); Dot(x + 2 * s, y, ramp, t + 0.6); Dot(x + s, y + 1, ramp, t - 1.6); if (r.NextDouble() < 0.5) Dot(x + 2 * s, y + 1, ramp, t - 1); } }
  }
  public static Bitmap Cobble(Bitmap from, bool mossy) {
    int[,] s = { {2,2},{7,1},{12,3},{4,6},{9,7},{14,8},{0,11},{5,11},{11,12},{2,15},{8,15},{14,14} }; double[] bump = { .06,-.08,.1,-.04,.07,-.1,.02,.1,-.05,-.09,.04,.09 };
    var rnd = new Random(11); double R = 0, G = 0, Bl = 0; for (int i = 0; i < 256; i++) { var c = from.GetPixel(i % 16, i / 16); R += c.R / 256.0; G += c.G / 256.0; Bl += c.B / 256.0; }
    var o = new Bitmap(16, 16); var moss = Ramp("#2C3E1A", "#3C5422", "#52702C", "#6A8A38", "#88A44C");
    for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
      double b1 = 99, b2 = 99, ox = 0, oy = 0; int at = 0;
      for (int i = 0; i < 12; i++) { double dx = (x - s[i, 0] + 24) % 16 - 8, dy = (y - s[i, 1] + 24) % 16 - 8, d = Math.Sqrt(dx * dx + dy * dy * 1.3); if (d < b1) { b2 = b1; b1 = d; at = i; ox = dx; oy = dy; } else if (d < b2) b2 = d; }
      double gap = b2 - b1, n = rnd.NextDouble() * 2 - 1, k = gap < 0.6 ? 0.52 + n * 0.07 : gap < 1.3 && ox + oy > 0 ? 0.7 + n * 0.06 : 0.95 + bump[at] - (ox + oy) * 0.07 + n * 0.07; k = Math.Round(k * 11) / 11;
      double warm = (k - 0.85) * 14;
      double grow = Math.Sin(x * 0.9 + y * 0.35) + Math.Cos(y * 0.8 - x * 0.3) + n * 0.7 + (gap < 1.0 ? 0.7 : 0);
      if (mossy && grow > 0.55) o.SetPixel(x, y, moss[Math.Max(0, Math.Min(4, (int)Math.Round(k * 4.4 - 1.9 + n)))]);
      else o.SetPixel(x, y, Color.FromArgb(Cl(R * k + warm), Cl(G * k + warm * 0.4), Cl(Bl * k - warm * 0.6)));
    } return o;
  }
  static int Cl(double v) { return (int)Math.Max(0, Math.Min(255, v)); }
}
'@
$block = "$root\src\main\resources\assets\iaf\textures\block"; $item = "$root\src\main\resources\assets\iaf\textures\item"
$leaf = [Plant]::Leaf; $cool = [Plant]::Cool; $dry = [Plant]::Dry; $wood = [Plant]::Wood
$pink = [Plant]::Ramp("#5A2450", "#83397A", "#A9569C", "#CC7FBC", "#E8B0DA"); $red = [Plant]::Ramp("#5C0A18", "#96182A", "#C92C3C", "#F06A6E")
$rasp = [Plant]::Ramp("#5E0F2C", "#982044", "#CC3C62", "#F2829A"); $black = [Plant]::Ramp("#0C0A18", "#1C1830", "#332E52", "#7C78A8")
$sloe = [Plant]::Ramp("#141A34", "#25305C", "#3E4E86", "#8494C4"); $green = [Plant]::Ramp("#4E5C22", "#73823A", "#9CA854", "#CCD48A")
$gold = [Plant]::Ramp("#8A5210", "#C08418", "#E8B428", "#F8DC58", "#FFF2A0"); $white = [Plant]::Ramp("#A8A894", "#D4D4C4", "#F0F0E6", "#FFFFFF")
$pale = [Plant]::Ramp("#5E6A58", "#7C8A72", "#9AA88C", "#B8C4A4", "#D6DEC0"); $mossy = [Plant]::Ramp("#1E2C12", "#2E431A", "#425C22", "#5A782C", "#76943A", "#98B252")
function Save($p, $name, $dir = $block) { $p.B.Save("$dir\$name.png", [System.Drawing.Imaging.ImageFormat]::Png); $p.B.Dispose() }
function SaveGrassy($p, $name) { $detail = $p.Split(); $p.G.Save("$block\$name.png", [System.Drawing.Imaging.ImageFormat]::Png); if ($detail) { $p.B.Save("$block\$($name)_detail.png", [System.Drawing.Imaging.ImageFormat]::Png) }; $p.B.Dispose(); $p.G.Dispose() }

$p = New-Object Plant 3; $p.Tuft(15, 7.5, 3.4, 8, 14, 5, $leaf)
foreach ($q in @(3, 3), @(12, 2), @(8, 1)) { $p.Dot($q[0], $q[1], $wood, 4); $p.Dot($q[0], $q[1] + 1, $wood, 2); $p.Dot($q[0] + 1, $q[1] + 1, $wood, 3) }
SaveGrassy $p "sedge"
$p = New-Object Plant 8; $p.Tuft(11, 7.5, 3, 7, 11, 5, $leaf); foreach ($q in @(5, 13, -2), @(8, 14, 1), @(10, 12, 3)) { $e = $p.Blade($q[0], $q[1], $q[2], $dry, 3.5)
  for ($i = 0; $i -lt 5; $i++) { $p.Dot($e[0] + $p.N(0.9), $e[1] + $i, $dry, 5.6 - $i * 0.6 + $p.N(0.8)); $p.Dot($e[0] + 1, $e[1] + $i, $dry, 4 - $i * 0.4 + $p.N(0.9)) } }
SaveGrassy $p "reedgrass"
$p = New-Object Plant 5; foreach ($q in @(12, 9, 2, 1.4), @(4, 11, -2, 2.0), @(8, 14, 0, 2.8)) {
  for ($i = 0; $i -lt $q[1]; $i++) { $t = $i / $q[1]; $x = $q[0] + $q[2] * $t * $t; $y = 15 - $i; $p.Dot($x, $y, $leaf, $q[3] - 1 + $t * 1.6)
    if ($i -ge 2 -and $i % 3 -eq 2) { $w = [Math]::Max(1, [Math]::Round(3.6 * (1 - $t * 0.8))); foreach ($s in -1, 1) { for ($k = 1; $k -le $w; $k++) { $d = [Math]::Floor($k * 0.5); $p.Dot($x + $s * $k, $y + $d - 1, $leaf, $q[3] + 1.8 - $k * 0.25 + $p.N(0.5)); if ($k -lt $w) { $p.Dot($x + $s * $k, $y + $d, $leaf, $q[3] - 0.2 + $p.N(0.5)) } } } } }
  $p.Dot($q[0] + $q[2], 15 - $q[1], $leaf, $q[3] + 2.4) }
SaveGrassy $p "nettle"
$p = New-Object Plant 4; foreach ($f in @(8, 15, 0.4, 0.6), @(5, 11, -4, 1.8), @(11, 12, 4, 2.6)) { for ($i = 0; $i -lt $f[1]; $i++) { $t = $i / $f[1]; $x = $f[0] + $f[2] * $t * $t; $y = 15 - $i; $p.Dot($x, $y, $leaf, $f[3] + 2.4)
  if ($i -ge 3) { $w = [Math]::Max(0, 4.6 * (1 - $t)); if ($i % 2 -eq 1) { foreach ($s in -1, 1) { for ($k = 1; $k -le $w; $k++) { $p.Dot($x + $s * $k, $y + $k * 0.35, $leaf, $f[3] + 2.2 - $k * 0.35 + $p.N(0.7)) } } } else { foreach ($s in -1, 1) { $p.Dot($x + $s, $y, $leaf, $f[3] + $p.N(0.5)) } } } } }
SaveGrassy $p "bracken"
$p = New-Object Plant 9; for ($j = 0; $j -lt 11; $j++) { $x = 1.5 + $j * 1.3; $h = 6 + $p.I(6); $e = $p.Blade($x, $h, $p.N(1.6), $leaf, 2.0); for ($i = 0; $i -lt 5; $i++) { $p.Dot($e[0] + $p.N(0.8), $e[1] + $i, $pink, 3.8 - $i * 0.7 + $p.N(0.9)) } }
SaveGrassy $p "heather"
function Shrub($seed, $cy, $rx, $ry, $n, $ramp) { $q = New-Object Plant $seed; foreach ($s in @(7, -3), @(8, 1), @(9, 4)) { [void]$q.Blade($s[0], 15 - $cy + 2, $s[1], $wood, 3) }; $q.Bush(7.5, $cy, $rx, $ry, $n, $ramp); return $q }
$p = Shrub 12 7 5.6 5 62 $leaf; foreach ($q in @(4, 5), @(10, 3), @(7, 8), @(12, 8), @(3, 9)) { $p.Berry($q[0], $q[1], $sloe) }; SaveGrassy $p "blackthorn"
$p = New-Object Plant 6; foreach ($q in @(5, 12, -4), @(10, 13, 4), @(7, 14, -1), @(9, 9, 5), @(6, 8, -4)) { [void]$p.Blade($q[0], $q[1], $q[2], $cool, 3.6); [void]$p.Blade($q[0] + 1, $q[1] - 2, $q[2], $cool, 2.2) }
foreach ($f in @(7, 2), @(12, 4)) { for ($y = $f[1] + 2; $y -lt 13; $y++) { $p.Dot($f[0], $y, $cool, 4) }; foreach ($d in @(0, -1, 4), @(-1, 0, 3), @(1, 0, 2), @(0, 0, 0), @(-2, 1, 3), @(2, 1, 2), @(-1, 1, 2), @(1, 1, 1), @(-2, 2, 1), @(0, -2, 3)) { $p.Dot($f[0] + $d[0], $f[1] + $d[1], $gold, $d[2]) } }
SaveGrassy $p "yellow_iris"

for ($age = 0; $age -lt 4; $age++) {
  $size = @(0.45, 0.82, 1, 1)[$age]
  $p = New-Object Plant 21; foreach ($c in @(6, 12, -4), @(8, 14, 0), @(10, 12, 4)) { $e = $p.Blade($c[0], $c[1] * $size, $c[2] * $size, $wood, 3.4) }; $p.Bush(7.5, 15 - 7.4 * $size, 5.8 * $size, 5.6 * $size, [int](46 * $size * $size), $cool)
  if ($age -ge 2) { foreach ($q in @(3, 6), @(6, 3), @(11, 4), @(13, 8), @(8, 7), @(4, 10), @(10, 10)) { $p.Berry($q[0], $q[1], $(if ($age -eq 3) { $rasp } else { $green })) } }; SaveGrassy $p "raspberry_bush_$age"
  $p = Shrub 31 (15 - 6.6 * $size) (5.4 * $size) (4.6 * $size) ([int](60 * $size * $size)) $leaf
  if ($age -ge 2) { foreach ($q in @(4, 6), @(8, 4), @(11, 7), @(6, 10)) { $c = $(if ($age -eq 3) { $black } else { $green }); $p.Berry($q[0], $q[1], $c); $p.Berry($q[0] + 1, $q[1] + 2, $c) } }; SaveGrassy $p "currant_bush_$age"
  $p = New-Object Plant 41; $p.Bush(7.5, 13.4, 6.4 * [Math]::Max(0.5, $size), 1.7, [int](24 * $size), $cool)
  if ($age -eq 1) { foreach ($q in @(4, 10), @(9, 9), @(13, 11)) { foreach ($d in @(0, -1, 3), @(-1, 0, 2), @(1, 0, 2), @(0, 1, 1)) { $p.Dot($q[0] + $d[0], $q[1] + $d[1], $white, $d[2]) }; $p.Dot($q[0], $q[1], $gold, 2) } }
  if ($age -ge 2) { foreach ($q in @(2, 11), @(6, 10), @(9, 12), @(12, 10)) { $p.Dot($q[0], $q[1] - 1, $leaf, 5); $p.Berry($q[0], $q[1], $(if ($age -eq 3) { $red } else { $green })) } }; SaveGrassy $p "wild_strawberry_$age"
}

$willow = [Plant]::Ramp("#26341D", "#364928", "#485F35", "#5B7642", "#708D50", "#88A562", "#A3BC7A")
$p = New-Object Plant 57; $p.Wrap = $true; $p.Foliage(78, $willow); Save $p "willow_leaves"
$p = New-Object Plant 52; $p.Wrap = $true; $tip = New-Object Plant 52; foreach ($q in @(1, 11), @(4, 16), @(7.3, 8), @(10.5, 14), @(13.6, 6)) { $p.Strand($q[0], 2.2 + $p.N(1), $willow, $tip, $q[1]) }; Save $p "willow_strands"; Save $tip "willow_strands_tip"
$p = New-Object Plant 63; $p.Wrap = $true; foreach ($v in @(1, 1, 0.9, 14), @(13, 2, 2.0, 14), @(4, 12, -0.4, 13), @(9, 9, 0.9, 12)) { $p.Vine($v[0], $v[1], $v[2], $v[3], 2, $cool) }; SaveGrassy $p "ivy"
$p = New-Object Plant 71; $p.Patch(4, 12, 5, 5.5, $mossy, 0.92, 2.6); $p.Patch(12, 13, 5, 4, $mossy, 0.9, 2.2); $p.Patch(9, 6, 3.4, 3.6, $mossy, 0.85, 3); $p.Patch(2, 4, 1.8, 2, $mossy, 0.8, 2.4); Save $p "tree_moss"
$p = New-Object Plant 82; foreach ($q in @(4, 4, 3, 2.6), @(11, 8, 3.4, 3), @(4, 12, 2.4, 2.4), @(13, 14, 1.8, 1.6), @(10, 1, 2, 1.6)) { $p.Patch($q[0], $q[1], $q[2], $q[3], $pale, 0.72, 2.4) }; Save $p "tree_lichen"

foreach ($k in @("raspberries", $rasp, 1), @("currants", $black, 0), @("wild_strawberries", $red, 2)) {
  $p = New-Object Plant 91; $c = $k[1]
  foreach ($q in @(5, 10), @(10, 11), @(8, 5)) {
    for ($y = -2; $y -le 3; $y++) { for ($x = -2; $x -le 2; $x++) { $w = $(if ($k[2] -eq 0) { 2.3 - [Math]::Abs($y - 0.3) * 0.55 } else { 2.5 - [Math]::Max(0, $y) * 0.65 - $(if ($y -eq -2) { 1 } else { 0 }) }); if ([Math]::Abs($x) -le $w) {
      $t = 1.7 - ($x + $y) * 0.55; if ($k[2] -eq 1) { $t += $(if (($x + $y * 2 + 8) % 2 -eq 0) { 0.7 } else { -0.7 }) } elseif ($k[2] -eq 2 -and ($x * 2 + $y * 3 + 12) % 5 -eq 0) { $t = 3 } elseif ($k[2] -eq 0 -and $x -eq -1 -and $y -eq -1) { $t = 3 } else { $t = [Math]::Min($t, 2.4) }; $p.Dot($q[0] + $x, $q[1] + $y, $c, $t) } } }
    foreach ($d in @(-1, -3, 3), @(0, -3, 5), @(1, -3, 4), @(0, -4, 2)) { $p.Dot($q[0] + $d[0], $q[1] + $d[1], $leaf, $d[2]) } }
  Save $p $k[0] $item
}
$pairs = @{ limestone = "limestone"; red_slate = "red_slate"; alabaster = "alabaster_block"; grey_granite = "grey_granite"; autumn_slate = "autumn_slate" }
foreach ($id in $pairs.Keys) { $from = New-Object System.Drawing.Bitmap "$block\$($pairs[$id]).png"; foreach ($m in $false, $true) { $o = [Plant]::Cobble($from, $m); $o.Save("$block\$($id)_cobbled$(if ($m) { '_mossy' }).png", [System.Drawing.Imaging.ImageFormat]::Png); $o.Dispose() }; $from.Dispose() }

if ($args.Count -gt 0) {
  $all = "sedge reedgrass nettle bracken heather blackthorn yellow_iris ivy tree_moss tree_lichen willow_leaves willow_strands willow_strands_tip raspberry_bush_1 raspberry_bush_3 currant_bush_3 wild_strawberry_1 wild_strawberry_3 limestone_cobbled limestone_cobbled_mossy grey_granite_cobbled red_slate_cobbled autumn_slate_cobbled_mossy ..\item\raspberries ..\item\currants ..\item\wild_strawberries".Split(' ')
  $sheet = New-Object System.Drawing.Bitmap 1170, 390; $pen = [System.Drawing.Graphics]::FromImage($sheet); $pen.Clear([System.Drawing.ColorTranslator]::FromHtml("#A9C08A")); $pen.InterpolationMode = "NearestNeighbor"; $pen.PixelOffsetMode = "Half"; $i = 0
  foreach ($n in $all) { $im = [System.Drawing.Image]::FromFile("$block\$n.png"); $pen.DrawImage($im, ($i % 9) * 130, [Math]::Floor($i / 9) * 130, 128, 128); if (Test-Path "$block\$($n)_detail.png") { $im2 = [System.Drawing.Image]::FromFile("$block\$($n)_detail.png"); $pen.DrawImage($im2, ($i % 9) * 130, [Math]::Floor($i / 9) * 130, 128, 128); $im2.Dispose() }; $im.Dispose(); $i++ }
  $sheet.Save($args[0]); $pen.Dispose(); $sheet.Dispose()
}
