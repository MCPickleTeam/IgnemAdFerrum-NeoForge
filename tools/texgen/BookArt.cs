using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;

public static class BookArt {
    public const int W = 320, H = 168;
    static readonly Color Ink = Color.FromArgb(235, 43, 29, 18);
    static readonly Color Faint = Color.FromArgb(150, 60, 42, 28);
    public static readonly Color Ochre = Color.FromArgb(200, 112, 70);
    public static readonly Color Straw = Color.FromArgb(214, 186, 112);
    public static readonly Color Leaf = Color.FromArgb(118, 140, 78);
    public static readonly Color Green = Color.FromArgb(96, 128, 64);
    public static readonly Color Earth = Color.FromArgb(128, 98, 66);
    public static readonly Color Stone = Color.FromArgb(140, 138, 128);
    public static readonly Color Red = Color.FromArgb(160, 58, 40);
    public static readonly Color Sky = Color.FromArgb(132, 152, 168);
    public static readonly Color Wood = Color.FromArgb(150, 108, 66);
    public static readonly Color Fire = Color.FromArgb(222, 140, 52);
    public static readonly Color Linen = Color.FromArgb(214, 204, 176);

    static Random rnd = new Random(1);
    public static void Seed(int s) { rnd = new Random(s); }
    static float J(float a) { return (float)(rnd.NextDouble() * 2 - 1) * a; }

    public static Bitmap Canvas() {
        var b = new Bitmap(W, H, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(b)) g.Clear(Color.Transparent);
        return b;
    }

    public static Graphics G(Bitmap b) {
        var g = Graphics.FromImage(b);
        g.SmoothingMode = SmoothingMode.AntiAlias;
        g.PixelOffsetMode = PixelOffsetMode.HighQuality;
        return g;
    }

    static PointF[] Wobble(PointF[] p, float a) {
        var o = new PointF[p.Length];
        for (int i = 0; i < p.Length; i++) o[i] = new PointF(p[i].X + J(a), p[i].Y + J(a));
        return o;
    }

    public static PointF[] P(params float[] xy) {
        var o = new PointF[xy.Length / 2];
        for (int i = 0; i < o.Length; i++) o[i] = new PointF(xy[i * 2], xy[i * 2 + 1]);
        return o;
    }

    public static void Line(Graphics g, float w, params float[] xy) { Line(g, w, Ink, xy); }

    public static void Line(Graphics g, float w, Color c, params float[] xy) {
        var p = Wobble(P(xy), 0.5f);
        using (var pen = new Pen(c, w) { StartCap = LineCap.Round, EndCap = LineCap.Round, LineJoin = LineJoin.Round }) {
            if (p.Length == 2) g.DrawLine(pen, p[0], p[1]); else g.DrawCurve(pen, p, 0.45f);
        }
    }

    public static void Shape(Graphics g, Color wash, float w, params float[] xy) {
        var p = Wobble(P(xy), 0.5f);
        using (var b = new SolidBrush(Color.FromArgb(120, wash))) g.FillClosedCurve(b, p, FillMode.Alternate, 0.35f);
        using (var pen = new Pen(Ink, w) { LineJoin = LineJoin.Round }) g.DrawClosedCurve(pen, p, 0.35f, FillMode.Alternate);
    }

    public static void Poly(Graphics g, Color wash, float w, params float[] xy) {
        var p = Wobble(P(xy), 0.4f);
        using (var b = new SolidBrush(Color.FromArgb(120, wash))) g.FillPolygon(b, p);
        using (var pen = new Pen(Ink, w) { LineJoin = LineJoin.Round }) g.DrawPolygon(pen, p);
    }

    public static void Hatch(Graphics g, float spacing, float angle, params float[] xy) {
        var path = new GraphicsPath();
        path.AddClosedCurve(P(xy), 0.35f);
        var old = g.Clip;
        g.SetClip(path, CombineMode.Intersect);
        var r = path.GetBounds();
        double a = angle * Math.PI / 180;
        float dx = (float)Math.Cos(a), dy = (float)Math.Sin(a);
        float len = r.Width + r.Height;
        float cx = r.X + r.Width / 2, cy = r.Y + r.Height / 2;
        using (var pen = new Pen(Faint, 0.9f)) {
            for (float t = -len; t <= len; t += spacing) {
                float ox = -dy * t, oy = dx * t;
                g.DrawLine(pen, cx + ox - dx * len, cy + oy - dy * len, cx + ox + dx * len, cy + oy + dy * len);
            }
        }
        g.Clip = old;
    }

    public static void Ellipse(Graphics g, Color wash, float w, float x, float y, float rx, float ry) {
        var pts = new List<float>();
        for (int i = 0; i < 10; i++) { double a = i * Math.PI * 2 / 10; pts.Add(x + (float)Math.Cos(a) * rx); pts.Add(y + (float)Math.Sin(a) * ry); }
        Shape(g, wash, w, pts.ToArray());
    }

    public static void Dot(Graphics g, float x, float y, float r) {
        using (var b = new SolidBrush(Ink)) g.FillEllipse(b, x - r, y - r, r * 2, r * 2);
    }

    public static void Ground(Graphics g, float y) {
        Line(g, 1.6f, 14, y, 80, y + 2, 160, y - 1, 240, y + 2, 306, y);
        for (int i = 0; i < 26; i++) { float x = 18 + i * 11 + J(3); Line(g, 0.9f, Faint, x, y + 4 + J(1), x + 5, y + 4 + J(1)); }
    }

