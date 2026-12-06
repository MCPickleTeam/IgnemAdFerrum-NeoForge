using System;
using System.Drawing;

// Worn looks painted face by face on the 64 x 32 armour layout (head 8x8x8 at 0,0; body 8x12x4 at 16,16; arm 4x12x4
// at 40,16; leg 4x12x4 at 0,16), in the manner of good Minecraft armour art: clean planes lit lighter in the middle
// of each face, a dark outline round every face and every piece so the shapes read at a distance, bright edge
// highlights, and few, deliberate details (seams, rivets, lames, trim) instead of noise.
public static class WornPaint {
    public enum Part { Head, Body, Arm, Leg }
    public enum Face { Top, Bottom, Right, Front, Left, Back }

    static int Mode;

    public static double R(int seed, int x, int y) {
        unchecked {
            uint h = (uint)(seed * 374761393 + x * 668265263 + y * 2147483647);
            h = (h ^ (h >> 13)) * 1274126177u;
            return ((h ^ (h >> 16)) & 0xFFFFFF) / (double)0xFFFFFF;
        }
    }

    public static double Noise(int seed, int x, int y, int cell) {
        int cx = x / cell, cy = y / cell;
        double fx = (x % cell) / (double)cell, fy = (y % cell) / (double)cell;
        double a = R(seed, cx, cy), b = R(seed, cx + 1, cy), c = R(seed, cx, cy + 1), d = R(seed, cx + 1, cy + 1);
        double top = a + (b - a) * fx, bottom = c + (d - c) * fx;
        return top + (bottom - top) * fy;
    }

    public static Color Hex(string hex) { return ColorTranslator.FromHtml(hex); }

    public static Color Mix(Color a, Color b, double t) {
        t = Math.Max(0, Math.Min(1, t));
        return Color.FromArgb(255, (int)(a.R + (b.R - a.R) * t), (int)(a.G + (b.G - a.G) * t), (int)(a.B + (b.B - a.B) * t));
    }

    public static Color Shade(Color c, double f) {
        return Color.FromArgb(255, Clamp(c.R * f), Clamp(c.G * f), Clamp(c.B * f));
    }

    static int Clamp(double v) { return (int)Math.Max(0, Math.Min(255, v)); }

    static int[] Box(Part p) {
        switch (p) {
            case Part.Head: return new[] { 0, 0, 8, 8, 8 };
            case Part.Body: return new[] { 16, 16, 8, 12, 4 };
            case Part.Arm: return new[] { 40, 16, 4, 12, 4 };
            default: return new[] { 0, 16, 4, 12, 4 };
        }
    }

    public delegate Color? Painter(Part part, Face face, int x, int y, int w, int h);

    /** Paint modes: the whole look; only the dyeable cloth or leather, in grey (for a dye to tint); only the trim. */
    public const int FULL = 0, DYE = 1, TRIM = 2;

    [ThreadStatic] static bool trim;

    /** Marks a colour as trim: buckles, soles, gold edging, laces - it keeps its colour when the thing is dyed. */
    public static Color Trim(Color c) { trim = true; return c; }

    /**
     * Paints the parts with a painter asked for every pixel of every face (null leaves it clear), then outlines:
     * the pixels at the border of each painted piece of a face (next to a clear pixel or to the face's edge on the
     * sides) are darkened, as an artist outlines plates and seams.
     */
    public static Bitmap Paint(Painter painter, params Part[] parts) { return Paint(painter, FULL, parts); }

    public static Bitmap Paint(Painter painter, int mode, params Part[] parts) {
        var b = new Bitmap(64, 32, System.Drawing.Imaging.PixelFormat.Format32bppArgb);
        Mode = mode;
        foreach (Part p in parts) {
            int[] box = Box(p);
            int u = box[0], v = box[1], w = box[2], h = box[3], d = box[4];
            PaintFace(b, painter, p, Face.Top, u + d, v, w, d);
            PaintFace(b, painter, p, Face.Bottom, u + d + w, v, w, d);
            PaintFace(b, painter, p, Face.Right, u, v + d, d, h);
            PaintFace(b, painter, p, Face.Front, u + d, v + d, w, h);
            PaintFace(b, painter, p, Face.Left, u + d + w, v + d, d, h);
            PaintFace(b, painter, p, Face.Back, u + d + w + d, v + d, w, h);
        }
        return b;
    }

