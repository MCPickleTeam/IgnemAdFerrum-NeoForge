import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

public class Limbs extends Breastplates {
 static final String[] KIND = {"vambraces", "splinted_vambraces", "bazubands", "greaves", "closed_greaves", "splinted_greaves", "sabatons", "plate_sabatons", "mail_sabatons", "plated_shoes"};
 static final Set<String> DYES = Set.of("vambraces", "splinted_vambraces", "bazubands", "greaves", "splinted_greaves", "plated_shoes");
 static final String[] SHOULDERS = {"shoulder_lames", "shoulder_plate", "shoulder_scales", "shoulder_simple"};
 static boolean arms(int k) { return k < 3; }
 static boolean legs(int k) { return k > 2 && k < 6; }

 static void two(double[] a, double[] b, double[] c, double[] d, int w, int h, P p) { if (p != null) q(a, b, c, d, w, h, p); }
 static void pr(double y0, double a0, double b0, double k0, double f0, double y1, double a1, double b1, double k1, double f1, int w, int h, int d, P fr, P out, P bk, P in, P top, P bot) {
  two(v(a0, y0, f0), v(b0, y0, f0), v(b1, y1, f1), v(a1, y1, f1), w, h, fr);
  two(v(b0, y0, f0), v(b0, y0, k0), v(b1, y1, k1), v(b1, y1, f1), d, h, out);
  two(v(b0, y0, k0), v(a0, y0, k0), v(a1, y1, k1), v(b1, y1, k1), w, h, bk);
  two(v(a0, y0, k0), v(a0, y0, f0), v(a1, y1, f1), v(a1, y1, k1), d, h, in);
  two(v(a1, y1, f1), v(b1, y1, f1), v(b1, y1, k1), v(a1, y1, k1), w, d, top);
  two(v(a0, y0, k0), v(b0, y0, k0), v(b0, y0, f0), v(a0, y0, f0), w, d, bot);
 }
 static P plate(int sd, double base) { P s = steel(MT, base, sd, .6, 0, -.6, 0); return (i, j, w, h) -> j == 0 ? MT[6] : j == h - 1 ? MT[5] : j == h - 2 ? shade(s.at(i, j, w, h), .82) : s.at(i, j, w, h); }
 static P belt() { return (i, j, w, h) -> tone(LT, 3.6 + (hash(i, j, 77) % 3 - 1) * .4); }
 static P buckled() { return (i, j, w, h) -> i == w / 2 ? BRS[6] : tone(LT, 3.4); }
 static P splints(int sd) { return (i, j, w, h) -> j == 0 || j == h - 1 ? tone(LT, 3.2 + (hash(i, j, 5) % 3 - 1) * .3) : i % 2 == 0 ? (j == 1 || j == h - 2 ? MT[6] : tone(MT, 4.4 + (hash(i, j, sd) % 3 - 1) * .35)) : tone(LT, 2); }
 static P links() { return (i, j, w, h) -> ML[(i + j) % 2 == 0 ? 2 + (hash(i, j, 3) % 3 == 0 ? 1 : 0) : 0]; }
 static P scaled() { return (i, j, w, h) -> j == 0 ? tone(LT, 4) : (i + j) % 2 == 0 ? (j % 2 == 0 ? tone(MT, 5) : tone(MT, 4.2)) : j % 2 == 0 ? tone(MT, 2.6) : tone(LT, 2); }
 static P wooly() { return (i, j, w, h) -> WOOL[hash(i, j, 31) % 3 == 0 ? 1 : 2]; }
 static void strapArm(double y, double x0, double x1, double z) { P b = belt(); pr(y, x0, x1, -z, z, y + .9, x0, x1, -z, z, 5, 1, 5, b, null, buckled(), b, null, null); }
 static void strapLeg(double y) { P b = belt(); pr(y, .02, 4.3, -2.3, 2.3, y + .9, .02, 4.3, -2.3, 2.3, 4, 1, 4, null, b, buckled(), b, null, null); }

