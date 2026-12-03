using System;
using System.Drawing;
using System.Drawing.Imaging;

// IAF interface textures: a campaign map on a dark wooden table, drawn in ink on paper. Glyphs are white so the
// game can tint them (ink, oxblood, faded); paper pieces are drawn in their own colours.
public static class UiGen {
    static uint Hash(uint x) { x ^= x >> 16; x *= 0x7feb352d; x ^= x >> 15; x *= 0x846ca68b; x ^= x >> 16; return x; }
    static double R(int seed, int a, int b) { return (Hash((uint)(seed * 73856093) ^ Hash((uint)(a * 19349663) ^ (uint)(b * 83492791))) & 0xFFFFFF) / (double)0x1000000; }
    static int Wrap(int v, int p) { return ((v % p) + p) % p; }
    static double Smooth(double t) { return t * t * (3 - 2 * t); }
    static int Clamp(int v) { return Math.Max(0, Math.Min(255, v)); }
    static Color C(string hex) { return ColorTranslator.FromHtml(hex); }

    // Tileable value noise over a size-px tile on a grid of cx by cy cells.
    static double Noise(int seed, double x, double y, int cx, int cy, int size) {
        double fx = x / size * cx, fy = y / size * cy;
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

    static Color Mix(Color a, Color b, double t, int alpha) {
        return Color.FromArgb(alpha, (int)(a.R + (b.R - a.R) * t), (int)(a.G + (b.G - a.G) * t), (int)(a.B + (b.B - a.B) * t));
    }

    static Bitmap New(int w, int h) {
        var b = new Bitmap(w, h, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(b)) g.Clear(Color.Transparent);
        return b;
    }

    // Table: 64 px tile of dark stained boards running across, long grain, dark seams, a knot here and there.
    public static Bitmap Table(int seed) {
        Color[] wood = { C("#140D08"), C("#1F150E"), C("#2A1C13"), C("#362519"), C("#432E20") };
        var b = New(64, 64);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            int board = y / 16, row = y % 16;
            double grain = Noise(seed + board * 13, x, row, 4, 16, 64) * 0.55 + Noise(seed + 7, x, y, 2, 32, 64) * 0.45;
            double v = 0.45 + (R(seed, board, 3) - 0.5) * 0.18 + (grain - 0.5) * 0.45;
            double kx = 10 + R(seed, board, 9) * 44, ky = board * 16 + 8;
            double kd = Math.Sqrt((x - kx) * (x - kx) * 0.35 + (y - ky) * (y - ky));
            if (kd < 3.2) v -= 0.25 * (1 - kd / 3.2);
            if (row == 15) v = 0.05; else if (row == 0) v += 0.08;
            b.SetPixel(x, y, Lerp(wood, v));
        }
        return b;
    }

    // White glyphs of 10x10 from rows of '#' (solid) and '+' (half), laid side by side on a 256x16 sheet.
    public static Bitmap Glyphs(string[] icons) {
        var b = New(256, 16);
        for (int i = 0; i < icons.Length; i++) {
            string[] rows = icons[i].Split('|');
            for (int y = 0; y < rows.Length; y++) for (int x = 0; x < rows[y].Length; x++) {
                char ch = rows[y][x];
                if (ch == '#') b.SetPixel(i * 10 + x, y, Color.White);
                else if (ch == '+') b.SetPixel(i * 10 + x, y, Color.FromArgb(130, 255, 255, 255));
            }
        }
        return b;
    }

    // Compass rose, 32x32, as two white layers side by side: the rose (to tint ink) and its north point (oxblood).
    public static Bitmap Compass() {
        var b = New(64, 32);
        double cx = 15.5, cy = 15.5;
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            double dx = x - cx, dy = y - cy, d = Math.Sqrt(dx * dx + dy * dy);
            double ang = Math.Atan2(dy, dx);
            bool ring = Math.Abs(d - 9.5) < 0.55 && ((int)Math.Round((ang + Math.PI) * 12 / Math.PI)) % 2 == 0;
            // star: long rays on the axes, short ones on the diagonals; a ray is a thin diamond
            double best = 99;
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4, len = k % 2 == 0 ? 15 : 8.5, wid = k % 2 == 0 ? 2.6 : 1.8;
                double along = dx * Math.Cos(a) + dy * Math.Sin(a), across = -dx * Math.Sin(a) + dy * Math.Cos(a);
                if (along < 0 || along > len) continue;
                double half = wid * (1 - along / len);
                if (Math.Abs(across) <= half) best = Math.Min(best, k);
            }
            bool north = best == 6;                            // the ray pointing up (angle -90 degrees)
            if (ring || (best < 99 && !north) || d < 1.3) b.SetPixel(x, y, Color.White);
            if (north) b.SetPixel(32 + x, y, Color.White);
        }
        return b;
    }

    // Markers, 12x12, three pairs of layers (outline to tint ink, fill to tint a colour): the player, a waypoint, the target.
    public static Bitmap Markers(string[] shapes) {
        var b = New(72, 12);
        for (int s = 0; s < shapes.Length; s++) {
            string[] rows = shapes[s].Split('|');
            for (int y = 0; y < rows.Length; y++) for (int x = 0; x < rows[y].Length; x++) {
                if (rows[y][x] == 'o') b.SetPixel(s * 24 + x, y, Color.White);
                if (rows[y][x] == 'f') b.SetPixel(s * 24 + 12 + x, y, Color.White);
            }
        }
        return b;
    }

    // Menu icons without their dark tiles: each 32x32 cell loses its border and every pixel close to the tile colour,
    // so the icon can lie on paper. Only the first row (the plain icons) is kept.
    public static Bitmap StripTiles(string path) {
        var src = new Bitmap(path);
        var b = New(src.Width, 32);
        for (int cell = 0; cell < src.Width / 32; cell++) {
            Color tile = src.GetPixel(cell * 32 + 5, 5);
            for (int y = 3; y < 29; y++) for (int x = 3; x < 29; x++) {
                Color c = src.GetPixel(cell * 32 + x, y);
                int d = Math.Abs(c.R - tile.R) + Math.Abs(c.G - tile.G) + Math.Abs(c.B - tile.B);
                if (c.A > 0 && d > 30) b.SetPixel(cell * 32 + x, y, c);
            }
        }
        src.Dispose();
        return b;
    }
}