    static void PaintFace(Bitmap b, Painter painter, Part p, Face f, int fx, int fy, int w, int h) {
        var cells = new Color?[w, h];
        var trims = new bool[w, h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            trim = false;
            cells[x, y] = painter(p, f, x, y, w, h);
            trims[x, y] = trim;
        }
        bool side = f != Face.Top && f != Face.Bottom;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (!cells[x, y].HasValue) continue;
            Color c = cells[x, y].Value;
            bool rim = (y == 0 || !cells[x, y - 1].HasValue) || (y == h - 1 || !cells[x, y + 1].HasValue);
            bool edge = side && (x == 0 || x == w - 1) || x > 0 && !cells[x - 1, y].HasValue
                    || x < w - 1 && !cells[x + 1, y].HasValue;
            if (rim) c = Shade(c, 0.62);
            else if (edge) c = Shade(c, 0.8);
            if (Mode == DYE) {
                if (trims[x, y]) continue;
                int l = (int)(c.R * 0.3 + c.G * 0.59 + c.B * 0.11);
                c = Color.FromArgb(255, l, l, l);                     // grey, brightened later to take the dye
            } else if (Mode == TRIM && !trims[x, y]) {
                continue;
            }
            b.SetPixel(fx + x, fy + y, c);
        }
    }

    /** Light across a face: brighter in the middle, falling off to its edges (a rounded surface). */
    public static double Light(int x, int w, double top) {
        if (w <= 1) return top;
        double t = Math.Abs((x % w) / (double)(w - 1) * 2 - 1);
        return top - t * t * 0.22;
    }

    // ---- materials ----

    /** Cloth: an even dye with soft vertical folds and a hint of weave. */
    public static Color Cloth(string baseHex, int seed, int x, int y, int w, double faceLight) {
        Color c = Shade(Hex(baseHex), Light(x, w, faceLight));
        double fold = Math.Sin((x + seed % 3) * 1.6) * 0.05;
        double weave = (x + y) % 2 == 0 ? 0.02 : -0.02;
        return Shade(c, 1 + fold + weave);
    }

    /** Quilted padding: crisp diamond stitching, the padding swelling between the lines. */
    public static Color Quilt(string baseHex, int x, int y, int w, double faceLight) {
        Color c = Shade(Hex(baseHex), Light(x, w, faceLight));
        int a = (x + y) % 4, b = ((x - y) % 4 + 4) % 4;
        if (a == 0 || b == 0) return Shade(c, 0.74);
        if (a == 2 && b == 2) return Shade(c, 1.1);
        return c;
    }

    /** Leather: smooth with a little grain and a lighter worn middle. */
    public static Color Leather(string baseHex, int seed, int x, int y, int w, double faceLight) {
        Color c = Shade(Hex(baseHex), Light(x, w, faceLight));
        return Shade(c, 1 + (Noise(seed, x, y, 3) - 0.5) * 0.1);
    }

    /** Rusted mail: clear rows of rings (bright ring, dark gap, offset each row) with patches of rust. */
    public static Color Mail(int seed, int x, int y, int w, double faceLight) {
        bool ring = ((x + (y % 2)) % 2) == 0;
        Color c = ring ? Hex("#9C928A") : Hex("#2E2824");
        c = Shade(c, Light(x, w, faceLight));
        if (ring && (x + y) % 4 == 0) c = Shade(c, 1.15);
        double rust = Noise(seed + 9, x, y, 3);
        if (rust > 0.58) c = Mix(c, ring ? Hex("#9A5A30") : Hex("#4A2614"), 0.75);
        return c;
    }

    /** Rusted plate: dull steel lit across the face, a bright band near the top, clean patches of rust. */
    public static Color Plate(int seed, int x, int y, int w, double faceLight) {
        Color c = Shade(Hex("#8E857A"), Light(x, w, faceLight));
        double rust = Noise(seed + 5, x, y, 3);
        if (rust > 0.66) c = Mix(c, Hex("#8C4E28"), 0.85);
        else if (rust > 0.58) c = Mix(c, Hex("#7A5A40"), 0.6);
        return c;
    }
}