 static void vambrace(int k) {
  switch (k) {
   case 0 -> pr(-10.2, 3.6, 8.35, -2.35, 2.35, -5, 3.5, 8.5, -2.5, 2.5, 5, 5, 5, plate(11, 4.3), (i, j, w, h) -> i == 2 ? (j % 2 == 0 ? BRS[6] : BRS[3]) : plate(12, 4).at(i, j, w, h), plate(13, 3.6), plate(14, 3), all(MT[5]), all(MT[0]));
   case 1 -> pr(-10.2, 3.7, 8.3, -2.3, 2.3, -4.9, 3.6, 8.4, -2.4, 2.4, 5, 6, 5, splints(21), splints(22), splints(23), splints(24), all(LT[4]), all(LT[1]));
   default -> {
    P o = (i, j, w, h) -> (j == 0 || j == 1) && (i == 0 || i == w - 1) || j == 0 && (i == 1 || i == w - 2) ? 0 : i == 0 || i == w - 1 || j == 0 || j == h - 1 || j == 1 && (i == 1 || i == w - 2) ? MT[6] : i == 2 && j > 1 && j < h - 1 ? tone(MT, 5.1) : tone(MT, 3.8 + (hash(i, j, 41) % 3 - 1) * .3);
    P e = (i, j, w, h) -> j == 0 ? MT[5] : tone(MT, 3.5);
    pr(-10.3, 8.1, 8.62, -2.45, 2.45, -2.9, 8.1, 8.62, -2.45, 2.45, 1, 7, 5, null, o, null, null, null, all(MT[1]));
    two(v(6.4, -10.3, 2.45), v(8.62, -10.3, 2.45), v(8.62, -4.6, 2.45), v(6.4, -4.6, 2.45), 2, 5, e);
    two(v(8.62, -10.3, -2.45), v(6.4, -10.3, -2.45), v(6.4, -4.6, -2.45), v(8.62, -4.6, -2.45), 2, 5, e);
    strapArm(-9.6, 3.7, 8.4, 2.3);
    strapArm(-6.4, 3.7, 8.4, 2.3);
   }
  }
 }
 static void elbow() {
  P c = plate(34, 4.6);
  pr(-5.4, 3.5, 8.75, -2.75, 2.75, -3.1, 3.5, 8.75, -2.75, 2.75, 5, 2, 6, c, c, c, c, all(MT[5]), all(MT[1]));
  pr(-5.9, 8.75, 9.25, -2, 2, -2.6, 8.75, 9.25, -2, 2, 1, 3, 4, all(MT[3]), (i, j, w, h) -> (i == 0 || i == w - 1) && j != 1 ? 0 : j == 1 && (i == 1 || i == 2) ? MT[6] : tone(MT, j == 0 ? 5.4 : 4), all(MT[3]), null, all(MT[6]), all(MT[1]));
 }
 static void pauldron(int k) {
  switch (k) {
   case 0 -> {
    double[][] s = {{-4.9, -3.3, 8.45, 2.45}, {-3.4, -1.7, 8.7, 2.7}, {-1.8, .75, 8.95, 2.95}};
    for (double[] l : s) {
     boolean t = l[3] > 2.9;
     P c = plate((int) (l[0] * -10) + 50, t ? 4.8 : 4.2);
     double x = t ? 3.2 : 4.1;
     pr(l[0], x, l[2], -l[3], l[3], l[1], x, l[2], -l[3], l[3], t ? 6 : 5, t ? 3 : 2, 6, c, c, c, null, t ? plate(57, 5) : all(MT[5]), all(MT[1]));
    }
   }
   case 1 -> {
    P c = plate(61, 4.5), o = steel(MT, 4.3, 62, .9, 0, -.5, 0);
    pr(-4.1, 2.9, 9.2, -3.1, 3.1, .9, 2.7, 8.7, -2.8, 2.9, 6, 5, 6, c, (i, j, w, h) -> j == h - 1 ? MT[6] : j == h - 2 ? BRS[2] : o.at(i, j, w, h), c, null, plate(63, 5), all(MT[1]));
    pr(.9, 2.7, 3.2, -2.6, 2.3, 2.6, 2.5, 3, -2.6, 2, 1, 2, 5, all(MT[5]), all(MT[3]), all(MT[3]), (i, j, w, h) -> j == 0 ? MT[6] : MT[4], all(MT[6]), null);
   }
   case 2 -> {
    P c = scaled(), t = (i, j, w, h) -> i % 2 == 0 ? tone(MT, 4.6) : tone(LT, 3);
    pr(-5.2, 4.05, 8.7, -2.6, 2.6, .5, 4.05, 8.6, -2.5, 2.5, 5, 6, 5, c, c, c, null, t, all(LT[1]));
    pr(.3, 2.4, 4.1, -.9, .9, .62, 2.4, 4.1, -.9, .9, 2, 1, 2, belt(), null, belt(), null, belt(), null);
   }
   default -> {
    P o = (i, j, w, h) -> i == 0 || j == 0 || i == w - 1 || j == h - 1 ? ((i == 0 || i == w - 1) && (j == 0 || j == h - 1) ? MT[6] : BRS[5]) : tone(MT, 4.6 - (j > 2 ? .7 : 0) + (hash(i, j, 71) % 3 - 1) * .3);
    pr(-4.6, 8.15, 8.8, -2.2, 2.2, .4, 8.15, 8.8, -2.2, 2.2, 1, 5, 5, all(MT[4]), o, all(MT[4]), null, all(MT[6]), all(MT[1]));
    pr(.15, 4.6, 8.8, -2.2, 2.2, .6, 4.6, 8.8, -2.2, 2.2, 4, 1, 5, all(MT[5]), null, all(MT[4]), all(MT[3]), plate(72, 4.8), null);
    strapArm(-3.9, 3.8, 8.3, 2.3);
    P b = belt();
    pr(.3, 2.4, 4.7, -.6, .6, .62, 2.4, 4.7, -.6, .6, 2, 1, 1, b, null, b, null, b, null);
   }
  }
 }

