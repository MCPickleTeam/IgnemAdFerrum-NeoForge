using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;

public class BookArt {
    public const int W = 160, H = 80, GROUND = 64;
    static string vanilla, mod;
    static readonly Dictionary<string, Bitmap> cache = new Dictionary<string, Bitmap>();
    static readonly Color Ink = Color.FromArgb(255, 46, 30, 18);
    static readonly Color Paper = Color.FromArgb(255, 232, 216, 178);

    public static void Roots(string vanillaRoot, string modRoot) { vanilla = vanillaRoot; mod = modRoot; }

    public static Bitmap Tex(string name) {
        Bitmap b;
        if (cache.TryGetValue(name, out b)) return b;
        string ns = name.Substring(0, name.IndexOf(':')), path = name.Substring(name.IndexOf(':') + 1);
        string file = Path.Combine(ns == "mc" ? vanilla : mod, path.Replace('/', Path.DirectorySeparatorChar) + ".png");
        using (var raw = new Bitmap(file)) b = new Bitmap(raw);
        cache[name] = b;
        return b;
    }

    public static Bitmap Frame(string name, int frame) {
        var t = Tex(name);
        int n = t.Height / t.Width;
        return Crop(t, 0, (frame % n) * t.Width, t.Width, t.Width);
    }

    public static Bitmap Glow(Bitmap src) {
        var o = new Bitmap(src.Width, src.Height, PixelFormat.Format32bppArgb);
        for (int j = 0; j < src.Height; j++) for (int i = 0; i < src.Width; i++) {
            var p = src.GetPixel(i, j);
            o.SetPixel(i, j, p.R + p.G + p.B < 90 ? Color.Transparent : Color.FromArgb(255, p.R, p.G, p.B));
        }
        return o;
    }

