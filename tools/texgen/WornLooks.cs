using System;
using System.Drawing;
using P = WornPaint.Part;
using F = WornPaint.Face;

public static class WornLooks {
    static bool Side(F f) { return f == F.Right || f == F.Front || f == F.Left || f == F.Back; }

    static double Lit(F f) {
        switch (f) {
            case F.Top: return 1.14;
            case F.Front: return 1.08;
            case F.Back: return 0.86;
            case F.Bottom: return 0.7;
            default: return 0.95;
        }
    }

    static void Brighten(Bitmap b) {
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

    static Color Hex(string hex) { return WornPaint.Hex(hex); }
    static Color Shade(Color c, double f) { return WornPaint.Shade(c, f); }
    static readonly Color Rivet = ColorTranslator.FromHtml("#D6CAB4");
    static readonly Color Gap = ColorTranslator.FromHtml("#241E1A");

    sealed class Look {
        public readonly WornPaint.Painter Painter;
        public readonly P[] Parts;
        public Look(WornPaint.Painter painter, params P[] parts) { Painter = painter; Parts = parts; }
    }

    static readonly System.Collections.Generic.HashSet<string> DYEABLE = new System.Collections.Generic.HashSet<string> {
        "linen_shirt", "gambeson", "linen_trousers", "felt_hat", "leather_gloves", "foot_wraps", "leather_shoes",
        "riding_boots", "padded_sleeves", "waffenrock", "padded_coif", "wool_cotte", "wool_hose", "aketon", "shoulder_mantle", "tabard", "buff_coat", "leather_jerkin" };

    static void Save(Look l, string dir, string name, int seed) {
        Bitmap look = WornPaint.Paint(l.Painter, WornPaint.FULL, l.Parts);
        look.Save(dir + "\\" + name + ".png", System.Drawing.Imaging.ImageFormat.Png);
        if (DYEABLE.Contains(name)) {
            Bitmap dye = WornPaint.Paint(l.Painter, WornPaint.DYE, l.Parts);
            Brighten(dye);
            dye.Save(dir + "\\" + name + "_dye.png", System.Drawing.Imaging.ImageFormat.Png);
            WornPaint.Paint(l.Painter, WornPaint.TRIM, l.Parts).Save(dir + "\\" + name + "_trim.png", System.Drawing.Imaging.ImageFormat.Png);
        }
        WornGen.Soil(look, false, seed + 100).Save(dir + "\\" + name + "_dirt.png", System.Drawing.Imaging.ImageFormat.Png);
        WornGen.Soil(look, true, seed + 200).Save(dir + "\\" + name + "_blood.png", System.Drawing.Imaging.ImageFormat.Png);
    }

    public static void Generate(string dir) {
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Leather("#B48A52", 41, x, y, w, Lit(f));
            if (p == P.Body && f == F.Front && (x == 3 || x == 4) && y > 0) return y % 3 == 1 ? WornPaint.Trim(Hex("#C8B48A")) : Shade(c, 0.72);
            if (p == P.Body && Side(f) && y == 0) return Shade(c, 0.78);
            if (p == P.Body && Side(f) && y == 7) return WornPaint.Trim(x % 3 == 1 ? Hex("#8A8478") : Hex("#4A3420"));
            if (p == P.Body && Side(f) && y >= 10) return Shade(c, y == 11 ? 0.8 : 0.92);
            if (p == P.Arm && Side(f) && y == 11) return Shade(c, 0.76);
            if (p == P.Arm && (f == F.Right || f == F.Left) && x == 1) return Shade(c, 0.86);
            return c;
        }, P.Body, P.Arm), dir, "buff_coat", 44);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Leather("#5E4028", 42, x, y, w, Lit(f));
            if (f == F.Front && (x == 3 || x == 4) && y > 0) return y % 2 == 0 ? WornPaint.Trim(Hex("#2A1C10")) : Shade(c, 0.82);
            if (f == F.Front && (x == 2 || x == 5) && y % 2 == 1 && y > 0) return WornPaint.Trim(Hex("#9A8A70"));
            if (Side(f) && y == 0) return Shade(c, 0.74);
            if (Side(f) && y == 8) return WornPaint.Trim(Hex("#2E2014"));
            if (Side(f) && y == 11) return Shade(c, 0.8);
            return c;
        }, P.Body), dir, "leather_jerkin", 45);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#DCD2B4", 11, x, y, w, Lit(f));
            if (p == P.Body && f == F.Front && y <= 3 && (x == 3 || x == 4)) return Shade(c, 0.6);
            if (p == P.Body && f == F.Front && y == 4 && (x == 3 || x == 4)) return WornPaint.Trim(Hex("#8A7A5A"));
            if (p == P.Arm && Side(f) && y == 10) return Shade(c, 0.78);
            return c;
        }, P.Body, P.Arm), dir, "linen_shirt", 11);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (p == P.Body && Side(f) && y == 0) return WornPaint.Trim(WornPaint.Leather("#6A4E30", 12, x, y, w, Lit(f)));
            if (p == P.Arm && Side(f) && y >= 10) return WornPaint.Trim(WornPaint.Leather("#6A4E30", 12, x, y, w, Lit(f)));
            if (p == P.Body && f == F.Front && (x == 3 || x == 4) && y > 0) {
                return y % 2 == 0 ? WornPaint.Trim(Hex("#5A4028")) : WornPaint.Quilt("#AE9460", x, y, w, Lit(f));
            }
            return WornPaint.Quilt("#AE9460", x + (int)f, y, w, Lit(f));
        }, P.Body, P.Arm), dir, "gambeson", 12);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#7E6E54", 13, x, y, w, Lit(f));
            if ((f == F.Right || f == F.Left) && x == 1) return Shade(c, 0.78);
            return c;
        }, P.Leg), dir, "linen_trousers", 13);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || Side(f) && y > 2) return null;
            if (Side(f) && y == 2) return WornPaint.Trim(Hex("#7A2E1E"));
            return WornPaint.Leather("#4E3A28", 14, x, y, w, Lit(f));
        }, P.Head), dir, "felt_hat", 14);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 9) return null;
            if (Side(f) && y == 9) return WornPaint.Leather("#7A5636", 15, x, y, w, Lit(f));
            return WornPaint.Leather("#4E3420", 15, x, y, w, Lit(f));
        }, P.Arm), dir, "leather_gloves", 15);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 8) return null;
            Color c = WornPaint.Cloth("#CABE9E", 16, x, y, w, Lit(f));
            return (x + y * 2) % 4 == 0 ? Shade(c, 0.76) : c;
        }, P.Leg), dir, "foot_wraps", 16);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 9) return null;
            if (f == F.Bottom || y == 11) return WornPaint.Trim(Hex("#20140C"));
            if (f == F.Front && y == 9 && (x == 1 || x == 2)) return WornPaint.Trim(Hex("#8A6A48"));
            return WornPaint.Leather("#4A3220", 17, x, y, w, Lit(f));
        }, P.Leg), dir, "leather_shoes", 17);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 4) return null;
            if (f == F.Bottom || y == 11) return WornPaint.Trim(Hex("#1C120A"));
            if (Side(f) && y == 4) return WornPaint.Leather("#6E4C2E", 18, x, y, w, Lit(f) * 1.1);
            if (Side(f) && y == 5) return WornPaint.Leather("#5A3E26", 18, x, y, w, Lit(f));
            if (f == F.Front && y == 8) return WornPaint.Trim(Hex(x == 2 ? "#B89A60" : "#2A1C12"));
            if (f == F.Front && y == 8 && x == 2) return Hex("#B89A60");
            return WornPaint.Leather("#3E2A1A", 18, x, y, w, Lit(f));
        }, P.Leg), dir, "riding_boots", 18);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#A8987A", 25, x, y, w, Lit(f));
            if ((x + y * 3) % 7 == 0) c = Shade(c, 0.9);
            if (p == P.Body && Side(f) && y == 0) return WornPaint.Trim(Hex("#C8A860"));
            if (p == P.Body && Side(f) && y == 9) return WornPaint.Trim(x % 4 == 1 ? Hex("#B89A60") : Hex("#3A2618"));
            if (p == P.Body && Side(f) && y == 11) return Shade(c, 0.8);
            if (p == P.Arm && Side(f) && y == 11) return WornPaint.Trim(Hex("#C8A860"));
            if (p == P.Arm && (f == F.Right || f == F.Left) && x == 1) return Shade(c, 0.82);
            return c;
        }, P.Body, P.Arm), dir, "wool_cotte", 25);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#7A6E5C", 26, x, y, w, Lit(f));
            if (f == F.Back && (x == 1 || x == 2)) return Shade(c, 0.8);
            if (Side(f) && y == 0) return x % 2 == 0 ? WornPaint.Trim(Hex("#C8B88A")) : Shade(c, 0.86);
            if (Side(f) && y == 7) return Shade(c, 0.9);
            return c;
        }, P.Leg), dir, "wool_hose", 26);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#CFC3A0", 27, x, y, w, Lit(f));
            if (Side(f) && x % 2 == 1) c = Shade(c, 0.82);
            if (f == F.Top) c = Shade(c, 1.04);
            if (p == P.Body && f == F.Front && (x == 3 || x == 4) && y > 0)
                return y % 2 == 0 ? WornPaint.Trim(Hex("#7A6440")) : Shade(c, 0.7);
            if (p == P.Body && Side(f) && y == 0) return Shade(c, 0.74);
            if (p == P.Arm && Side(f) && y == 11) return Shade(c, 0.74);
            return c;
        }, P.Body, P.Arm), dir, "aketon", 27);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (f == F.Front && x >= 1 && x <= 6 && y >= 2) return null;
            if (f == F.Front && (x == 0 || x == 7) && y == 7) return WornPaint.Trim(Hex("#8A7A5A"));
            return WornPaint.Quilt("#D2C6A4", x + (int)f * 8, y, w, Lit(f));
        }, P.Head), dir, "padded_coif", 19);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (f == F.Front && x >= 2 && x <= 5 && y >= 2) return null;
            if (f == F.Front && (x == 1 || x == 6) && y >= 2 || f == F.Front && y == 1 && x >= 1 && x <= 6)
                return WornPaint.Leather("#6A4A32", 21, x, y, w, Lit(f));
            return WornPaint.Mail(21, x + (int)f * 8, y, w, Lit(f));
        }, P.Head), dir, "rusty_mail_coif", 21);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || p == P.Arm && Side(f) && y > 6) return null;
            return WornPaint.Mail(22, x + (int)f * 8 + (p == P.Arm ? 40 : 0), y, w, Lit(f));
        }, P.Body, P.Arm), dir, "rusty_mail_hauberk", 22);

        Save(new Look((p, f, x, y, w, h) => f == F.Top ? (Color?)null
                : WornPaint.Mail(23, x + (int)f * 4, y, w, Lit(f)), P.Leg), dir, "rusty_mail_chausses", 23);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || f == F.Bottom || Side(f) && y > 10) return null;
            return WornPaint.Quilt("#9A8052", x + (int)f, y, w, Lit(f));
        }, P.Arm), dir, "padded_sleeves", 24);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            int bottom = f == F.Front ? 2 : 4;
            if (Side(f) && y > bottom) return null;
            Color c = WornPaint.Plate(31, x + (int)f * 8, y, w, Lit(f));
            if (f == F.Top && (x == 3 || x == 4)) return Shade(c, 1.28);
            if (Side(f) && y == bottom - 1) return x % 3 == 1 ? Rivet : Shade(c, 1.22);
            return c;
        }, P.Head), dir, "rusty_helmet", 31);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || Side(f) && y > 9) return null;
            Color c = WornPaint.Plate(32, x + (int)f * 8, y, w, Lit(f));
            if (Side(f) && y == 1) c = Shade(c, 1.25);
            if (f == F.Front && (x == 3 || x == 4) && y < 6) c = Shade(c, 1.22);
            if (Side(f) && y == 6) return Gap;
            if (Side(f) && y == 8) return Gap;
            if (Side(f) && (y == 7 || y == 9) && x % 4 == 1) return Rivet;
            if ((f == F.Right || f == F.Left) && y >= 2 && y <= 4 && x == 1) return WornPaint.Leather("#4A3020", 32, x, y, w, 1);
            return c;
        }, P.Body), dir, "rusty_cuirass", 32);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || f == F.Bottom || Side(f) && (y < 3 || y > 10)) return null;
            Color c = WornPaint.Plate(33, x + (int)f * 4, y, w, Lit(f));
            if (y == 4) return f == F.Back && (x == 1 || x == 2) ? Rivet : Shade(c, 1.26);
            if (y == 6 || y == 8) return Gap;
            if ((f == F.Right || f == F.Left) && y == 9) return WornPaint.Leather("#4A3020", 33, x, y, w, 1);
            return c;
        }, P.Arm), dir, "rusty_vambraces", 33);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || f == F.Bottom || Side(f) && y < 3) return null;
            if (f == F.Back && y >= 6) return y == 7 || y == 10 ? WornPaint.Leather("#4A3020", 34, x, y, w, 1) : (Color?)null;
            if (f == F.Back) return null;
            Color c = WornPaint.Plate(34, x + (int)f * 4, y, w, Lit(f));
            if (y == 4) return f == F.Front && (x == 1 || x == 2) ? Shade(c, 1.35) : Shade(c, 1.15);
            if (y == 6) return Gap;
            if (f == F.Front && (x == 1 || x == 2) && y > 6) return Shade(c, 1.2);
            return c;
        }, P.Leg), dir, "rusty_greaves", 34);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || p == P.Arm && (Side(f) && y > 3 || f == F.Top && false)) return null;
            if (p == P.Arm && f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#B4A88A", 41, x, y, w, Lit(f));
            if (Side(f) && (p == P.Body && y == 11 || p == P.Arm && y == 3)) return WornPaint.Trim(Hex("#C8A048"));
            if (p == P.Body && Side(f) && y == 7) return WornPaint.Trim(x == w / 2 && f == F.Front ? Hex("#D8C080") : Hex("#3A2618"));
            if (p == P.Body && f == F.Front && y <= 1 && x >= 2 && x <= 5) return WornPaint.Trim(Hex("#C8A048"));
            if (p == P.Body && f == F.Front && x == 3 && y >= 2 && y <= 5) return WornPaint.Trim(Hex("#C8A048"));
            if (p == P.Body && f == F.Front && y == 3 && x >= 2 && x <= 4) return WornPaint.Trim(Hex("#C8A048"));
            return c;
        }, P.Body, P.Arm), dir, "waffenrock", 41);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            int edge = p == P.Body ? 5 : 3;
            if (Side(f) && y > edge) return null;
            Color c = WornPaint.Cloth("#6E665A", 42, x, y, w, Lit(f));
            if ((x * 2 + y) % 5 == 0) c = Shade(c, 0.9);
            if (Side(f) && y == edge) return WornPaint.Trim(Hex("#B8A070"));
            if (p == P.Body && f == F.Front && y == 0 && (x == 3 || x == 4)) return WornPaint.Trim(Hex("#C8B080"));
            return c;
        }, P.Body, P.Arm), dir, "shoulder_mantle", 42);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (p == P.Arm && (Side(f) && y > 2)) return null;
            if (p == P.Body && (f == F.Left || f == F.Right) && y > 1) return null;
            Color c = WornPaint.Cloth("#C2B696", 43, x, y, w, Lit(f));
            if (p == P.Body && (f == F.Front || f == F.Back)) {
                if (y == 11 || x == 0 || x == w - 1) return WornPaint.Trim(Hex("#D8C890"));
                if (x == w / 2 || x == w / 2 - 1) return Shade(c, 0.8);
            }
            if (p == P.Arm && Side(f) && y == 2) return WornPaint.Trim(Hex("#D8C890"));
            return c;
        }, P.Body, P.Arm), dir, "tabard", 43);
    }
}