 static void greave(int k) {
  switch (k) {
   case 0 -> {
    P f = plate(81, 4.4), s = plate(82, 3.8);
    pr(-22.2, -.06, 4.42, -.2, 2.46, -17.3, -.1, 4.5, -.2, 2.65, 5, 5, 3, (i, j, w, h) -> i == 2 && j > 0 && j < h - 1 ? tone(MT, 5.5) : f.at(i, j, w, h), s, null, s, all(MT[6]), all(MT[0]));
    strapLeg(-21.4);
    strapLeg(-19.2);
   }
   case 1 -> {
    P f = plate(84, 4.4), s = plate(85, 3.9), b = plate(86, 3.6);
    pr(-22.3, -.06, 4.44, -2.44, 2.46, -19.4, -.1, 4.55, -2.75, 2.6, 5, 3, 5, f, (i, j, w, h) -> i == 2 ? BRS[j % 2 == 0 ? 6 : 3] : s.at(i, j, w, h), b, s, null, all(MT[0]));
    P g = (i, j, w, h) -> j == 0 ? MT[6] : tone(MT, 4.1 + (hash(i, j, 87) % 3 - 1) * .35);
    pr(-19.4, -.1, 4.55, -2.75, 2.6, -17.2, -.05, 4.45, -2.45, 2.6, 5, 2, 5, g, (i, j, w, h) -> i == 2 ? BRS[j % 2 == 0 ? 3 : 6] : g.at(i, j, w, h), g, g, all(MT[5]), null);
   }
   default -> pr(-22.2, -.06, 4.42, -2.42, 2.42, -17.1, -.06, 4.45, -2.45, 2.45, 5, 6, 5, splints(25), splints(26), splints(27), splints(28), all(LT[4]), all(LT[1]));
  }
 }
 static void knee() {
  P c = plate(91, 4.8), t = plate(93, 4.1);
  pr(-18.3, -.14, 4.62, -1, 3.15, -15.9, -.14, 4.62, -1, 3.15, 5, 2, 4, c, c, null, c, plate(92, 5), all(MT[1]));
  pr(-18.7, 4.5, 5.05, -1.7, 1.7, -15.5, 4.5, 5.05, -1.7, 1.7, 1, 3, 3, all(MT[3]), (i, j, w, h) -> i == 1 && j == 1 ? MT[6] : j == 0 ? MT[5] : tone(MT, 3.9), all(MT[3]), null, all(MT[6]), all(MT[1]));
  strapLeg(-17.5);
  pr(-15.9, -.05, 4.4, -.6, 2.75, -14.4, -.05, 4.4, -.6, 2.6, 5, 2, 3, t, t, null, t, all(MT[5]), null);
 }