    public static void Tuft(Graphics g, float x, float y, float h) {
        for (int i = -3; i <= 3; i++) Line(g, 1.1f, x + i * 2, y, x + i * 3.2f + J(1), y - h * (1 - Math.Abs(i) * 0.12f), x + i * 4.5f, y - h * 0.9f);
        Hatch(g, 3, 70, x - 8, y, x, y - h, x + 8, y);
    }

    public static void Pebble(Graphics g, float x, float y, float s) { Ellipse(g, Stone, 1.3f, x, y, 6 * s, 4 * s); Line(g, 0.8f, Faint, x - 3 * s, y + 1, x + 2 * s, y + 2); }

    public static void Flint(Graphics g, float x, float y) { Poly(g, Color.FromArgb(90, 92, 100), 1.3f, x - 7, y + 3, x - 2, y - 5, x + 6, y - 3, x + 7, y + 3); Line(g, 0.8f, Faint, x - 2, y - 2, x + 3, y + 2); }

    public static void Stick(Graphics g, float x, float y, float len, float tilt) {
        Line(g, 2.4f, Wood, x, y, x + len, y + tilt);
        Line(g, 1.2f, x, y - 1.2f, x + len * 0.5f, y + tilt * 0.5f - 1.4f, x + len, y + tilt - 1.2f);
        Line(g, 1.2f, x, y + 1.2f, x + len, y + tilt + 1.2f);
        Line(g, 1f, x + len * 0.6f, y + tilt * 0.6f, x + len * 0.7f, y + tilt * 0.6f - 6);
    }

    public static void Peasant(Graphics g, float x, float y, float s, float armL, float armR, bool kneel, Color tunic) {
        float hip = kneel ? y - 24 * s : y - 34 * s, sh = hip - 26 * s, head = sh - 9 * s;
        if (kneel) {
            Line(g, 1.6f, x - 4 * s, hip, x - 10 * s, y - 6 * s, x - 2 * s, y);
            Line(g, 1.6f, x + 4 * s, hip, x + 14 * s, hip + 4 * s, x + 14 * s, y);
            Line(g, 1.6f, x + 12 * s, y, x + 18 * s, y);
        } else {
            Line(g, 1.6f, x - 3 * s, hip, x - 6 * s, y);
            Line(g, 1.6f, x + 3 * s, hip, x + 6 * s, y);
            Line(g, 1.6f, x - 9 * s, y, x - 5 * s, y);
            Line(g, 1.6f, x + 5 * s, y, x + 10 * s, y);
        }
        Shape(g, tunic, 1.5f, x - 7 * s, sh, x + 7 * s, sh, x + 10 * s, hip + 6 * s, x - 10 * s, hip + 6 * s);
        Hatch(g, 4, 60, x - 7 * s, sh, x - 2 * s, sh, x - 5 * s, hip + 6 * s, x - 10 * s, hip + 6 * s);
        Line(g, 1.3f, x - 8 * s, hip, x + 8 * s, hip);
        Arm(g, x - 6 * s, sh + 2 * s, armL, s);
        Arm(g, x + 6 * s, sh + 2 * s, armR, s);
        Shape(g, Earth, 1.5f, x - 7 * s, sh + 2 * s, x - 6 * s, head - 4 * s, x, head - 10 * s, x + 6 * s, head - 4 * s, x + 7 * s, sh + 2 * s);
        Ellipse(g, Linen, 1.2f, x + 1 * s, head, 4 * s, 5 * s);
        Dot(g, x + 2.5f * s, head - 1 * s, 0.7f);
    }

    static void Arm(Graphics g, float x, float y, float deg, float s) {
        double a = deg * Math.PI / 180;
        float ex = x + (float)Math.Sin(a) * 11 * s, ey = y + (float)Math.Cos(a) * 11 * s;
        float hx = x + (float)Math.Sin(a) * 21 * s, hy = y + (float)Math.Cos(a) * 21 * s;
        Line(g, 1.6f, x, y, ex, ey, hx, hy);
        Ellipse(g, Linen, 1f, hx, hy, 2.2f * s, 2.2f * s);
    }

    public static PointF Hand(float x, float y, float deg, float s) {
        double a = deg * Math.PI / 180;
        return new PointF(x + (float)Math.Sin(a) * 21 * s, y + (float)Math.Cos(a) * 21 * s);
    }

    public static void Frame(Bitmap b) {
        using (var g = G(b)) {
            Line(g, 1.4f, 3, 3, W - 3, 3);
            Line(g, 1.4f, W - 3, 3, W - 3, H - 3);
            Line(g, 1.4f, W - 3, H - 3, 3, H - 3);
            Line(g, 1.4f, 3, H - 3, 3, 3);
            using (var pen = new Pen(Faint, 0.8f)) g.DrawRectangle(pen, 6, 6, W - 12, H - 12);
        }
    }

    public static Bitmap Leather() {
        var r = new Random(7);
        var b = new Bitmap(64, 64, PixelFormat.Format32bppArgb);
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            double n = r.NextDouble();
            int v = (int)(70 + n * 22 + Math.Sin((x * 0.7 + y * 0.31)) * 4);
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

    public static Bitmap Strip(params Bitmap[] frames) {
        var b = new Bitmap(W, H * frames.Length, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(b)) {
            g.Clear(Color.Transparent);
            for (int i = 0; i < frames.Length; i++) g.DrawImage(frames[i], 0, i * H, W, H);
        }
        return b;
    }
}
