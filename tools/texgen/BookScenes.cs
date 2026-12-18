using System;
using System.Collections.Generic;
using System.Drawing;
using A = BookArt;

public static class BookScenes {
    delegate void Paint(Graphics g, int frame);

    static Bitmap One(int seed, int frame, Paint paint) {
        A.Seed(seed);
        var b = A.Canvas();
        using (var g = A.G(b)) paint(g, frame);
        A.Frame(b);
        return b;
    }

    static Bitmap Make(int seed, int frames, Paint paint) {
        var list = new List<Bitmap>();
        for (int i = 0; i < frames; i++) list.Add(One(seed, i, paint));
        return A.Strip(list.ToArray());
    }

    static void Flame(Graphics g, float x, float y, float h, int frame) {
        float sway = frame == 0 ? -2 : 2;
        A.Shape(g, A.Fire, 1.2f, x - 5, y, x - 3, y - h * 0.5f, x + sway, y - h, x + 3, y - h * 0.45f, x + 5, y);
        A.Shape(g, Color.FromArgb(240, 200, 90), 0.8f, x - 2, y, x - 1, y - h * 0.4f, x + sway * 0.5f, y - h * 0.65f, x + 2, y);
    }

    static void Campfire(Graphics g, float x, float y, int frame) {
        A.Stick(g, x - 16, y + 2, 30, -6);
        A.Stick(g, x - 14, y - 4, 30, 8);
        for (int i = 0; i < 7; i++) A.Pebble(g, x - 20 + i * 7, y + 6, 0.7f);
        Flame(g, x - 4, y - 2, 22, frame);
        Flame(g, x + 5, y - 1, 15, 1 - frame);
    }