 static void sabaton(int k) {
  P sole = all(LT[0]);
  switch (k) {
   case 0 -> {
    P b = (i, j, w, h) -> j % 2 == 0 ? tone(MT, 5) : tone(MT, 2.6), sd = (i, j, w, h) -> j == h - 1 ? MT[2] : i % 2 == 0 ? tone(MT, 4.6) : tone(MT, 2.8), p = plate(101, 4);
    pr(-24.3, -.1, 4.4, -2.4, 2.4, -21.5, -.1, 4.4, -2.4, 2.4, 5, 3, 5, p, p, p, p, all(MT[5]), sole);
    pr(-24.3, -.1, 4.4, 2.4, 4.3, -22.9, -.1, 4.4, 2.4, 3.9, 5, 1, 3, all(MT[4]), sd, null, sd, b, sole);
    two(v(-.1, -22.9, 3.9), v(4.4, -22.9, 3.9), v(4.4, -21.7, 2.45), v(-.1, -21.7, 2.45), 5, 3, b);
    tri(-22.9, 3.9, -21.7, 2.45, MT[3]);
   }
   case 1 -> {
    P p = plate(104, 4.3), s = steel(MT, 4, 105, .3, 0, -.3, 0);
    pr(-24.3, -.1, 4.4, -2.4, 2.4, -21.3, -.1, 4.4, -2.4, 2.4, 5, 3, 5, null, (i, j, w, h) -> i == 3 && j == 1 ? BRS[6] : p.at(i, j, w, h), p, p, all(MT[6]), sole);
    pr(-24.3, -.1, 4.4, 2.4, 4.2, -23.2, -.1, 4.4, 2.4, 4.2, 5, 1, 2, all(MT[6]), all(MT[3]), null, all(MT[3]), null, sole);
    two(v(-.1, -23.2, 4.2), v(4.4, -23.2, 4.2), v(4.4, -21.3, 2.4), v(-.1, -21.3, 2.4), 5, 3, (i, j, w, h) -> i == 2 ? MT[6] : s.at(i, j, w, h));
    tri(-23.2, 4.2, -21.3, 2.4, MT[4]);
   }
   case 2 -> {
    P c = links();
    pr(-24.25, -.08, 4.38, -2.38, 2.38, -21, -.08, 4.38, -2.38, 2.38, 5, 4, 5, c, c, c, c, null, sole);
    cap(4.1);
   }
   default -> {
    P l = (i, j, w, h) -> tone(LT, j == h - 1 ? 1.2 : 3 + (hash(i, j, 9) % 3 - 1) * .35), t = plate(108, 4.5), b = belt();
    pr(-24.25, -.08, 4.38, -2.38, 2.38, -20.9, -.08, 4.38, -2.38, 2.38, 5, 4, 5, l, l, l, l, all(LT[4]), sole);
    cap(3.9);
    pr(-22.7, .6, 3.75, 2.38, 2.8, -20.5, .6, 3.75, 2.38, 2.8, 3, 2, 1, t, all(MT[3]), null, all(MT[3]), all(MT[6]), all(MT[1]));
    pr(-22, -.14, 4.45, -2.45, 2.45, -21.2, -.14, 4.45, -2.45, 2.45, 5, 1, 5, null, buckled(), b, b, null, null);
   }
  }
 }
 static void cap(double z) { P c = plate(107, 4.6); pr(-24.35, -.15, 4.45, .6, z, -22.8, -.15, 4.45, .6, z, 5, 2, 3, (i, j, w, h) -> j == 0 ? MT[6] : tone(MT, 4), c, null, c, plate(106, 5), all(LT[0])); }
 static void tri(double y0, double z0, double y1, double z1, int c) {
  two(v(4.4, y0, z0), v(4.4, y0, z1), v(4.4, y1, z1), v(4.4, y1, z1), 1, 1, all(c));
  two(v(-.1, y0, z1), v(-.1, y0, z0), v(-.1, y1, z1), v(-.1, y1, z1), 1, 1, all(c));
 }

