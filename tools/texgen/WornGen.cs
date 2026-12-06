using System;
using System.Drawing;

// Worn looks: the textures drawn on the body for each worn thing (64 x 32, the vanilla armour layout), made by editing
// the vanilla armour textures (leather for cloth, chainmail, iron): the parts the thing covers are kept, recoloured
// along a ramp by their brightness, and given a surface of their own (weave, quilting, rust). For each look also two
// masks of the same shape for dirt and blood, which the game lays over it as they build up.
public static class WornGen {
    static double R(int seed, int x, int y) {
        unchecked {
            uint h = (uint)(seed * 374761393 + x * 668265263 + y * 2147483647);
            h = (h ^ (h >> 13)) * 1274126177u;
            return ((h ^ (h >> 16)) & 0xFFFFFF) / (double)0xFFFFFF;
        }
    }

    static Color Lerp(Color[] ramp, double v) {
        v = Math.Max(0, Math.Min(0.9999, v)) * (ramp.Length - 1);
        int i = (int)v; double t = v - i;
        Color a = ramp[i], b = ramp[Math.Min(ramp.Length - 1, i + 1)];
        return Color.FromArgb(255, (int)(a.R + (b.R - a.R) * t), (int)(a.G + (b.G - a.G) * t), (int)(a.B + (b.B - a.B) * t));
    }

    // regions: "x,y,w,h;x,y,w,h" in the 64 x 32 sheet
    static bool In(string regions, int x, int y) {
        foreach (string r in regions.Split(';')) {
            if (r.Length == 0) continue;
            string[] p = r.Split(',');
            int rx = int.Parse(p[0]), ry = int.Parse(p[1]), rw = int.Parse(p[2]), rh = int.Parse(p[3]);
            if (x >= rx && x < rx + rw && y >= ry && y < ry + rh) return true;
        }
        return false;
    }

    // surface: "weave", "quilt", "felt", "mail", "plate", "leather", "wrap"
    public static Bitmap Look(Bitmap source, string regions, Color[] ramp, string surface, int seed, bool fill) {
        var b = new Bitmap(64, 32, System.Drawing.Imaging.PixelFormat.Format32bppArgb);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
            if (!In(regions, x, y)) continue;
            Color s = source.GetPixel(x, y);
            if (s.A < 10) {
                if (!fill) continue;
                s = Color.FromArgb(255, 150, 150, 150);       // vanilla sleeves are short: gloves and vambraces fill the arm
            }
            double v = (s.R * 0.3 + s.G * 0.59 + s.B * 0.11) / 255.0;
            v = 0.15 + (v - 0.35) * 1.1;                      // spread the vanilla shading over the ramp
            switch (surface) {
                case "weave": v += ((x + y) % 2 == 0 ? 0.025 : -0.015) + (R(seed, x, y) - 0.5) * 0.06; break;
                case "quilt": v += ((x + y) % 4 == 0 || (x - y + 64) % 4 == 0 ? -0.16 : 0.04) + (R(seed, x, y) - 0.5) * 0.05; break;
                case "felt": v += (R(seed, x, y) - 0.5) * 0.16; break;
                case "leather": v += (R(seed, x, y) - 0.5) * 0.1 + (y % 5 == 0 ? -0.05 : 0); break;
                case "wrap": v += (y % 2 == 0 ? 0.08 : -0.06) + ((x + y / 2) % 5 == 0 ? -0.1 : 0); break;
                case "mail": v += (R(seed, x, y) - 0.5) * 0.12; break;
                case "plate": v += (R(seed, x, y) - 0.5) * 0.06; break;
            }
            Color c = Lerp(ramp, v);
            if ((surface == "mail" || surface == "plate") && R(seed + 5, x, y) > 0.975) {
                c = Color.FromArgb(255, (c.R * 3 + 0x8A) / 4, (c.G * 3 + 0x5A) / 4, (c.B * 3 + 0x3A) / 4);    // a faint fleck of rust
            }
            b.SetPixel(x, y, Color.FromArgb(s.A, c));
        }
        return b;
    }

    // a mask of dirt (brown, thicker low on each part) or blood (dark red blotches) over the look's own pixels;
    // its alpha is how soon a pixel shows as the soiling builds up
    public static Bitmap Soil(Bitmap look, bool blood, int seed) {
        var b = new Bitmap(64, 32, System.Drawing.Imaging.PixelFormat.Format32bppArgb);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++) {
            if (look.GetPixel(x, y).A < 10) continue;
            double n = R(seed, x / 2, y / 2) * 0.6 + R(seed + 1, x, y) * 0.4;
            Color c;
            if (blood) {
                double blot = R(seed + 2, x / 3, y / 3);
                if (blot < 0.45) continue;
                c = n > 0.5 ? Color.FromArgb(0x6E, 0x14, 0x10) : Color.FromArgb(0x9A, 0x1E, 0x18);
                n = 0.4 + blot * 0.6;
            } else {
                double low = (y % 16) / 16.0;                   // the lower part of each piece gets dirty first
                n = n * 0.6 + low * 0.5;
                c = n > 0.7 ? Color.FromArgb(0x3E, 0x2C, 0x1C) : Color.FromArgb(0x5E, 0x46, 0x2E);
            }
            b.SetPixel(x, y, Color.FromArgb((int)(Math.Min(1.0, n) * 255), c));
        }
        return b;
    }
}
