using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class Arms {
  static Bitmap Rotten(Bitmap b) {
    if ("rotten".Equals(b.Tag)) return b;
    b.Tag = "rotten";
    for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++) {
      Color c = b.GetPixel(x, y);
      if (c.A == 0 || c.G <= c.R || c.R < c.B || Math.Sin(x * .9 + 1.3 * Math.Sin(y * .7)) + Math.Sin(y * 1.1 + 1.7 * Math.Sin(x * .5)) < 1.3) continue;
      b.SetPixel(x, y, Color.FromArgb(c.A, (int)(c.G * .98), (int)(c.G * .66), (int)(c.G * .58)));
    }
    return b;
  }

  public static Bitmap Layered(Bitmap b, string name) {
    if (name.Contains("cursed_moralite")) return Rotten(b);
    if (!name.Contains("hartstal") || "layered".Equals(b.Tag)) return b;
    b.Tag = "layered";
    for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++) {
      Color c = b.GetPixel(x, y);
      if (c.A == 0 || c.B < c.R || c.B - c.R > 34 || c.G < c.R || c.R + c.G + c.B < 110) continue;
      double band = Math.Sin(1.3 * (x - y) * .5 + 1.5 * Math.Sin((x - y) * .55) + .9 * (x + y)), by = band > .3 ? 1.25 : band < -.3 ? .72 : 1;
      b.SetPixel(x, y, Color.FromArgb(c.A, (int)Math.Min(255, c.R * by), (int)Math.Min(255, c.G * by), (int)Math.Min(255, c.B * by)));
    }
    return b;
  }

    const int S = 32, E = 31, GL = 20;
    delegate Color? Ink(int l, int d, int x, int y);
    static readonly Color Gem = Hex(0x8E5BC4), GemLit = Hex(0xCFA5F2), GemDark = Hex(0x4E2C78);

    static Color Hex(int c) { return Color.FromArgb(255, c >> 16 & 255, c >> 8 & 255, c & 255); }
    static Bitmap Sheet(int n) { return new Bitmap(n, n, PixelFormat.Format32bppArgb); }
    static Bitmap Draw(Ink ink) { return Draw(S, ink); }
    static Bitmap Draw(int n, Ink ink) {
        Bitmap b = Sheet(n);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) { Color? c = ink(x + n - 1 - y, n - 1 - y - x, x, y); if (c.HasValue) b.SetPixel(x, y, c.Value); }
        return b;
    }
    static Color Rusted(Color[] m, int k, int x, int y, bool rust) {
        k = Math.Max(0, Math.Min(5, k));
        if (!rust) return m[k];
        int h = ((x * 7 + y * 13) ^ (x * y)) % 9;
        return h == 0 ? Hex(0x8A4A24) : h == 1 ? Hex(0x6B3319) : h == 2 ? Hex(0xA8642F) : m[k];
    }

    public static Bitmap Blade(string style, int tip, Color[] m, bool rust) { return Blade(style, GL, tip * 2, 6.5, m, rust); }
    public static Bitmap StaffBlade(string style, int tip, Color[] m, bool rust) { return Blade(style, 34, 34 + (tip * 2 - GL) * 2 / 3, 4.5, m, rust); }

    static Bitmap Blade(string style, int from, int top, double bend, Color[] m, bool rust) {
        return Draw(delegate(int l, int d, int x, int y) {
            if (from == GL && l <= GL && l > 10) return d == 0 || d == 1 || d == -1 && l > 16 ? Rusted(m, d == 1 ? 3 : d == 0 ? 2 : 1, x, y, rust) : (Color?)null;
            if (l <= from || l > top) return null;
            int left = top - l, k;
            double part = (l - from) / (double)(top - from);
            if (style == "sabre") {
                double o = d + bend * Math.Pow(part, 2.1);
                double wide = Math.Min(1.7, 0.7 + left * 0.16), back = wide;
                if (o > wide || o < -back) return null;
                k = o > 0.9 ? 5 : o > 0 ? 4 : o > -0.9 ? (part < 0.6 ? 2 : 3) : 1;
                return Rusted(m, k, x, y, rust);
            }
            if (style == "oneedge" || style == "tesak") {
                int hi = Math.Min(style == "tesak" && part > 0.45 ? 3 : 2, (left + 1) / 2), lo = left < 6 ? 0 : -1;
                if (d < lo || d > hi) return null;
                k = d == hi ? 5 : d == hi - 1 ? 4 : d == -1 ? 1 : d == 0 && part < 0.7 ? 2 : 3;
                return Rusted(m, k, x, y, rust);
            }
            int w = left < 2 ? 0 : left < (style == "dagger" ? 9 : 7) ? 1 : 2;
            if (Math.Abs(d) > w) return null;
            bool lit = (l / 2) % 7 < 2;
            if (w == 0) return Rusted(m, 5, x, y, rust);
            if (w == 1) return Rusted(m, d == 1 ? 5 : d == 0 ? 4 : 2, x, y, rust);
            double groove = style == "fuller" ? 0.85 : 0.6;
            if (d == w) k = 5;
            else if (d == -w) k = 1;
            else if (d == 0) k = part < groove ? (style == "fuller" ? 1 : 2) : 4;
            else k = d > 0 ? (lit ? 5 : 4) : d == -1 ? 3 : 2;
            return Rusted(m, k, x, y, rust);
        });
    }

    public static Bitmap Great(int size, int from, int ricasso, int top, Color[] m, bool rust) {
        return Draw(size, delegate(int l, int d, int x, int y) {
            int n = Math.Abs(d);
            if (from == GL && l <= GL && l > 10) return d == 0 || d == 1 || d == -1 && l > 16 ? Rusted(m, d == 1 ? 3 : d == 0 ? 2 : 1, x, y, rust) : (Color?)null;
            if (l <= from || l > top) return null;
            double lug = l - ricasso - 1 - n * 0.4;
            if (n > 1 && n <= 5 && Math.Abs(lug) <= (n >= 4 ? 1.6 : 1.1)) return Rusted(m, lug < -0.5 ? 1 : n >= 4 ? 5 : d > 0 ? 4 : 3, x, y, rust);
            if (l <= ricasso) return n > 1 ? (Color?)null : Rusted(m, d == 1 ? 4 : d == 0 ? 2 : 1, x, y, rust);
            int left = top - l, w = left < 2 ? 0 : left < 7 ? 1 : 2;
            if (n > w) return null;
            if (w == 0) return Rusted(m, 5, x, y, rust);
            if (w == 1) return Rusted(m, d == 1 ? 5 : d == 0 ? 4 : 2, x, y, rust);
            bool lit = (l / 2) % 7 < 2, groove = (l - ricasso) / (double)(top - ricasso) < 0.55;
            return Rusted(m, d == 2 ? 5 : d == -2 ? 1 : d == 0 ? (groove ? 2 : 4) : d > 0 ? (lit ? 5 : 4) : 3, x, y, rust);
        });
    }

    static int GuardTone(string kind, int l, int d) {
        int n = Math.Abs(d), o = l - GL, side = d > 0 ? 1 : 0, size = kind.EndsWith("_short") ? -3 : kind.EndsWith("_wide") ? 3 : 0;
        switch (kind.Split('_')[0]) {
            case "wood": return n > 7 + size || o < -1 || o > 1 ? -1 : o == -1 ? 1 : 3 + side;
            case "straight": { bool end = n >= 7 + size; return n > 8 + size || Math.Abs(o) > (end ? 2 : 1) ? -1 : end && Math.Abs(o) < 2 ? 4 + side : o == (end ? -2 : -1) ? 1 : 3 + side; }
            case "curved": {
                o -= n > 7 + size ? 2 : n > 4 + size / 2 ? 1 : 0;
                bool end = n >= 8 + size;
                return n > 10 + size || Math.Abs(o) > (end ? 2 : 1) ? -1 : end && Math.Abs(o) < 2 ? 4 + side : o == (end ? -2 : -1) ? 1 : 3 + side;
            }
            case "short": return n > 5 || Math.Abs(o) > (n == 5 ? 1 : 2) ? -1 : o == -2 || o == -1 && n == 5 ? 1 : o == 2 ? 4 + side : n % 4 < 2 ? 3 : 2 + side;
            case "rondel": return n > 6 || Math.Abs(o) > (n >= 5 ? 1 : 2) ? -1 : o <= -1 ? 1 : d >= 5 ? 5 : d <= -5 ? 2 : o >= 1 ? 4 : 3;
            case "drooping": { o += n * n / 26; return n > 10 || Math.Abs(o) > 1 ? -1 : n >= 9 ? 4 + side : o == -1 ? 1 : 3 + side; }
            case "bent": { o -= (d > 0 ? 1 : -1) * (n * n / 26); return n > 10 || Math.Abs(o) > 1 ? -1 : n >= 9 ? 4 + side : o == -1 ? 1 : 3 + side; }
            case "balls": { double r = Math.Sqrt((n - 9) * (n - 9) + o * o); return r <= 2.3 ? (r < 1.1 ? 4 : d * 0 + (o > 0 ? 5 : o < 0 ? 1 : 3)) : n > 8 || Math.Abs(o) > 1 ? -1 : o == -1 ? 1 : 3 + side; }
            case "crescent": { double c = n * n * 0.06, w = Math.Max(1.2, 2.2 - n * 0.13); return n > 10 || Math.Abs(o - c) > w ? -1 : o - c > w - 1.2 ? 4 + side : o - c < -w + 1 ? 1 : 3; }
            case "forked": { bool split = n >= 7 && Math.Abs(o) < 1; return n > 10 || split && n > 8 || Math.Abs(o) > (n >= 9 ? 3 : n >= 6 ? 2 : 1) ? -1 : o < 0 ? 1 + side : o > 0 ? 4 + side : 3; }
            case "knuckle": {
                if (d >= 0) return n > 6 || Math.Abs(o) > 1 ? -1 : n >= 5 ? 5 : o == -1 ? 1 : 4;
                double e = Math.Sqrt(Math.Pow((l - 12) / 9.0, 2) + Math.Pow(d / 8.0, 2));
                if (l <= 20 && l >= 3 && e > 0.84 && e < 1.13) return e > 1 ? 4 : 2;
                return n > 5 || Math.Abs(o) > 1 ? -1 : o == -1 ? 1 : 3;
            }
        }
        return -1;
    }

    public static Bitmap Guard(string kind, Color[] m, Color[] t, bool rust) {
        return Draw(delegate(int l, int d, int x, int y) {
            if (kind == "ornate") {
                int n = Math.Abs(d), o = l - GL - (n > 7 ? 2 : n > 4 ? 1 : 0);
                double r = Math.Sqrt((n - 9) * (n - 9) + (o - 1) * (o - 1));
                if (r <= 1.9) return r < 1 ? t[1] : t[Math.Min(5, 2 + (d > 0 ? 1 : 0) + (o > 1 ? 1 : 0) + (r < 1.5 ? 1 : 0))];
                if (n > 8 || Math.Abs(o) > 1) return null;
                if (n <= 3) return o == 1 ? t[5] : o == -1 ? t[1] : d > 0 ? t[4] : t[3];
                return Rusted(m, o == -1 ? 1 : d > 0 ? 4 : 3, x, y, rust);
            }
            int k = GuardTone(kind, l, d);
            return k < 0 ? (Color?)null : Rusted(m, k, x, y, rust);
        });
    }

    public static Bitmap Grip(Color[] m) { return Grip("plain", m, m); }

    public static Bitmap Grip(string kind, Color[] m, Color[] t) {
        return Draw(delegate(int l, int d, int x, int y) {
            int wide = kind == "swelled" && l >= 10 && l <= 15 || kind == "flared" && l >= 6 && l <= 8 ? 2 : 1;
            if (l < 6 || l > 18 || Math.Abs(d) > wide) return null;
            int k = d >= 1 ? 4 : d == 0 ? 3 : d == -1 ? 1 : 0;
            if (kind == "ribbed" && (l / 2) % 2 == 0) return m[Math.Max(0, k - 2)];
            if (kind == "banded" && (l / 2) % 3 == 0) return t[k];
            if (kind == "spiral" && ((l + d * 2) % 6 + 6) % 6 < 2) return m[Math.Max(0, k - 3)];
            if (kind == "antler" && (l * 5 + d * 7 + 35) % 9 < 2) return t[1];
            if (kind == "capped" && (l <= 7 || l >= 17)) return t[d >= 1 ? 5 : d == 0 ? 3 : 1];
            if ((l * 7 + d * 3 + 21) % 11 == 0) k = Math.Max(0, k - 1);
            return m[k];
        });
    }

    public static Bitmap CrossWrap(Color[] m, Color[] t) {
        return Draw(delegate(int l, int d, int x, int y) {
            if (l < 8 || l > 18 || Math.Abs(d) > 1) return null;
            return (l / 2) % 2 == 0 ? t[d >= 1 ? 5 : d == 0 ? 4 : 2] : m[d >= 1 ? 4 : d == 0 ? 3 : 1];
        });
    }

    public static Bitmap Wrap(Color[] m, int step, int from, int to) {
        return Draw(delegate(int l, int d, int x, int y) {
            if (l < from || l > to || Math.Abs(d) > 1) return null;
            int k = d >= 1 ? 4 : d == 0 ? 3 : d == -1 ? 2 : 1, b = ((l + d / 2) % step + step) % step;
            if (b == 0) k = Math.Max(0, k - 2); else if (b == 1 && d > 0) k = 5;
            return m[k];
        });
    }

    public static Bitmap Nails(Color[] m) { return Draw(delegate(int l, int d, int x, int y) { return (l == 16 || l == 12) && d == 0 ? (Color?)m[5] : null; }); }

    public static Bitmap Pommel(string kind, Color[] m, bool rust) {
        return Draw(delegate(int l, int d, int x, int y) {
            int n = Math.Abs(d), k = d >= 2 ? 5 : d == 1 ? 4 : d == 0 ? 3 : d == -1 ? 2 : 1;
            bool on;
            switch (kind) {
                case "knob": on = l >= 2 && l <= 6 && n <= (l == 2 || l == 6 ? 1 : 2); break;
                case "disc": on = l >= 1 && l <= 6 && n <= (l == 1 || l == 6 ? 2 : 3); k = (l == 4 && d == 0) ? 1 : d == 3 ? 4 : d == 2 ? 5 : d >= 0 ? 4 : d == -1 ? 3 : d == -2 ? 2 : 1; break;
                case "jewel": on = l >= 1 && l <= 6 && n <= (l == 1 || l == 6 ? 2 : 3); if (on && n <= 1 && l >= 3 && l <= 5) return d > 0 ? GemLit : d < 0 ? GemDark : Gem; break;
                case "lobed": on = l >= 5 && l <= 7 && n <= 4 || l >= 2 && l < 5 && (n <= 1 || n >= 3 && n <= 4 && l >= 3); k = l == 5 ? 1 : k; break;
                case "nut": on = l >= 4 && l <= 7 && n <= (l == 4 ? 3 : l == 7 ? 4 : 5); k = d >= 4 ? 5 : d >= 1 ? 4 : d >= -1 ? 3 : d >= -3 ? 2 : 1; break;
                case "pear": on = l >= 1 && l <= 8 && n <= (l >= 7 ? 1 : l >= 5 ? 2 : l >= 2 ? 3 : 1); break;
                case "ring": { double r = Math.Sqrt(d * d + (l - 4) * (l - 4)); on = r <= 4.3 && r >= 2; k = d > 1 ? 5 : d >= 0 ? 4 : d > -3 ? 2 : 1; break; }
                case "faceted": on = l >= 1 && l <= 6 && n <= (l == 1 || l == 6 ? 1 : 3); k = d >= 2 ? (l >= 4 ? 5 : 4) : d >= -1 ? (l >= 4 ? 4 : 2) : l >= 4 ? 2 : 1; break;
                case "fishtail": on = l >= 3 && l <= 8 && n <= (8 - l) * 0.8 + 1 && !(l == 4 && n == 0) && !(l == 3 && n <= 1); break;
                case "hooked": on = l >= 3 && l <= 7 && n <= 2 || d < -1 && d >= -5 && l >= 3 && l <= 6 + (d + 1) / 2 + 1; k = d >= 1 ? 5 : d >= -1 ? 4 : d >= -3 ? 3 : 2; break;
                case "crown": on = l >= 4 && l <= 7 && n <= 3 || l >= 1 && l < 4 && (n == 0 || n == 1 && l == 3 || n >= 3 && n <= 4); k = l == 4 || l == 5 ? Math.Min(5, k + 1) : k; break;
                default: on = false; break;
            }
            return on ? Rusted(m, k, x, y, rust) : (Color?)null;
        });
    }

    public static Bitmap Loose(Bitmap i) {
        int n = i.Width, a = n, b = n, c = -1, d = -1;
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (i.GetPixel(x, y).A > 0) { a = Math.Min(a, x); b = Math.Min(b, y); c = Math.Max(c, x); d = Math.Max(d, y); }
        int dx = (n - (c - a + 1)) / 2 - a, dy = (n - (d - b + 1)) / 2 - b;
        Bitmap o = Sheet(n); o.Tag = i.Tag;
        for (int y = b; y <= d; y++) for (int x = a; x <= c; x++) { Color p = i.GetPixel(x, y); if (p.A > 0) o.SetPixel(x + dx, y + dy, p); }
        return o;
    }

    public static Bitmap Hold(Color[] m) {
        return Draw(delegate(int l, int d, int x, int y) { return l < 3 || l > 18 || Math.Abs(d) > 1 ? (Color?)null : m[l < 5 || l > 16 ? (d > 0 ? 2 : 1) : d == 1 ? 4 : d == 0 ? 3 : 1]; });
    }

    public static Bitmap LongHold(Color[] m) {
        return Draw(delegate(int l, int d, int x, int y) { return l < 3 || l > 26 || Math.Abs(d) > 1 ? (Color?)null : m[l < 5 || l > 24 ? (d > 0 ? 2 : 1) : (l * 7 + d * 3 + 21) % 11 == 0 ? (d == 1 ? 3 : d == 0 ? 2 : 0) : d == 1 ? 4 : d == 0 ? 3 : 1]; });
    }

    public static Bitmap Shaft(Color[] m, int from) {
        return Draw(delegate(int l, int d, int x, int y) {
            if (l < from || l > 50 || Math.Abs(d) > 1) return null;
            int k = l < from + 3 ? 1 : d == 1 ? 4 : d == 0 ? 3 : 1;
            if ((l * 7 + d * 3 + 21) % 11 == 0) k = Math.Max(0, k - 1);
            return m[k];
        });
    }

    static int Bit(int l, int d, double reach, double up, double down) {
        double t = Math.Max(0, (d - 2) / (reach - 2)), hi = 47 + up * Math.Pow(t, 1.5), lo = 41 - down * Math.Pow(t, 1.3);
        double mid = 44 + (up - down) / 2, half = 3 + (up + down) / 2, rim = reach - 1.8 * Math.Pow((l - mid) / half, 2);
        if (d <= 2 || d > rim || l > hi || l < lo) return -1;
        return d > rim - 2.2 ? 5 : d > rim - 4.2 ? 3 : l < lo + 2 ? 2 : 4;
    }

    static int Eye(int l, int d) { return l < 41 || l > 47 || Math.Abs(d) > 2 ? -1 : l == 41 ? 1 : l == 47 ? 4 : d > 0 ? 3 : d == 0 ? 2 : 1; }

    static int HeadTone(string kind, int l, int d) {
        int n = Math.Abs(d), k, eye = Eye(l, d);
        switch (kind) {
            case "spear": case "spear_ottorlan": {
                if (kind == "spear_ottorlan" && n > 1 && n <= 8 && l >= 41 + (n - 2) * 0.5 && l <= 45 + (n - 2) * 0.35) return n >= 7 ? (d > 0 ? 5 : 3) : d > 0 ? 4 : 2;
                if (l < 36 || l > 62) return -1;
                double w = l < 46 ? -1 : l < 51 ? 1 + (l - 46) * 0.7 : Math.Min(4, (62.6 - l) * 0.42);
                if (n > w) return l > 47 || n > 1 ? -1 : l == 37 || l == 38 || l == 43 || l == 44 ? 1 : d > 0 ? 4 : d == 0 ? 3 : 1;
                return d == 0 ? (l < 57 ? 2 : 4) : d > 0 ? (d == 1 ? 4 : 5) : d == -1 ? 3 : d == -2 ? 2 : 1;
            }
            case "broad_axe_rovenolth": {
                if (eye >= 0) return eye;
                if (d < 0) return n <= 5 && l >= 41 && l <= 47 ? (l > 45 ? 3 : l > 42 ? 2 : 1) : -1;
                return Bit(l, d, 15, 2, 10);
            }
            case "halberd_rovenolth": {
                if (eye >= 0) return eye;
                if (l > 47) { double w = l < 50 ? 1.2 : Math.Min(2.6, (62.6 - l) * 0.45); if (l <= 62 && n <= w) return d == 0 ? (l < 58 ? 2 : 4) : d > 0 ? 5 : d == -1 ? 3 : 1; }
                if (d > 0) return Bit(l, d, 12, 2, 6);
                double beak = 3.4 * (1 - (n - 2) / 10.0), o = l - (44.5 - (n - 2) * 0.3);
                return n > 11 || Math.Abs(o) > beak + 0.2 ? -1 : o > beak - 1.5 ? 4 : o > -1 ? 3 : 1;
            }
            case "hatchet": case "axe": case "broad_axe": {
                if (eye >= 0) return eye;
                if (kind == "broad_axe") { k = Bit(l, n, 14, 2, 8); return k < 0 ? -1 : d < 0 && k < 5 ? k - 1 : k; }
                if (d < 0) return n <= 5 && l >= 41 && l <= 47 ? (l > 45 ? 3 : l > 42 ? 2 : 1) : -1;
                return kind == "axe" ? Bit(l, d, 13, 2, 7) : Bit(l, d, 11, 1, 4);
            }
            case "hammer": {
                int wide = n >= 7 ? 1 : 0;
                if (n > 9 || l < 40 - wide || l > 48 + wide) return -1;
                if (n == 5 || n == 6) return l < 44 ? 1 : 2;
                k = l >= 47 ? 5 : l >= 45 ? 4 : l >= 42 ? 3 : 1;
                return d < 0 ? Math.Max(1, k - 1) : k;
            }
            case "war_hammer": {
                if (l > 47 && l <= 57) return n > (58 - l) / 3.5 ? -1 : d > 0 ? 5 : d == 0 ? 4 : 2;
                if (eye >= 0) return eye;
                if (d > 0) { int wide = d > 6 ? 1 : 0; return d > 10 || l < 41 - wide || l > 47 + wide ? -1 : d > 8 ? 5 : d == 5 || d == 6 ? 1 : l >= 46 ? 5 : l >= 43 ? 4 : 2; }
                double half = 3.4 * (1 - (n - 2) / 13.0), o = l - (44 - (n - 2) * (n - 2) * 0.05);
                return n > 14 || Math.Abs(o) > half + 0.3 ? -1 : o > half - 1.6 ? 4 : o > -1 ? 3 : 1;
            }
            case "pick": {
                if (eye >= 0) return eye;
                double half = 3.2 * (1 - (n - 2) / 17.0), o = l - (44.5 - (n - 2) * (n - 2) * 0.06);
                return n > 15 || Math.Abs(o) > half + 0.3 ? -1 : o > half - 1.6 ? 5 : o > -1 ? (d > 0 ? 4 : 3) : 1;
            }
            case "hoe": {
                if (eye >= 0) return eye;
                if (d < 0) return -1;
                if (d <= 8 && l >= 44 && l <= 47) return l >= 46 ? 4 : 2;
                return d >= 7 && d <= 11 && l >= 33 && l <= 47 - (d - 7) ? (d >= 10 || l < 35 ? 5 : d >= 9 ? 4 : d == 8 ? 3 : 1) : -1;
            }
            case "shovel": {
                double w = l < 46 ? -1 : l > 55 ? (62 - l) * 0.75 : 5;
                if (n > w) return l >= 38 && l <= 47 && n <= 1 ? (l == 39 || l == 40 ? 1 : d > 0 ? 4 : d == 0 ? 3 : 1) : -1;
                return l <= 47 ? 2 : l > 57 ? 5 : n <= 1 && l < 53 ? 2 : d >= 4 ? 5 : d > 0 ? 4 : d <= -4 ? 1 : 3;
            }
            case "mace": {
                if (l >= 57 && l <= 59 && n <= 1) return d > 0 ? 5 : 3;
                if (l >= 38 && l <= 42 && n <= 1) return l <= 39 ? 1 : d > 0 ? 4 : 2;
                double r = Math.Sqrt(d * d + (l - 49) * (l - 49) * 0.8);
                if (r > 7.6) return -1;
                int q = (d + 9) / 2;
                return q >= 8 ? 4 : q == 7 ? 5 : q == 6 ? 2 : q == 5 ? 5 : q == 4 ? 3 : q == 3 ? 1 : q == 2 ? 3 : 1;
            }
            case "cudgel": {
                if (l < 32 || l > 58) return -1;
                double w = l > 56 ? 2 : Math.Min(4, 1.6 + (l - 32) * 0.13);
                if (n > w) return -1;
                if (l == 36 || l == 37 || l == 46 || l == 47) return d > 0 ? 2 : 1;
                return d >= 3 ? 5 : d >= 1 ? 4 : d >= -1 ? 3 : d == -2 ? 2 : 1;
            }
        }
        return -1;
    }

    public static Bitmap Head(string kind, Color[] m, bool rust) {
        return Draw(delegate(int l, int d, int x, int y) { int k = HeadTone(kind, l, d); return k < 0 ? (Color?)null : Rusted(m, k, x, y, rust); });
    }

    public static Bitmap Lash(Color[] m) { return Draw(delegate(int l, int d, int x, int y) { return l < 36 || l > 40 || Math.Abs(d) > 1 ? (Color?)null : m[l % 2 == 0 ? 4 : d > 0 ? 3 : 1]; }); }
    public static Bitmap Wedge(Color[] m) { return Draw(delegate(int l, int d, int x, int y) { return l < 48 || l > 50 || Math.Abs(d) > 1 ? (Color?)null : m[d > 0 ? 5 : 4]; }); }
    public static Bitmap Studs(Color[] m) { return Draw(delegate(int l, int d, int x, int y) { return (l == 42 || l == 46) && d == 0 ? (Color?)m[5] : null; }); }
    static int Noise(int x, int y, int seed) {
        unchecked { uint h = (uint)(x * 374761393 + y * 668265263 + seed * 1274126177); h = (h ^ (h >> 13)) * 1103515245; return (int)((h ^ (h >> 16)) % 100); }
    }

    public static Bitmap Worn(Bitmap i, int step) {
        int n = i.Width;
        Bitmap o = Sheet(n);
        int[] nick = { 0, 16, 36, 56 }, rust = { 0, 0, 30, 50 }, scratch = { 0, 14, 14, 16 };
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            if (i.GetPixel(x, y).A < 128 || n >= S && x + n - 1 - y <= GL) continue;
            bool edge = x == 0 || y == 0 || x == n - 1 || y == n - 1 || i.GetPixel(x - 1, y).A < 128 || i.GetPixel(x + 1, y).A < 128
                || i.GetPixel(x, y - 1).A < 128 || i.GetPixel(x, y + 1).A < 128;
            int l = x + n - 1 - y;
            if (edge && Noise(l / 3, n - 1 - y > x ? 1 : 0, 5) < nick[step]) o.SetPixel(x, y, Hex(0x1E1A18));
            else if (Noise(x / 2, y / 2, 11) < rust[step] && Noise(x, y, 3) < 78) o.SetPixel(x, y, Hex(Noise(x, y, 7) < 35 ? 0x8A4E28 : Noise(x, y, 7) < 75 ? 0x6B3A1E : 0x4A2A18));
            else if (Noise(l / 2, 2, 17) < scratch[step]) o.SetPixel(x, y, Hex(0x3A3836));
        }
        return o;
    }

    public static Bitmap Shine(Bitmap i, int step) {
        int n = i.Width, low = 2 * n, high = 0;
        Bitmap o = Sheet(n);
        System.Collections.Generic.List<double> all = new System.Collections.Generic.List<double>();
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) if (i.GetPixel(x, y).A >= 128 && !(n >= S && x + n - 1 - y <= GL)) {
            all.Add(Lum(i.GetPixel(x, y)));
            low = Math.Min(low, x + n - 1 - y);
            high = Math.Max(high, x + n - 1 - y);
        }
        all.Sort();
        double bright = all[(int)(all.Count * 0.5)];
        int every = n >= 32 ? 12 : 7, inlay = low + Math.Max(3, (high - low) / 4);
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            Color c = i.GetPixel(x, y);
            if (c.A < 128 || n >= S && x + n - 1 - y <= GL) continue;
            int l = x + n - 1 - y, d = Math.Abs(n - 1 - y - x), at = l % every;
            bool edge = x == 0 || y == 0 || x == n - 1 || y == n - 1 || i.GetPixel(x - 1, y).A < 128 || i.GetPixel(x + 1, y).A < 128
                || i.GetPixel(x, y - 1).A < 128 || i.GetPixel(x, y + 1).A < 128;
            if (step == 3 && !edge && l > low + 1 && l <= inlay) o.SetPixel(x, y, Hex((l + d) % 3 == 0 ? 0x8A5A18 : 0xF0C552));
            else if (step > 1 && !edge && (l + d) % 4 < 2) o.SetPixel(x, y, Hex((l + d) % 4 == 0 ? 0x4E6480 : 0x7E97B2));
            else if (at < 2 && Lum(c) >= bright) o.SetPixel(x, y, Hex(0xFFFFFF));
        }
        return o;
    }

    static double Lum(Color c) { return (0.3 * c.R + 0.59 * c.G + 0.11 * c.B) / 255.0; }
}
