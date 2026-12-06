using System;
using System.Drawing;
using P = WornPaint.Part;
using F = WornPaint.Face;

// Every worn look, painted with WornPaint: which rows of which parts each thing covers, and its marks.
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

    /** Lifts a grey base so its average is light: a dye multiplied over it then shows its own colour, shaded. */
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

    /** A look to paint: its painter and the parts it covers. */
    sealed class Look {
        public readonly WornPaint.Painter Painter;
        public readonly P[] Parts;
        public Look(WornPaint.Painter painter, params P[] parts) { Painter = painter; Parts = parts; }
    }

    /** Cloth and leather that can be dyed: they also get a grey base (for the dye) and their trim apart. */
    static readonly System.Collections.Generic.HashSet<string> DYEABLE = new System.Collections.Generic.HashSet<string> {
        "linen_shirt", "gambeson", "linen_trousers", "felt_hat", "leather_gloves", "foot_wraps", "leather_shoes",
        "riding_boots", "padded_sleeves", "waffenrock", "padded_coif", "wool_cotte", "wool_hose", "aketon", "shoulder_mantle", "tabard" };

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
        // ---- clothing, tight on the body ----
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#DCD2B4", 11, x, y, w, Lit(f));
            if (p == P.Body && f == F.Front && y <= 3 && (x == 3 || x == 4)) return Shade(c, 0.6);   // neck opening
            if (p == P.Body && f == F.Front && y == 4 && (x == 3 || x == 4)) return WornPaint.Trim(Hex("#8A7A5A"));  // lacing
            if (p == P.Arm && Side(f) && y == 10) return Shade(c, 0.78);                            // cuff seam
            return c;
        }, P.Body, P.Arm), dir, "linen_shirt", 11);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (p == P.Body && Side(f) && y == 0) return WornPaint.Trim(WornPaint.Leather("#6A4E30", 12, x, y, w, Lit(f)));   // collar
            if (p == P.Arm && Side(f) && y >= 10) return WornPaint.Trim(WornPaint.Leather("#6A4E30", 12, x, y, w, Lit(f)));   // cuffs
            if (p == P.Body && f == F.Front && (x == 3 || x == 4) && y > 0) {                                  // laced front
                return y % 2 == 0 ? WornPaint.Trim(Hex("#5A4028")) : WornPaint.Quilt("#AE9460", x, y, w, Lit(f));
            }
            return WornPaint.Quilt("#AE9460", x + (int)f, y, w, Lit(f));
        }, P.Body, P.Arm), dir, "gambeson", 12);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#7E6E54", 13, x, y, w, Lit(f));
            if ((f == F.Right || f == F.Left) && x == 1) return Shade(c, 0.78);                     // side seam
            return c;
        }, P.Leg), dir, "linen_trousers", 13);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || Side(f) && y > 2) return null;
            if (Side(f) && y == 2) return WornPaint.Trim(Hex("#7A2E1E"));                                            // dyed band
            return WornPaint.Leather("#4E3A28", 14, x, y, w, Lit(f));
        }, P.Head), dir, "felt_hat", 14);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 9) return null;
            if (Side(f) && y == 9) return WornPaint.Leather("#7A5636", 15, x, y, w, Lit(f));         // cuff
            return WornPaint.Leather("#4E3420", 15, x, y, w, Lit(f));
        }, P.Arm), dir, "leather_gloves", 15);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 8) return null;
            Color c = WornPaint.Cloth("#CABE9E", 16, x, y, w, Lit(f));
            return (x + y * 2) % 4 == 0 ? Shade(c, 0.76) : c;                                        // the wrapping
        }, P.Leg), dir, "foot_wraps", 16);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 9) return null;
            if (f == F.Bottom || y == 11) return WornPaint.Trim(Hex("#20140C"));                                     // sole
            if (f == F.Front && y == 9 && (x == 1 || x == 2)) return WornPaint.Trim(Hex("#8A6A48"));                 // lacing
            return WornPaint.Leather("#4A3220", 17, x, y, w, Lit(f));
        }, P.Leg), dir, "leather_shoes", 17);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || Side(f) && y < 4) return null;
            if (f == F.Bottom || y == 11) return WornPaint.Trim(Hex("#1C120A"));
            if (Side(f) && y == 4) return WornPaint.Leather("#6E4C2E", 18, x, y, w, Lit(f) * 1.1);  // turned cuff
            if (Side(f) && y == 5) return WornPaint.Leather("#5A3E26", 18, x, y, w, Lit(f));
            if (f == F.Front && y == 8) return WornPaint.Trim(Hex(x == 2 ? "#B89A60" : "#2A1C12"));                                       // strap
            if (f == F.Front && y == 8 && x == 2) return Hex("#B89A60");
            return WornPaint.Leather("#3E2A1A", 18, x, y, w, Lit(f));
        }, P.Leg), dir, "riding_boots", 18);

        // a wool cotte: the everyday over-tunic, heavier than the shirt, a round neck with a trim, a belt low on the
        // hips, long sleeves narrowing to the wrist
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#8C3E2C", 25, x, y, w, Lit(f));
            if ((x + y * 3) % 7 == 0) c = Shade(c, 0.9);                                            // the weave of wool
            if (p == P.Body && Side(f) && y == 0) return WornPaint.Trim(Hex("#C8A860"));             // neck trim
            if (p == P.Body && Side(f) && y == 9) return WornPaint.Trim(x % 4 == 1 ? Hex("#B89A60") : Hex("#3A2618"));  // belt
            if (p == P.Body && Side(f) && y == 11) return Shade(c, 0.8);                             // hem
            if (p == P.Arm && Side(f) && y == 11) return WornPaint.Trim(Hex("#C8A860"));              // cuff trim
            if (p == P.Arm && (f == F.Right || f == F.Left) && x == 1) return Shade(c, 0.82);        // sleeve seam
            return c;
        }, P.Body, P.Arm), dir, "wool_cotte", 25);

        // wool hose: two close-fitting legs of cloth, pointed (laced) to the doublet at the waist, a seam behind
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#4E5A3A", 26, x, y, w, Lit(f));
            if (f == F.Back && (x == 1 || x == 2)) return Shade(c, 0.8);                             // back seam
            if (Side(f) && y == 0) return x % 2 == 0 ? WornPaint.Trim(Hex("#C8B88A")) : Shade(c, 0.86);   // the points
            if (Side(f) && y == 7) return Shade(c, 0.9);                                             // knee
            return c;
        }, P.Leg), dir, "wool_hose", 26);

        // an aketon: a lighter padded coat than the gambeson, quilted in straight upright channels, no leather
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#CFC3A0", 27, x, y, w, Lit(f));
            if (Side(f) && x % 2 == 1) c = Shade(c, 0.82);                                          // the channels
            if (f == F.Top) c = Shade(c, 1.04);
            if (p == P.Body && f == F.Front && (x == 3 || x == 4) && y > 0)                          // buttoned front
                return y % 2 == 0 ? WornPaint.Trim(Hex("#7A6440")) : Shade(c, 0.7);
            if (p == P.Body && Side(f) && y == 0) return Shade(c, 0.74);                             // standing collar
            if (p == P.Arm && Side(f) && y == 11) return Shade(c, 0.74);                             // cuff
            return c;
        }, P.Body, P.Arm), dir, "aketon", 27);

        // a padded coif: a quilted linen cap close round the head and neck, the face open
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (f == F.Front && x >= 1 && x <= 6 && y >= 2) return null;                             // the whole face open
            if (f == F.Front && (x == 0 || x == 7) && y == 7) return WornPaint.Trim(Hex("#8A7A5A"));  // tie strings at the jaw
            return WornPaint.Quilt("#D2C6A4", x + (int)f * 8, y, w, Lit(f));
        }, P.Head), dir, "padded_coif", 19);

        // ---- mail and padding ----
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (f == F.Front && x >= 2 && x <= 5 && y >= 2) return null;                             // the face
            if (f == F.Front && (x == 1 || x == 6) && y >= 2 || f == F.Front && y == 1 && x >= 1 && x <= 6)
                return WornPaint.Leather("#6A4A32", 21, x, y, w, Lit(f));                            // trim round the face
            return WornPaint.Mail(21, x + (int)f * 8, y, w, Lit(f));
        }, P.Head), dir, "rusty_mail_coif", 21);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || p == P.Arm && Side(f) && y > 6) return null;                       // sleeves to the elbow
            return WornPaint.Mail(22, x + (int)f * 8 + (p == P.Arm ? 40 : 0), y, w, Lit(f));
        }, P.Body, P.Arm), dir, "rusty_mail_hauberk", 22);

        Save(new Look((p, f, x, y, w, h) => f == F.Top ? (Color?)null
                : WornPaint.Mail(23, x + (int)f * 4, y, w, Lit(f)), P.Leg), dir, "rusty_mail_chausses", 23);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || f == F.Bottom || Side(f) && y > 10) return null;
            return WornPaint.Quilt("#9A8052", x + (int)f, y, w, Lit(f));
        }, P.Arm), dir, "padded_sleeves", 24);

        // ---- plate ----
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            int bottom = f == F.Front ? 2 : 4;
            if (Side(f) && y > bottom) return null;
            Color c = WornPaint.Plate(31, x + (int)f * 8, y, w, Lit(f));
            if (f == F.Top && (x == 3 || x == 4)) return Shade(c, 1.28);                            // comb ridge
            if (Side(f) && y == bottom - 1) return x % 3 == 1 ? Rivet : Shade(c, 1.22);             // band, rivets
            return c;
        }, P.Head), dir, "rusty_helmet", 31);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || Side(f) && y > 9) return null;
            Color c = WornPaint.Plate(32, x + (int)f * 8, y, w, Lit(f));
            if (Side(f) && y == 1) c = Shade(c, 1.25);                                               // turned neck edge
            if (f == F.Front && (x == 3 || x == 4) && y < 6) c = Shade(c, 1.22);                     // central ridge
            if (Side(f) && y == 6) return Gap;                                                       // fauld lames
            if (Side(f) && y == 8) return Gap;
            if (Side(f) && (y == 7 || y == 9) && x % 4 == 1) return Rivet;
            if ((f == F.Right || f == F.Left) && y >= 2 && y <= 4 && x == 1) return WornPaint.Leather("#4A3020", 32, x, y, w, 1); // side strap
            return c;
        }, P.Body), dir, "rusty_cuirass", 32);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || f == F.Bottom || Side(f) && (y < 3 || y > 10)) return null;
            Color c = WornPaint.Plate(33, x + (int)f * 4, y, w, Lit(f));
            if (y == 4) return f == F.Back && (x == 1 || x == 2) ? Rivet : Shade(c, 1.26);           // elbow cop
            if (y == 6 || y == 8) return Gap;                                                        // forearm lames
            if ((f == F.Right || f == F.Left) && y == 9) return WornPaint.Leather("#4A3020", 33, x, y, w, 1);
            return c;
        }, P.Arm), dir, "rusty_vambraces", 33);

        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Top || f == F.Bottom || Side(f) && y < 3) return null;
            if (f == F.Back && y >= 6) return y == 7 || y == 10 ? WornPaint.Leather("#4A3020", 34, x, y, w, 1) : (Color?)null;
            if (f == F.Back) return null;
            Color c = WornPaint.Plate(34, x + (int)f * 4, y, w, Lit(f));
            if (y == 4) return f == F.Front && (x == 1 || x == 2) ? Shade(c, 1.35) : Shade(c, 1.15); // knee cop
            if (y == 6) return Gap;
            if (f == F.Front && (x == 1 || x == 2) && y > 6) return Shade(c, 1.2);                   // shin ridge
            return c;
        }, P.Leg), dir, "rusty_greaves", 34);

        // ---- the surcoat over it all ----
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom || p == P.Arm && (Side(f) && y > 3 || f == F.Top && false)) return null;   // short sleeves
            if (p == P.Arm && f == F.Bottom) return null;
            Color c = WornPaint.Cloth("#8E2420", 41, x, y, w, Lit(f));
            if (Side(f) && (p == P.Body && y == 11 || p == P.Arm && y == 3)) return WornPaint.Trim(Hex("#C8A048"));   // gold hem
            if (p == P.Body && Side(f) && y == 7) return WornPaint.Trim(x == w / 2 && f == F.Front ? Hex("#D8C080") : Hex("#3A2618")); // belt, buckle
            if (p == P.Body && f == F.Front && y <= 1 && x >= 2 && x <= 5) return WornPaint.Trim(Hex("#C8A048"));     // collar trim
            if (p == P.Body && f == F.Front && x == 3 && y >= 2 && y <= 5) return WornPaint.Trim(Hex("#C8A048"));     // a cross on the chest
            if (p == P.Body && f == F.Front && y == 3 && x >= 2 && x <= 4) return WornPaint.Trim(Hex("#C8A048"));
            return c;
        }, P.Body, P.Arm), dir, "waffenrock", 41);

        // a shoulder mantle: a short cape of wool over the shoulders, from the neck to the chest, a trim at its edge
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            int edge = p == P.Body ? 5 : 3;                                                          // to the chest, over the shoulders
            if (Side(f) && y > edge) return null;
            Color c = WornPaint.Cloth("#3E4A5A", 42, x, y, w, Lit(f));
            if ((x * 2 + y) % 5 == 0) c = Shade(c, 0.9);                                             // the weave
            if (Side(f) && y == edge) return WornPaint.Trim(Hex("#B8A070"));                          // trimmed edge
            if (p == P.Body && f == F.Front && y == 0 && (x == 3 || x == 4)) return WornPaint.Trim(Hex("#C8B080"));   // clasp
            return c;
        }, P.Body, P.Arm), dir, "shoulder_mantle", 42);

        // a tabard: a cloth worn like a poncho, a panel before and behind, open at the sides, short flaps on the shoulders
        Save(new Look((p, f, x, y, w, h) => {
            if (f == F.Bottom) return null;
            if (p == P.Arm && (Side(f) && y > 2)) return null;                                      // shoulder flaps only
            if (p == P.Body && (f == F.Left || f == F.Right) && y > 1) return null;                 // open sides
            Color c = WornPaint.Cloth("#2E5A3A", 43, x, y, w, Lit(f));
            if (p == P.Body && (f == F.Front || f == F.Back)) {
                if (y == 11 || x == 0 || x == w - 1) return WornPaint.Trim(Hex("#D8C890"));         // bordered panels
                if (x == w / 2 || x == w / 2 - 1) return Shade(c, 0.8);                              // a darker pale down the middle
            }
            if (p == P.Arm && Side(f) && y == 2) return WornPaint.Trim(Hex("#D8C890"));
            return c;
        }, P.Body, P.Arm), dir, "tabard", 43);
    }
}