    public static Bitmap Crop(Bitmap src, int x, int y, int w, int h) {
        var o = new Bitmap(w, h, PixelFormat.Format32bppArgb);
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) o.SetPixel(i, j, src.GetPixel(x + i, y + j));
        return o;
    }

    public static Bitmap Tint(Bitmap src, Color c) {
        var o = new Bitmap(src.Width, src.Height, PixelFormat.Format32bppArgb);
        for (int j = 0; j < src.Height; j++) for (int i = 0; i < src.Width; i++) {
            var p = src.GetPixel(i, j);
            o.SetPixel(i, j, Color.FromArgb(p.A, p.R * c.R / 255, p.G * c.G / 255, p.B * c.B / 255));
        }
        return o;
    }

    public static Bitmap Layer(Bitmap under, Bitmap over) {
        var o = new Bitmap(under);
        for (int j = 0; j < o.Height; j++) for (int i = 0; i < o.Width; i++) {
            var p = over.GetPixel(i, j);
            if (p.A > 0) o.SetPixel(i, j, p);
        }
        return o;
    }

    static Bitmap skin;
    public Bitmap Wear;

    public static Bitmap Skin() {
        if (skin == null) skin = Skin("linen_trousers", "linen_shirt", "straw_sandals", "felt_hat");
        return skin;
    }

    public static Bitmap Skin(params string[] layers) {
        var s = new Bitmap(Tex("iaf:entity/bandit"));
        foreach (var layer in layers) {
            var l = Tex("iaf:entity/worn/" + layer);
            for (int j = 0; j < l.Height; j++) for (int i = 0; i < l.Width; i++) { var p = l.GetPixel(i, j); if (p.A > 0) s.SetPixel(i, j, p); }
        }
        return s;
    }

    readonly Color[] px = new Color[W * H];
    readonly int[] id = new int[W * H];
    readonly List<Point> inkDots = new List<Point>();
    int next = 1;
    public bool Night;

    public int NewId() { return next++; }

    public void Put(Bitmap src, float x, float y, float scale = 1, float angle = 0, float pivotX = 0, float pivotY = 0, int group = 0, float shade = 1) {
        int who = group == 0 ? next++ : group;
        double a = angle * Math.PI / 180, cos = Math.Cos(a), sin = Math.Sin(a);
        float cx = x + pivotX * scale, cy = y + pivotY * scale;
        float reach = (src.Width + src.Height) * scale + 2;
        for (int dy = (int)(cy - reach); dy <= cy + reach; dy++) for (int dx = (int)(cx - reach); dx <= cx + reach; dx++) {
            if (dx < 0 || dy < 0 || dx >= W || dy >= H) continue;
            double rx = dx + 0.5 - cx, ry = dy + 0.5 - cy;
            double u = (rx * cos + ry * sin) / scale + pivotX, v = (-rx * sin + ry * cos) / scale + pivotY;
            if (u < 0 || v < 0 || u >= src.Width || v >= src.Height) continue;
            var p = src.GetPixel((int)u, (int)v);
            if (p.A < 128) continue;
            px[dy * W + dx] = shade == 1 ? p : Color.FromArgb(255, (int)(p.R * shade), (int)(p.G * shade), (int)(p.B * shade));
            id[dy * W + dx] = who;
        }
    }

    public void Blocks(string tex, int bx, int by, int count, int rows = 1, float scale = 1) {
        int g = NewId();
        var t = Tex(tex);
        int size = (int)(16 * scale);
        for (int r = 0; r < rows; r++) for (int i = 0; i < count; i++) Put(t, bx + i * size, by + r * size, scale, 0, 0, 0, g);
    }

    public void Ground(string top = "mc:block/grass_block_side") { Blocks(top, 0, GROUND, 10); }

    public void Item(string tex, float x, float y, float scale = 1, float angle = 0) {
        Item(Tex(tex), x, y, scale, angle);
    }

    public void Item(Bitmap t, float x, float y, float scale = 1, float angle = 0) {
        Put(t, x - 8 * scale, y - 8 * scale, scale, angle, 8, 8);
    }

    public void Pebble(float x, float y, string tex = "mc:block/cobblestone") {
        Put(Crop(Tex(tex), 3, 5, 5, 3), x, y - 3);
    }

    public PointF Figure(float x, float y, float armFront = 0, float armBack = 0, float legFront = 0, float legBack = 0, float bend = 0, bool sit = false) {
        var s = Wear ?? Skin();
        var head = Crop(s, 0, 8, 8, 8);
        var hat = Crop(s, 32, 8, 8, 8);
        var body = Crop(s, 16, 20, 4, 12);
        var arm = Crop(s, 40, 20, 4, 12);
        var leg = Crop(s, 0, 20, 4, 12);
        int g = NewId();
        float hipX = x + 2, hipY = sit ? y - 4 : y - 12;
        float lf = sit ? -90 : -legFront, lb = sit ? -90 : -legBack;
        Put(leg, hipX - 2, hipY, 1, lb, 2, 0, g, 0.7f);
        double b = bend * Math.PI / 180;
        float shX = hipX + (float)Math.Sin(b) * 10, shY = hipY - (float)Math.Cos(b) * 10;
        Put(arm, shX - 2, shY - 2, 1, -armBack, 2, 2, g, 0.7f);
        Put(leg, hipX - 2, hipY, 1, lf, 2, 0, g);
        Put(body, hipX - 2, hipY - 12, 1, bend, 2, 12, g);
        float neckX = hipX + (float)Math.Sin(b) * 12, neckY = hipY - (float)Math.Cos(b) * 12;
        Put(head, neckX - 4, neckY - 8, 1, bend * 0.5f, 4, 8, g);
        Put(hat, neckX - 4, neckY - 8, 1, bend * 0.5f, 4, 8, g);
        Put(arm, shX - 2, shY - 2, 1, -armFront, 2, 2);
        double a = armFront * Math.PI / 180;
        return new PointF(shX + (float)(Math.Sin(a) * 10), shY + (float)(Math.Cos(a) * 10));
    }

    public void Ink1(int x, int y) {
        if (x < 0 || y < 0 || x >= W || y >= H) return;
        inkDots.Add(new Point(x, y));
    }

    public void Plus(int x, int y) { for (int i = -2; i <= 2; i++) { Ink1(x + i, y); Ink1(x, y + i); } }

    public void Arrow(int x, int y) {
        for (int i = 0; i < 9; i++) Ink1(x + i, y);
        for (int i = 1; i <= 3; i++) { Ink1(x + 8 - i, y - i); Ink1(x + 8 - i, y + i); }
    }

    public Bitmap Render() {
        var o = new Bitmap(W, H, PixelFormat.Format32bppArgb);
        var dirs = new[] { 1, 0, -1, 0, 0, 1, 0, -1 };
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            int i = y * W + x;
            bool edge = false;
            for (int k = 0; k < 8; k += 2) {
                int nx = x + dirs[k], ny = y + dirs[k + 1];
                if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
                int n = id[ny * W + nx];
                if (n != 0 && n > id[i]) { edge = true; break; }
            }
            if (edge) { o.SetPixel(x, y, Ink); continue; }
            if (id[i] == 0) { o.SetPixel(x, y, Color.Transparent); continue; }
            var p = px[i];
            double l = (0.3 * p.R + 0.59 * p.G + 0.11 * p.B) / 255;
            double keep = Night ? 0.3 : 0.5;
            double r = l * 214 * (1 - keep) + p.R * keep, gg = l * 186 * (1 - keep) + p.G * keep, bb = l * 140 * (1 - keep) + p.B * keep;
            double light = Night ? 0.6 : 0.85;
            r = r * light + Paper.R * (1 - light) * (Night ? 0.35 : 1);
            gg = gg * light + Paper.G * (1 - light) * (Night ? 0.4 : 1);
            bb = bb * light + Paper.B * (1 - light) * (Night ? 0.6 : 1);
            o.SetPixel(x, y, Color.FromArgb(255, Clamp(r), Clamp(gg), Clamp(bb)));
        }
        foreach (var p in inkDots) o.SetPixel(p.X, p.Y, Ink);
        Border(o);
        return o;
    }

    static int Clamp(double v) { return Math.Max(0, Math.Min(255, (int)v)); }

    static void Border(Bitmap o) {
        var faded = Color.FromArgb(150, 46, 30, 18);
        for (int x = 0; x < W; x++) { o.SetPixel(x, 0, Ink); o.SetPixel(x, H - 1, Ink); }
        for (int y = 0; y < H; y++) { o.SetPixel(0, y, Ink); o.SetPixel(W - 1, y, Ink); }
        for (int x = 2; x < W - 2; x++) { Over(o, x, 2, faded); Over(o, x, H - 3, faded); }
        for (int y = 2; y < H - 2; y++) { Over(o, 2, y, faded); Over(o, W - 3, y, faded); }
    }

    static void Over(Bitmap o, int x, int y, Color c) {
        var p = o.GetPixel(x, y);
        if (p.A == 0) o.SetPixel(x, y, c);
        else o.SetPixel(x, y, Color.FromArgb(255, (p.R + c.R) / 2, (p.G + c.G) / 2, (p.B + c.B) / 2));
    }

    public static Bitmap Strip(params Bitmap[] frames) {
        var b = new Bitmap(W, H * frames.Length, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(b)) {
            g.Clear(Color.Transparent);
            for (int i = 0; i < frames.Length; i++) g.DrawImageUnscaled(frames[i], 0, i * H);
        }
        return b;
    }

    public static Bitmap Leather() {
        var r = new Random(7);
        var b = new Bitmap(64, 64, PixelFormat.Format32bppArgb);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double n = r.NextDouble();
            int v = (int)(70 + n * 22 + Math.Sin(x * 0.7 + y * 0.31) * 4);
            b.SetPixel(x, y, Color.FromArgb(255, v + 18, (int)(v * 0.62), (int)(v * 0.42)));
        }
        for (int i = 0; i < 40; i++) { int x = r.Next(64), y = r.Next(64); b.SetPixel(x, y, Color.FromArgb(255, 48, 28, 18)); }
        return b;
    }

    public static Bitmap Grain() {
        var r = new Random(9);
        var b = new Bitmap(64, 64, PixelFormat.Format32bppArgb);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double n = r.NextDouble();
            int a = n < 0.06 ? 34 : n < 0.3 ? 12 : 0;
            b.SetPixel(x, y, Color.FromArgb(a, 70, 48, 24));
        }
        for (int i = 0; i < 14; i++) { int x = r.Next(64), y = r.Next(64), len = 3 + r.Next(5); for (int k = 0; k < len; k++) b.SetPixel((x + k) % 64, (y + k / 3) % 64, Color.FromArgb(26, 90, 62, 30)); }
        return b;
    }
}