    public static Dictionary<string, Bitmap> All() {
        var d = new Dictionary<string, Bitmap>();

        d["intro_0"] = Make(11, 2, (g, f) => {
            A.Poly(g, A.Wood, 1.6f, 70, 120, 250, 120, 262, 132, 58, 132);
            A.Line(g, 1.6f, 80, 132, 76, 158);
            A.Line(g, 1.6f, 240, 132, 244, 158);
            A.Shape(g, A.Linen, 1.5f, 100, 112, 128, 104, 158, 110, 158, 118, 128, 112, 100, 120);
            A.Shape(g, A.Linen, 1.5f, 158, 110, 188, 104, 216, 112, 216, 120, 188, 112, 158, 118);
            for (int i = 0; i < 3; i++) {
                A.Line(g, 0.8f, 108, 110 + i * 2.5f, 150, 112 + i * 2);
                A.Line(g, 0.8f, 166, 112 + i * 2, 208, 110 + i * 2.5f);
            }
            A.Poly(g, A.Linen, 1.4f, 228, 118, 236, 118, 236, 86, 228, 86);
            A.Line(g, 1f, 232, 86, 232, 82);
            Flame(g, 232, 82, 16, f);
            A.Hatch(g, 4, 45, 58, 132, 262, 132, 250, 120, 70, 120);
        });

        d["intro_1"] = Make(12, 1, (g, f) => {
            A.Line(g, 1.2f, 14, 70, 80, 60, 140, 66, 200, 54, 306, 62);
            A.Line(g, 1.5f, 120, 158, 150, 120, 175, 92, 200, 70);
            A.Line(g, 1.5f, 200, 158, 190, 120, 196, 92, 206, 70);
            A.Hatch(g, 5, 80, 120, 158, 200, 70, 206, 70, 200, 158);
            A.Peasant(g, 92, 150, 1.4f, 20, -150, false, A.Ochre);
            var hand = A.Hand(92 + 6 * 1.4f, 150 - 34 * 1.4f - 26 * 1.4f + 2 * 1.4f, -150, 1.4f);
            A.Line(g, 2f, hand.X, hand.Y - 14, hand.X + 2, 152);
            A.Line(g, 1.6f, 250, 150, 250, 96);
            A.Poly(g, A.Wood, 1.3f, 250, 100, 284, 104, 290, 110, 284, 116, 250, 112);
            A.Poly(g, A.Wood, 1.3f, 250, 118, 218, 122, 212, 128, 218, 134, 250, 130);
            A.Tuft(g, 40, 152, 12);
            A.Tuft(g, 280, 156, 10);
        });

        d["life_0"] = Make(21, 1, (g, f) => {
            A.Line(g, 1.3f, 150, 96, 200, 70, 250, 64, 306, 80);
            A.Poly(g, A.Stone, 1.3f, 216, 66, 216, 30, 226, 30, 226, 66);
            A.Poly(g, A.Stone, 1.3f, 226, 66, 226, 42, 264, 42, 264, 66);
            A.Poly(g, A.Stone, 1.3f, 264, 66, 264, 24, 276, 24, 276, 66);
            A.Poly(g, A.Red, 1f, 270, 24, 270, 10, 284, 14, 270, 18);
            for (int i = 0; i < 4; i++) A.Line(g, 1f, 230 + i * 9, 42, 230 + i * 9, 38);
            A.Hatch(g, 3, 90, 216, 66, 276, 66, 276, 30, 216, 30);
            A.Ground(g, 150);
            A.Peasant(g, 84, 150, 1.5f, 160, 10, false, A.Ochre);
            A.Ellipse(g, A.Linen, 1.4f, 70, 92, 14, 10);
            A.Line(g, 1.2f, 64, 84, 74, 100);
            A.Line(g, 1.2f, 78, 84, 66, 100);
            A.Stick(g, 120, 146, 22, 2);
        });

        d["life_1"] = Make(22, 2, (g, f) => {
            A.Ground(g, 150);
            float arm = f == 0 ? 150 : 60;
            A.Peasant(g, 130, 150, 1.5f, 40, arm, true, A.Ochre);
            var hand = A.Hand(130 + 6 * 1.5f, 150 - 24 * 1.5f - 26 * 1.5f + 2 * 1.5f, arm, 1.5f);
            A.Pebble(g, hand.X + 2, hand.Y - 2, 0.9f);
            A.Poly(g, A.Stone, 1.4f, 168, 150, 172, 132, 196, 128, 206, 150);
            A.Hatch(g, 3, 30, 168, 150, 172, 132, 196, 128, 206, 150);
            if (f == 1) { A.Line(g, 1f, 186, 126, 192, 118); A.Line(g, 1f, 196, 128, 206, 122); A.Dot(g, 200, 116, 1.2f); A.Dot(g, 210, 124, 1.2f); }
            A.Stick(g, 230, 146, 28, -3);
            A.Stick(g, 236, 142, 24, 4);
            A.Tuft(g, 40, 152, 14);
        });

        d["life_2"] = Make(23, 2, (g, f) => {
            A.Ground(g, 150);
            A.Shape(g, Color.FromArgb(230, 220, 170), 1.2f, 262, 22, 272, 28, 274, 40, 266, 50, 270, 38, 268, 28);
            for (int i = 0; i < 5; i++) A.Dot(g, 30 + i * 47, 20 + (i % 2) * 14, 1.1f);
            A.Peasant(g, 120, 150, 1.5f, 20, -40, true, A.Ochre);
            Campfire(g, 190, 140, f);
            A.Tuft(g, 260, 152, 14);
        });

        d["gather_0"] = Make(31, 2, (g, f) => {
            A.Ground(g, 150);
            float arm = f == 0 ? -10 : -120;
            A.Peasant(g, 110, 150, 1.5f, 20, arm, true, A.Ochre);
            var hand = A.Hand(110 + 6 * 1.5f, 150 - 24 * 1.5f - 26 * 1.5f + 2 * 1.5f, arm, 1.5f);
            A.Pebble(g, hand.X + 3, hand.Y + 3, 0.8f);
            A.Pebble(g, 170, 148, 1f);
            A.Pebble(g, 196, 150, 0.8f);
            A.Flint(g, 222, 147);
            A.Stick(g, 238, 146, 34, 3);
            A.Pebble(g, 284, 149, 0.9f);
            A.Tuft(g, 40, 152, 12);
        });

        d["gather_1"] = Make(32, 2, (g, f) => {
            A.Ground(g, 150);
            A.Tuft(g, 190, 150, 34);
            A.Tuft(g, 214, 150, 28);
            A.Tuft(g, 240, 150, 36);
            float arm = f == 0 ? -100 : -160;
            A.Peasant(g, 140, 150, 1.5f, 20, arm, false, A.Ochre);
            var hand = A.Hand(140 + 6 * 1.5f, 150 - 34 * 1.5f - 26 * 1.5f + 2 * 1.5f, arm, 1.5f);
            for (int i = -2; i <= 2; i++) A.Line(g, 1.2f, A.Green, hand.X, hand.Y, hand.X + 10 + i, hand.Y + (f == 0 ? 14 : -14) + i * 3);
        });

        d["gather_2"] = Make(33, 2, (g, f) => {
            A.Ground(g, 150);
            A.Line(g, 3f, A.Wood, 230, 150, 228, 100, 232, 70);
            A.Shape(g, A.Leaf, 1.5f, 190, 80, 200, 50, 232, 36, 264, 50, 274, 80, 250, 96, 210, 96);
            A.Hatch(g, 4, 50, 190, 80, 200, 50, 232, 36, 264, 50, 274, 80, 250, 96, 210, 96);
            A.Ellipse(g, A.Red, 1.2f, 214, 78, 4, 4);
            A.Ellipse(g, A.Red, 1.2f, 248, 70, 4, 4);
            A.Ellipse(g, A.Red, 1.2f, 238, 86, 4, 4);
            float arm = f == 0 ? -140 : -100;
            A.Peasant(g, 150, 150, 1.5f, 20, arm, false, A.Ochre);
            var hand = A.Hand(150 + 6 * 1.5f, 150 - 34 * 1.5f - 26 * 1.5f + 2 * 1.5f, arm, 1.5f);
            if (f == 1) A.Ellipse(g, A.Red, 1.2f, hand.X + 3, hand.Y, 4, 4);
            A.Shape(g, A.Leaf, 1.4f, 50, 150, 52, 128, 70, 120, 90, 128, 92, 150);
            A.Ellipse(g, A.Red, 1f, 62, 134, 2.5f, 2.5f);
            A.Ellipse(g, A.Red, 1f, 78, 130, 2.5f, 2.5f);
            A.Ellipse(g, A.Red, 1f, 72, 142, 2.5f, 2.5f);
        });

        d["gather_3"] = Make(34, 1, (g, f) => {
            A.Ground(g, 146);
            for (int i = 0; i < 5; i++) A.Stick(g, 40 + i * 2, 138 - i * 4, 70, -2);
            A.Line(g, 1.3f, A.Straw, 66, 116, 68, 142);
            A.Line(g, 1.3f, A.Straw, 90, 114, 92, 140);
            A.Pebble(g, 140, 140, 1.1f);
            A.Pebble(g, 156, 142, 0.9f);
            A.Pebble(g, 148, 132, 0.8f);
            A.Flint(g, 180, 138);
            A.Flint(g, 196, 141);
            for (int i = 0; i < 9; i++) A.Line(g, 1.1f, A.Green, 228 + i * 3, 142, 236 + i * 3, 104 + (i % 3) * 4);
            A.Line(g, 1.6f, 226, 126, 262, 124);
        });

        d["work_0"] = Make(41, 3, (g, f) => {
            A.Poly(g, A.Stone, 1.2f, 20, 20, 300, 20, 300, 160, 20, 160);
            A.Hatch(g, 6, 0, 20, 20, 300, 20, 300, 160, 20, 160);
            A.Poly(g, A.Wood, 1.6f, 60, 60, 260, 60, 260, 70, 60, 70);
            Color bunch = f == 0 ? A.Green : f == 1 ? Color.FromArgb(170, 160, 90) : A.Straw;
            for (int p = 0; p < 3; p++) {
                float x = 100 + p * 60;
                A.Line(g, 2f, x, 70, x, 78);
                for (int i = -3; i <= 3; i++) A.Line(g, 1.3f, bunch, x + i, 78, x + i * 3.5f, 128 + Math.Abs(i) * -2);
                A.Line(g, 1.4f, x - 5, 82, x + 5, 82);
            }
            A.Ellipse(g, Color.FromArgb(240, 210, 110), 1.2f, 276, 40, 9, 9);
            for (int i = 0; i < 8; i++) { double a = i * Math.PI / 4; A.Line(g, 1f, 276 + (float)Math.Cos(a) * 12, 40 + (float)Math.Sin(a) * 12, 276 + (float)Math.Cos(a) * 17, 40 + (float)Math.Sin(a) * 17); }
        });

        d["work_1"] = Make(42, 2, (g, f) => {
            A.Shape(g, A.Linen, 1.5f, 50, 90, 70, 78, 96, 80, 100, 96, 80, 106, 58, 104);
            A.Shape(g, A.Linen, 1.5f, 270, 90, 250, 78, 224, 80, 220, 96, 240, 106, 262, 104);
            float ph = f * 6;
            for (int s = 0; s < 2; s++) {
                var pts = new List<float>();
                for (int x = 100; x <= 220; x += 6) { pts.Add(x); pts.Add(92 + (float)Math.Sin((x + ph + s * 9) / 9.0) * 4); }
                A.Line(g, 2f, A.Straw, pts.ToArray());
                A.Line(g, 0.9f, pts.ToArray());
            }
            for (int i = 0; i < 6; i++) A.Line(g, 1.1f, A.Straw, 228 + i * 2, 100, 250 + i * 4, 150);
            A.Line(g, 1.2f, 160, 130, 160, 150);
        });

        d["work_2"] = Make(43, 2, (g, f) => {
            A.Poly(g, A.Wood, 1.6f, 150, 110, 300, 110, 300, 120, 150, 120);
            A.Line(g, 2f, 160, 120, 160, 156);
            A.Line(g, 2f, 290, 120, 290, 156);
            A.Hatch(g, 4, 20, 150, 110, 300, 110, 300, 120, 150, 120);
            A.Poly(g, A.Stone, 1.3f, 200, 110, 204, 96, 226, 94, 232, 110);
            float arm = f == 0 ? -170 : -100;
            A.Peasant(g, 120, 156, 1.5f, -60, arm, false, A.Ochre);
            var hand = A.Hand(120 + 6 * 1.5f, 156 - 34 * 1.5f - 26 * 1.5f + 2 * 1.5f, arm, 1.5f);
            A.Pebble(g, hand.X + 4, hand.Y, 1f);
            if (f == 1) { A.Line(g, 1f, 222, 92, 230, 84); A.Dot(g, 236, 82, 1.2f); A.Dot(g, 214, 84, 1.2f); A.Line(g, 1f, 212, 92, 206, 86); }
        });

        d["work_3"] = Make(44, 1, (g, f) => {
            A.Poly(g, A.Stone, 1.4f, 30, 60, 62, 52, 70, 64, 62, 80, 30, 74);
            A.Hatch(g, 3, 30, 30, 60, 62, 52, 70, 64, 62, 80, 30, 74);
            A.Stick(g, 30, 110, 60, 0);
            for (int i = 0; i < 4; i++) A.Line(g, 1.2f, A.Straw, 36 + i * 6, 136, 44 + i * 6, 146);
            A.Line(g, 1.2f, 100, 60, 104, 64, 100, 68);
            A.Line(g, 1.2f, 100, 110, 104, 114, 100, 118);
            A.Line(g, 1.2f, 100, 140, 104, 144, 100, 148);
            A.Line(g, 1.6f, 120, 100, 160, 100);
            A.Line(g, 1.6f, 152, 92, 162, 100, 152, 108);
            A.Stick(g, 196, 140, 92, -78);
            A.Poly(g, A.Stone, 1.4f, 252, 52, 286, 40, 296, 56, 286, 74, 258, 70);
            A.Hatch(g, 3, 30, 252, 52, 286, 40, 296, 56, 286, 74, 258, 70);
            for (int i = 0; i < 4; i++) A.Line(g, 1.3f, A.Straw, 250 + i * 2, 74 + i * 3, 266 + i * 2, 66 + i * 3);
        });

        return d;
    }
}
