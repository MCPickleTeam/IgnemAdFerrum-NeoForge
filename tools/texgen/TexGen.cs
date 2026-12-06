using System;
using System.Drawing;
using System.Drawing.Imaging;

// IAF texture generator v2, in the style of IAF's own textures: soft low-contrast natural surfaces, smooth tileable
// value noise mapped through interpolated colour ramps, gentle top-left light, no hard bands.
public static class TexGen {
    static Color C(string hex) { return ColorTranslator.FromHtml(hex); }
    public static Color[] Ramp(params string[] hex) { var r = new Color[hex.Length]; for (int i = 0; i < hex.Length; i++) r[i] = C(hex[i]); return r; }
    static uint Hash(uint x) { x ^= x >> 16; x *= 0x7feb352d; x ^= x >> 15; x *= 0x846ca68b; x ^= x >> 16; return x; }
    static double R(int seed, int a, int b) { return (Hash((uint)(seed * 73856093) ^ Hash((uint)(a * 19349663) ^ (uint)(b * 83492791))) & 0xFFFFFF) / (double)0x1000000; }
    static int Wrap(int v, int p) { return ((v % p) + p) % p; }
    static double Smooth(double t) { return t * t * (3 - 2 * t); }

    // Tileable value noise on a grid of cx by cy cells over 16 px.
    static double Noise(int seed, double x, double y, int cx, int cy) {
        double fx = x / 16.0 * cx, fy = y / 16.0 * cy;
        int x0 = (int)Math.Floor(fx), y0 = (int)Math.Floor(fy);
        double tx = Smooth(fx - x0), ty = Smooth(fy - y0);
        double a = R(seed, Wrap(x0, cx), Wrap(y0, cy)), b = R(seed, Wrap(x0 + 1, cx), Wrap(y0, cy));
        double c = R(seed, Wrap(x0, cx), Wrap(y0 + 1, cy)), d = R(seed, Wrap(x0 + 1, cx), Wrap(y0 + 1, cy));
        return (a + (b - a) * tx) + ((c + (d - c) * tx) - (a + (b - a) * tx)) * ty;
    }

    static Color Lerp(Color[] ramp, double v) {
        v = Math.Max(0, Math.Min(0.9999, v)) * (ramp.Length - 1);
        int i = (int)Math.Floor(v); double t = v - i;
        Color a = ramp[i], b = ramp[Math.Min(i + 1, ramp.Length - 1)];
        return Color.FromArgb(255, (int)(a.R + (b.R - a.R) * t), (int)(a.G + (b.G - a.G) * t), (int)(a.B + (b.B - a.B) * t));
    }

    static Color Shade(Color c, int d) { return Color.FromArgb(c.A, Clamp(c.R + d), Clamp(c.G + d), Clamp(c.B + d)); }
    static int Clamp(int v) { return Math.Max(0, Math.Min(255, v)); }
    static Bitmap New() { var b = new Bitmap(16, 16, PixelFormat.Format32bppArgb); using (var g = Graphics.FromImage(b)) g.Clear(Color.Transparent); return b; }