 static void limb(int k) {
  P c = links(), w = wooly();
  if (arms(k)) {
   vambrace(k);
   only("chained", () -> pr(-12.1, 3.85, 8.25, -2.25, 2.25, -10.1, 3.85, 8.25, -2.25, 2.25, 5, 2, 5, c, c, c, null, null, null));
   only("lined", () -> pr(-5.05, 3.4, 8.56, -2.6, 2.6, -4.5, 3.4, 8.56, -2.6, 2.6, 5, 1, 5, w, w, w, w, w, w));
   if (k < 2) only("elbow", Limbs::elbow);
   for (int i = 0; i < 4; i++) { int p = i; only(SHOULDERS[i], () -> pauldron(p)); }
  } else if (legs(k)) {
   greave(k - 3);
   only("chained", () -> pr(-24.1, -.07, 4.36, -2.36, 2.36, -22.1, -.07, 4.36, -2.36, 2.36, 5, 2, 5, c, c, c, c, null, null));
   only("lined", () -> pr(-17.35, -.13, 4.6, -2.6, 2.74, -16.8, -.13, 4.6, -2.6, 2.74, 5, 1, 5, w, w, w, w, w, w));
   only("knee", Limbs::knee);
  } else sabaton(k - 6);
 }
 static BufferedImage skin(int k, boolean rusty, List<int[][]> at) {
  fs.clear();
  limb(k);
  for (int i = 0; i < fs.size(); i++) {
   F f = fs.get(i);
   double[][] moved = new double[4][];
   for (int n = 0; n < 4; n++) moved[n] = v(f.v()[n][0] - (arms(k) ? 5 : 2), f.v()[n][1] + (arms(k) ? 2 : 12), f.v()[n][2]);
   fs.set(i, new F(moved, f.uv(), f.tex(), f.tw(), f.th(), f.n(), f.tag()));
  }
  if (at.isEmpty()) at.add(pack(64));
  BufferedImage skin = paint(at.get(0), false);
  if (rusty) for (int y = 0; y < skin.getHeight(); y++) for (int x = 0; x < skin.getWidth(); x++) {
   int c = skin.getRGB(x, y), r = c >> 16 & 255, b = c & 255;
   if (c >>> 24 > 0 && Math.abs(r - b) < 36 && metal(c)) skin.setRGB(x, y, rust(c, x, y, k));
  }
  return skin;
 }

