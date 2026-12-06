using System;
using System.Drawing;

// The textures of worn things' raised parts (worn_extras/<id>.json): each box painted on its standard box layout,
// face by face, in its material, lit from above and in front, every face edged so the part reads at a glance.
public static class WornExtras {
    public const int FULL = 0, DYE = 1, TRIM = 2;

    /** Paints one box (u, v: its corner in the texture; w, h, d: its size) for one of the three files. */
    public static void Box(Bitmap b, int u, int v, int w, int h, int d, string material, string hex, int seed, bool dyed, int mode) {
        if (mode == DYE && !dyed || mode == TRIM && dyed) return;
        Face(b, u + d, v, w, d, 1.16, material, hex, seed, mode);                 // top
        Face(b, u + d + w, v, w, d, 0.70, material, hex, seed + 1, mode);         // bottom
        Face(b, u, v + d, d, h, 0.92, material, hex, seed + 2, mode);             // side
        Face(b, u + d, v + d, w, h, 1.06, material, hex, seed + 3, mode);         // front
        Face(b, u + d + w, v + d, d, h, 0.92, material, hex, seed + 4, mode);     // other side
        Face(b, u + d + w + d, v + d, w, h, 0.84, material, hex, seed + 5, mode); // back
    }

    static void Face(Bitmap b, int fx, int fy, int fw, int fh, double light, string material, string hex, int seed, int mode) {
        for (int y = 0; y < fh; y++) for (int x = 0; x < fw; x++) {
            int px = fx + x, py = fy + y;
            if (px < 0 || py < 0 || px >= b.Width || py >= b.Height) continue;
            Color c = Material(material, hex, seed, x, y, fw, light);
            bool edge = fw >= 3 && fh >= 2 && (x == 0 || x == fw - 1 || y == fh - 1);
            if (edge) c = WornPaint.Shade(c, 0.72);                              // the edge in shadow
            else if (fh >= 2 && y == 0 && material != "leather") c = WornPaint.Shade(c, 1.18);  // a bright top edge
            if (material == "plate" && fw >= 4 && fh >= 3 && y == 1 && (x == 1 || x == fw - 2))
                c = WornPaint.Hex("#D6CAB4");                                       // rivets
            if (mode == DYE) { int g = (int)(0.3 * c.R + 0.59 * c.G + 0.11 * c.B); c = Color.FromArgb(255, g, g, g); }
            b.SetPixel(px, py, c);
        }
    }

    static Color Material(string material, string hex, int seed, int x, int y, int w, double light) {
        switch (material) {
            case "plate": return WornPaint.Plate(seed, x, y, w, light);
            case "mail": return WornPaint.Mail(seed, x, y, w, light);
            case "brass": {
                Color c = WornPaint.Shade(WornPaint.Hex(hex ?? "#C8A048"), light);
                return (x + y) % 3 == 0 ? WornPaint.Shade(c, 1.2) : c;
            }
            case "cloth": return WornPaint.Cloth(hex ?? "#8A7A5A", seed, x, y, w, light);
            default: return WornPaint.Leather(hex ?? "#5A3E26", seed, x, y, w, light);   // leather, felt
        }
    }

    /** Lifts a grey base so its average is light: a dye multiplied over it then shows its own colour, shaded. */
    public static void Brighten(Bitmap b) {
        double sum = 0; int n = 0;
        for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++) { Color c = b.GetPixel(x, y); if (c.A > 0) { sum += c.R; n++; } }
        if (n == 0) return;
        double k = 210.0 / Math.Max(1, sum / n);
        for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++) {
            Color c = b.GetPixel(x, y);
            if (c.A == 0) continue;
            int v = (int)Math.Min(255, c.R * k);
            b.SetPixel(x, y, Color.FromArgb(255, v, v, v));
        }
    }
}