    // Bark: long soft fibres along the trunk, darker fissures where the fibre noise is low.
    public static Bitmap LogSide(int seed, Color[] bark) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double fibre = Noise(seed, x, y, 8, 2) * 0.6 + Noise(seed + 1, x, y, 16, 4) * 0.4;
            double v = 0.25 + fibre * 0.6;
            if (fibre < 0.32) v -= 0.18;                       // fissure
            b.SetPixel(x, y, Lerp(bark, v));
        }
        return b;
    }

    // End grain: soft growth rings, a 1 px bark rim.
    public static Bitmap LogTop(int seed, Color[] bark, Color[] wood) {
        var b = New();
        double cx = 7.5 + (R(seed, 3, 0) - 0.5) * 1.5, cy = 7.5 + (R(seed, 4, 0) - 0.5) * 1.5;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (x == 0 || y == 0 || x == 15 || y == 15) { b.SetPixel(x, y, Lerp(bark, 0.3 + 0.3 * Noise(seed, x, y, 8, 8))); continue; }
            double dx = x - cx, dy = y - cy, d = Math.Sqrt(dx * dx + dy * dy) + (Noise(seed + 2, x, y, 4, 4) - 0.5) * 1.2;
            double v = 0.55 + 0.17 * Math.Sin(d * 2.1) + (Noise(seed + 3, x, y, 16, 16) - 0.5) * 0.12;
            if (d < 1.0) v -= 0.18;
            if (x == 1 || y == 1) v -= 0.1;                    // shadow under the rim
            b.SetPixel(x, y, Lerp(wood, v));
        }
        return b;
    }

    // Planks: four boards with their own tone, long soft grain, thin shaded seams.
    public static Bitmap Planks(int seed, Color[] wood) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int board = y / 4, row = y % 4;
            double grain = Noise(seed + board * 7, x, row, 4, 16) * 0.5 + Noise(seed + 11, x, y, 2, 16) * 0.5;
            double v = 0.42 + (R(seed, board, 99) - 0.5) * 0.12 + (grain - 0.5) * 0.3;
            if (row == 3) v -= 0.22;                           // seam
            else if (row == 0) v += 0.06;                      // lit top edge
            int joint = 3 + (int)(R(seed, board, 5) * 10);
            if (x == joint && row != 3) v -= 0.16;
            b.SetPixel(x, y, Lerp(wood, v));
        }
        return b;
    }

    // Vertical boards (4 px wide) with their own tone, long grain along y and shaded seams: the body of doors and trapdoors.
    static double Boards(int seed, int x, int y) {
        int board = x / 4, col = x % 4;
        double grain = Noise(seed + board * 7, col, y, 16, 4) * 0.5 + Noise(seed + 11, x, y, 16, 2) * 0.5;
        double v = 0.45 + (R(seed, board, 77) - 0.5) * 0.12 + (grain - 0.5) * 0.28;
        if (col == 3) v -= 0.18;
        else if (col == 0) v += 0.05;
        return v;
    }

    static readonly Color Iron = Color.FromArgb(255, 58, 58, 60);
    static readonly Color IronLight = Color.FromArgb(255, 104, 104, 108);

    // Door half: framed vertical boards. Bottom: two cross bars joined by a diagonal brace, hinges on the left, handle
    // on the right. Top: one cross bar with its hinge and a four-pane window.
    public static Bitmap Door(int seed, Color[] wood, bool top) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double v = Boards(seed, x, y);
            bool bar = top ? (y == 12 || y == 13) : (y == 3 || y == 4 || y == 11 || y == 12);
            if (bar) v = 0.58 + (Noise(seed + 5, x, y, 16, 2) - 0.5) * 0.12 - ((y == 4 || y == 12 || y == 13) ? 0.1 : 0);
            if (!top && x >= 2 && x <= 13 && y > 4 && y < 11) {
                double line = 10.5 - (x - 2) * 5.0 / 11.0;
                if (Math.Abs(y - line) < 0.75) v = 0.55;
            }
            if (x == 0 || x == 15 || (!top && y == 15) || (top && y == 0)) v = 0.22;
            b.SetPixel(x, y, Lerp(wood, v));
        }
        int[] hinges = top ? new[] { 12 } : new[] { 3, 11 };
        foreach (int h in hinges) for (int x = 1; x <= 3; x++) { b.SetPixel(x, h, IronLight); b.SetPixel(x, h + 1, Iron); }
        if (top) {
            for (int y = 3; y <= 9; y++) for (int x = 3; x <= 12; x++) {
                bool mullion = x == 7 || x == 8 || y == 6;
                bool rim = x == 3 || x == 12 || y == 3 || y == 9;
                if (rim || mullion) b.SetPixel(x, y, Lerp(wood, rim ? 0.3 : 0.5));
                else b.SetPixel(x, y, Color.Transparent);
            }
        } else {
            b.SetPixel(13, 7, IronLight); b.SetPixel(13, 8, Iron); b.SetPixel(12, 8, Iron);
        }
        return b;
    }

    // Trapdoor: a two-pixel frame round vertical boards, four small openings.
    public static Bitmap Trapdoor(int seed, Color[] wood) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int edge = Math.Min(Math.Min(x, 15 - x), Math.Min(y, 15 - y));
            double v = edge == 0 ? 0.24 : edge == 1 ? 0.5 + (Noise(seed + 4, x, y, 4, 4) - 0.5) * 0.1 : Boards(seed, x, y);
            bool hole = (x == 4 || x == 5 || x == 10 || x == 11) && (y == 4 || y == 5 || y == 10 || y == 11);
            b.SetPixel(x, y, hole ? Color.Transparent : Lerp(wood, v));
        }
        return b;
    }

    // Leaves: soft clumps, transparent gaps between them, darker towards the clump edge.
    public static Bitmap Leaves(int seed, Color[] leaf) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double clump = Noise(seed, x, y, 8, 8) * 0.65 + Noise(seed + 1, x, y, 16, 16) * 0.35;
            if (clump < 0.36) { b.SetPixel(x, y, Color.Transparent); continue; }
            double v = 0.2 + (clump - 0.36) * 1.25 + (Noise(seed + 2, x, y, 4, 4) - 0.5) * 0.15;
            b.SetPixel(x, y, Lerp(leaf, v));
        }
        return b;
    }

    // Bricks made from one of the mod's stone textures: each brick takes the stone from a different offset, with a
    // lit top-left bevel and shaded bottom-right, in a thin mortar of the stone's dark tone.
    public static Bitmap BricksFrom(string stonePath, int seed, int mortarShade) {
        var stone = new Bitmap(stonePath);
        var b = New();
        int[] courseTop = { 0, 5, 10 }; int[] courseH = { 5, 5, 6 };
        int[][] cuts = { new[] { 7 }, new[] { 2, 11 }, new[] { 6, 14 } };
        for (int course = 0; course < 3; course++) {
            for (int r = 0; r < courseH[course]; r++) {
                int y = courseTop[course] + r;
                for (int x = 0; x < 16; x++) {
                    bool mortar = r == courseH[course] - 1;
                    int brick = 0; foreach (int c in cuts[course]) { if (x == c) mortar = true; if (x > c) brick++; }
                    int ox = (int)(R(seed, course, brick) * 16), oy = (int)(R(seed, brick, course) * 16);
                    Color s = stone.GetPixel(Wrap(x + ox, 16), Wrap(y + oy, 16));
                    Color px;
                    if (mortar) px = Shade(s, mortarShade);
                    else {
                        bool top = r == 0, left = false, bottom = r == courseH[course] - 2, right = false;
                        foreach (int c in cuts[course]) { if (x == Wrap(c + 1, 16)) left = true; if (x == Wrap(c - 1, 16)) right = true; }
                        int d = (top || left) ? 14 : (bottom || right) ? -12 : 0;
                        px = Shade(s, d);
                    }
                    b.SetPixel(x, y, px);
                }
            }
        }
        stone.Dispose();
        return b;
    }

    // Recolour one of the mod's textures into another palette by its brightness (keeps its texture, changes its stone).
    public static Bitmap Recolour(string path, Color[] ramp) {
        var src = new Bitmap(path); var b = New();
        double min = 1, max = 0;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) { var p = src.GetPixel(x, y); double l = (0.3 * p.R + 0.59 * p.G + 0.11 * p.B) / 255; min = Math.Min(min, l); max = Math.Max(max, l); }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            var p = src.GetPixel(x, y); if (p.A == 0) continue;
            double l = ((0.3 * p.R + 0.59 * p.G + 0.11 * p.B) / 255 - min) / Math.Max(1e-6, max - min);
            var c = Lerp(ramp, l); b.SetPixel(x, y, Color.FromArgb(p.A, c.R, c.G, c.B));
        }
        src.Dispose();
        return b;
    }

    // Sprites drawn per pixel with a palette; for plants and items.
    public static Bitmap Sprite(string[] rows, string chars, Color[] colours) {
        // a sprite is as large as its rows (16 px, or larger for long weapons)
        int h = rows.Length, w = rows[0].Length;
        var b = new Bitmap(w, h, System.Drawing.Imaging.PixelFormat.Format32bppArgb);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int i = chars.IndexOf(rows[y][x]); if (i < 0) continue; b.SetPixel(x, y, colours[i]);
        }
        return b;
    }

    // Sand: soft dune grain, fine per-pixel grains over a gentle large-scale shade.
    public static Bitmap Sand(int seed, Color[] ramp) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double v = 0.35 + Noise(seed, x, y, 4, 4) * 0.25 + (R(seed + 7, x, y) - 0.5) * 0.35;
            if (R(seed + 9, x, y) > 0.93) v += 0.2;          // a bright grain
            b.SetPixel(x, y, Lerp(ramp, v));
        }
        return b;
    }

    // Sandstone: a smooth, low-contrast pressed surface with faint bedding, and scattered sand grains in it.
    public static Bitmap Sandstone(int seed, Color[] ramp, Color[] grain) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double bed = Noise(seed + 3, x, y, 2, 6);
            double v = 0.42 + Noise(seed, x, y, 4, 4) * 0.14 + bed * 0.12;
            Color c = Lerp(ramp, v);
            double g = R(seed + 11, x, y);
            if (g > 0.84) c = Lerp(grain, R(seed + 12, x, y) * 0.3);          // visible sand grains, a shade darker
            else if (g < 0.05) c = Lerp(grain, 0.85 + R(seed + 12, x, y) * 0.15); // and a few bright ones
            b.SetPixel(x, y, c);
        }
        return b;
    }

    // Pockets: draws small crystal pockets from a sprite mask over a copy of a texture.
    public static Bitmap Overlay(string basePath, string[] rows, string chars, Color[] colours) {
        var b = new Bitmap(basePath);
        var copy = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            int k = chars.IndexOf(rows[y][x]);
            copy.SetPixel(x, y, k >= 0 ? colours[k] : b.GetPixel(x, y));
        }
        b.Dispose();
        return copy;
    }

    // ---- salt: one warm-white family; crystals are the brightest, glossiest part of it ----

    // Salt sand: soft drifts, round grains that catch light on top and cast a pixel of shade below, rare salt glints.
    public static Bitmap SaltSand(int seed, Color[] ramp) {
        var b = New();
        var v = new double[16, 16];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
            v[x, y] = 0.42 + (Noise(seed, x, y, 4, 4) - 0.5) * 0.22 + (Noise(seed + 1, x, y, 8, 8) - 0.5) * 0.14;
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double g = R(seed + 5, x, y);
            if (g > 0.80) { v[x, y] += 0.22; v[x, (y + 1) % 16] -= 0.16; }    // a grain and its shade
        }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            Color c = Lerp(ramp, v[x, y]);
            if (R(seed + 6, x, y) > 0.975) c = ramp[ramp.Length - 1];          // salt glint
            b.SetPixel(x, y, c);
        }
        return b;
    }

    // Salt sandstone: sand pressed smooth. Soft horizontal strata that wander a little, very low contrast,
    // with a scatter of embedded grains (a shade darker, some lighter) so the sand still shows.
    public static Bitmap SaltSandstone(int seed, Color[] ramp) {
        var b = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            double wander = (Noise(seed + 2, x, 0, 4, 1) - 0.5) * 3.0;
            double layer = Math.Sin((y + wander) / 16.0 * Math.PI * 2 * 3) * 0.5 + 0.5;   // three strata
            double v = 0.50 + (layer - 0.5) * 0.10 + (Noise(seed, x, y, 4, 4) - 0.5) * 0.10;
            double g = R(seed + 11, x, y);
            if (g > 0.88) v -= 0.16 + R(seed + 12, x, y) * 0.08;               // embedded grain
            else if (g < 0.04) v += 0.16;                                      // bright grain
            b.SetPixel(x, y, Lerp(ramp, v));
        }
        return b;
    }

    // One salt cube in oblique view: front face, a top face and a right face d pixels deep, a darker
    // hopper step on bigger faces and a glint on the top-left edge. Coordinates are the front face's top-left.
    static void Cube(Bitmap b, int x, int y, int s, int d, Color[] p) {
        // p: 0 outline, 1 dark (right face), 2 mid (front), 3 light (top), 4 glint, 5 hopper
        for (int j = 1; j <= d; j++) for (int i = 0; i < s; i++) Put(b, x + i + j, y - j, p[3]);
        for (int i = 1; i <= d; i++) for (int j = 0; j < s; j++) Put(b, x + s - 1 + i, y + j - i, p[1]);
        for (int j = 0; j < s; j++) for (int i = 0; i < s; i++) Put(b, x + i, y + j, p[2]);
        if (s >= 4) for (int j = 1; j < s - 1; j++) for (int i = 1; i < s - 1; i++)
            if (i == 1 || j == 1) Put(b, x + i, y + j, p[5]);                   // hopper step
        Put(b, x, y, p[4]);
        if (d > 0) Put(b, x + 1, y - 1, p[4]);
    }

    static void Put(Bitmap b, int x, int y, Color c) { if (x >= 0 && x < 16 && y >= 0 && y < 16) b.SetPixel(x, y, c); }

    static readonly int[] DX = { 1, -1, 0, 0 }, DY = { 0, 0, 1, -1 };

    // Outlines the silhouette (transparent pixels next to drawn ones) in the outline colour.
    static void Outline(Bitmap b, Color o) {
        var mark = new bool[16, 16];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            if (b.GetPixel(x, y).A != 0) continue;
            for (int k = 0; k < 4; k++) {
                int nx = x + DX[k], ny = y + DY[k];
                if (nx >= 0 && nx < 16 && ny >= 0 && ny < 16 && b.GetPixel(nx, ny).A != 0 && b.GetPixel(nx, ny) != o) mark[x, y] = true;
            }
        }
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) if (mark[x, y]) b.SetPixel(x, y, o);
    }

    // cubes: {x, y, size, depth} drawn in order (back first)
    // outline: only for the item icon (IAF items are outlined); the crystal block itself has none
    public static Bitmap Crystal(int[][] cubes, Color[] p, bool outline) {
        var b = New();
        foreach (var c in cubes) Cube(b, c[0], c[1], c[2], c[3], p);
        if (outline) Outline(b, p[0]);
        return b;
    }

    // Budding: the sandstone with small salt cubes grown into it (no outline: they sit flush in the stone).
    public static Bitmap Budding(string sandstonePath, int[][] cubes, Color[] p) {
        var b = new Bitmap(sandstonePath);
        var copy = New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) copy.SetPixel(x, y, b.GetPixel(x, y));
        b.Dispose();
        foreach (var c in cubes) {
            Cube(copy, c[0], c[1], c[2], c[3], p);

        }
        return copy;
    }

    public static void Save(Bitmap b, string path) { b.Save(path, ImageFormat.Png); b.Dispose(); }
}