 static final String NO = "................";
 static void icon(String name, int from, String... rows) {
  String[] all = new String[16];
  Arrays.fill(all, NO);
  for (int i = 0; i < rows.length; i++) { if (rows[i].length() != 16) throw new IllegalStateException(name + " " + i + " " + rows[i].length()); all[from + i] = rows[i]; }
  ICON.put(name, all);
 }
 static {
  icon("vambraces", 4, "...5666666664...", "...2655444332...", "...2555443322...", "....25544332....", "....25544332....", "....25444332....", "....25444322....", "....25443322....", "....16666651....");
  icon("splinted_vambraces", 4, "...lLLLLLLLLl...", "...L6k6k6k6kL...", "...L5k5k4k3kL...", "....5k5k4k3k....", "....5k5k4k3k....", "....5k4k4k3k....", "....5k4k4k3k....", "....6k6k6k6k....", "....llllllll....");
  icon("bazubands", 1, "......5664......", ".....265432.....", ".....265432.....", "...ll265432ll...", "...LL265432LL...", ".....265432.....", ".....255432.....", ".....255432.....", ".....255432.....", "...ll255432ll...", "...LL255432LL...", ".....255432.....", ".....166651.....");
  icon("greaves", 4, ".566665..566665.", ".256442..256442.", "l256442ll256442l", ".256442..256442.", ".256442..256442.", "l256432ll256432l", "..2543....2543..", "..2543....2543..", "..1661....1661..");
  icon("closed_greaves", 4, ".666666..666666.", ".255443..255443.", ".265413..265413.", ".255443..255443.", ".265413..265413.", ".255443..255443.", "..2513....2513..", "..2543....2543..", ".266664..266664.");
  icon("splinted_greaves", 4, ".lLLLLl..lLLLLl.", ".6k6k6k..6k6k6k.", ".5k5k3k..5k5k3k.", ".5k5k3k..5k5k3k.", ".5k4k3k..5k4k3k.", "..5k3k....5k3k..", "..5k3k....5k3k..", "..6k6k....6k6k..", "..llll....llll..");
  icon("sabatons", 4, "...56665........", "...25443........", "...25443........", "...256654.......", "...2555163......", "...25551536.....", "...2555151536...", "...25551515153..", "...00000000000..");
  icon("plate_sabatons", 4, "...56665........", "...25443........", "...25443........", "...255454.......", "...2554466......", "...25544466.....", "...2554444466...", "...25544443332..", "...00000000000..");
  icon("mail_sabatons", 4, "...nmnmn........", "...mnmnm........", "...nmnmn........", "...mnmnmn.......", "...nmnmnmn......", "...mnmnm566.....", "...nmnmn25544...", "...mnmnm255443..", "...00000000000..");
  icon("plated_shoes", 4, "...LLLLl........", "...L565l........", "...L254l........", "...LLLLLl.......", "...sssssLl......", "...LLLLL566.....", "...LLLLL25544...", "...lllll255443..", "...kkkkkkkkkkk..");
  icon("sabaton_shell", 5, "......5664......", ".....255443.....", "....25544443....", "....25544443....", "....25544433....", "....25544433....", "....16666651....");
  icon("arms_shoulder_lames", 0, "....45666654....", "...2554444322...", "..111111111111..", "..255544443322..");
  icon("arms_shoulder_plate", 0, "....56666665....", "...2655444332...", "..265544443322..", "..666666666665..");
  icon("arms_shoulder_scales", 0, "....l4l4l4l4....", "...5252525252...", "..525252525252..", "..252525252525..");
  icon("arms_shoulder_simple", 0, "......sLLs......", "....61111116....", "....15444431....", "....61111116....");
  icon("arms_elbow", 4, "...5666666665...", "..265544443332..", "..166666666651..");
  icon("arms_chained", 12, "....mnmnmnmn....", "....nmnmnmnm....", "....mnmnmnmn....", ".....mnmnmn.....");
  icon("legs_knee", 1, "..5665....5665..", ".265543..265543.", ".266553..266553.", ".166651..166651.");
  icon("legs_chained", 13, ".mnmnmn..mnmnmn.", ".nmnmnm..nmnmnm.");
 }
 static BufferedImage woolen(int row, int... from) {
  var img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
  for (int start = 0; start < from.length; start += 2) for (int x = from[start]; x <= from[start + 1]; x++) img.setRGB(x, row, WOOL[x % 3 == 0 ? 1 : 2]);
  return img;
 }

 public static void main(String[] args) throws Exception {
  Path assets = Path.of("src/main/resources/assets/epos"), worn = assets.resolve("textures/entity/worn"), items = assets.resolve("textures/item"), models = assets.resolve("models/item");
  int[] brs = {0xff1b1f25, 0xff272d35, 0xff333b45, 0xff414b56, 0xff515d69, 0xff67747f, 0xff85929c};
  for (int m = 0; m < METALS.length; m++) {
   MT = RAMPS[m];
   for (int i = 0; i < 7; i++) BRS[i] = m == 0 ? brs[i] : shade(MT[i], .74);
   ML = mailOf(METALS[m]);
   boolean rusty = METALS[m].equals("rusty_iron");
   for (String add : ICON.keySet()) if (add.startsWith("arms_") || add.startsWith("legs_")) part(items, models, METALS[m] + "_" + add, sketch(add, rusty, 3));
   save(sketch("sabaton_shell", rusty, 4), items.resolve(METALS[m] + "_sabaton_shell.png"));
   for (int k = 0; k < KIND.length; k++) {
    String id = METALS[m] + "_" + KIND[k], where = arms(k) ? "arms" : legs(k) ? "legs" : "feet";
    List<int[][]> at = new ArrayList<>();
    BufferedImage skin = skin(k, rusty, at), icon = sketch(KIND[k], rusty, k);
    save(skin, worn.resolve(id + ".png"));
    save(stain(skin, new int[] {0xff4a3826, 0xff5a4630, 0xff3b2c1d}, 6, 51), worn.resolve(id + "_dirt.png"));
    save(stain(skin, new int[] {0xff5e1210, 0xff74181a, 0xff470c0c}, 4, 77), worn.resolve(id + "_blood.png"));
    save(icon, items.resolve(id + ".png"));
    flat(models, id, id);
    if (m == 0) {
     place = where;
     span = ",\n  \"trim_span\": " + (arms(k) ? "[2.9, 14.9]" : legs(k) ? "[5.2, 17.2]" : "[5.1, 12.3]");
     extra = f -> f.tag().startsWith("shoulder") ? "\"trim_span\": [-2.6, 9.4], " : "";
     mesh(assets.resolve("worn_mesh/" + KIND[k] + ".json"), at.get(0));
     part(items, models, KIND[k] + "_ornament", trimmed(icon, 2, 15));
    }
    String base = model(id);
    if (DYES.contains(KIND[k])) {
     int[] kept = LT.clone();
     grey(LT);
     BufferedImage grey = skin(k, rusty, at), greyIcon = sketch(KIND[k], rusty, k);
     for (int i = 0; i < LT.length; i++) LT[i] = 0xff00ff00 | i;
     BufferedImage dark = skin(k, rusty, at), darkIcon = sketch(KIND[k], rusty, k);
     System.arraycopy(kept, 0, LT, 0, kept.length);
     BufferedImage[] big = split(skin, grey, dark), small = split(icon, greyIcon, darkIcon);
     save(big[0], worn.resolve(id + "_dye.png"));
     save(big[1], worn.resolve(id + "_trim.png"));
     part(items, models, id + "_dye", small[0]);
     part(items, models, id + "_trim", small[1]);
     if (k > 0) base = dyed(id);
    }
    if (METALS[m].equals("iron")) { save(grey(icon), items.resolve("metal_base/" + KIND[k] + ".png")); flat(models.resolve("metal_base"), KIND[k], "metal_base/" + KIND[k]); }
    List<String> all = new ArrayList<>();
    if (arms(k) || legs(k)) {
     all.add(when("chained", "true", METALS[m] + "_" + where + "_chained"));
     all.add(when("lining", "\"wool\"", where + "_lined"));
    }
    all.add(base);
    all.add(trim(KIND[k]));
    if (k < 2) all.add(fitted("elbow", "arms_elbow"));
    if (arms(k)) for (String one : SHOULDERS) all.add(fitted(one, "arms_" + one));
    if (legs(k)) all.add(fitted("knee", "legs_knee"));
    Files.writeString(assets.resolve("items/" + id + ".json"), json(all.toArray(new String[0])));
   }
   if (METALS[m].equals("iron")) { save(grey(sketch("sabaton_shell", false, 4)), items.resolve("metal_base/sabaton_shell.png")); flat(models.resolve("metal_base"), "sabaton_shell", "metal_base/sabaton_shell"); }
  }
  part(items, models, "arms_lined", woolen(3, 3, 12));
  part(items, models, "legs_lined", woolen(3, 1, 6, 9, 14));
  System.out.println("limbs: " + KIND.length);
 }
}
