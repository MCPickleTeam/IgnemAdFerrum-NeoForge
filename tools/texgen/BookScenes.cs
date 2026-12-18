using System;
using System.Collections.Generic;
using System.Drawing;

public static class BookScenes {
    const int G = BookArt.GROUND;
    static readonly Color GrassTint = Color.FromArgb(124, 189, 107);
    static readonly Color LeafTint = Color.FromArgb(119, 171, 47);

    static Bitmap Make(int frames, Action<BookArt, int> paint) {
        var list = new List<Bitmap>();
        for (int f = 0; f < frames; f++) {
            var s = new BookArt();
            paint(s, f);
            list.Add(s.Render());
        }
        return BookArt.Strip(list.ToArray());
    }

    static void Tree(BookArt s, int x, int trunk) {
        s.Blocks("mc:block/oak_log", x, G - 16 * trunk, 1, trunk);
        var leaves = BookArt.Tint(BookArt.Tex("mc:block/oak_leaves"), LeafTint);
        int g = s.NewId();
        for (int r = 0; r < 2; r++) for (int i = -1; i <= 1; i++) {
            if (r == 0 && i != 0) continue;
            s.Put(leaves, x + i * 16, G - 16 * trunk - 16 * (2 - r) + 8, 1, 0, 0, 0, g);
        }
    }

    static void Grass(BookArt s, int x, bool tall = false) {
        if (tall) {
            int g = s.NewId();
            s.Put(BookArt.Tint(BookArt.Tex("mc:block/tall_grass_bottom"), GrassTint), x, G - 16, 1, 0, 0, 0, g);
            s.Put(BookArt.Tint(BookArt.Tex("mc:block/tall_grass_top"), GrassTint), x, G - 32, 1, 0, 0, 0, g);
        } else {
            s.Put(BookArt.Tint(BookArt.Tex("mc:block/short_grass"), GrassTint), x, G - 16);
        }
    }

    static void Bench(BookArt s, int x) {
        int g = s.NewId();
        var log = BookArt.Tex("mc:block/oak_log");
        s.Put(BookArt.Crop(log, 0, 0, 3, 12), x + 2, G - 12, 1, 0, 0, 0, g);
        s.Put(BookArt.Crop(log, 0, 0, 3, 12), x + 27, G - 12, 1, 0, 0, 0, g);
        var planks = BookArt.Tex("mc:block/oak_planks");
        s.Put(BookArt.Crop(planks, 0, 2, 16, 4), x, G - 16, 1, 0, 0, 0, g);
        s.Put(BookArt.Crop(planks, 0, 2, 16, 4), x + 16, G - 16, 1, 0, 0, 0, g);
    }

    static void Rack(BookArt s, int x, int y, string fibre) {
        s.Blocks("mc:block/stone_bricks", x - 8, y - 8, 4, 2);
        int g = s.NewId();
        var board = BookArt.Tex("mc:block/oak_planks");
        s.Put(BookArt.Crop(board, 0, 3, 16, 3), x, y + 6, 1, 0, 0, 0, g);
        s.Put(BookArt.Crop(board, 0, 3, 16, 3), x + 16, y + 6, 1, 0, 0, 0, g);
        s.Put(BookArt.Crop(board, 0, 3, 16, 3), x + 32, y + 6, 1, 0, 0, 0, g);
        for (int i = 0; i < 3; i++) s.Item(fibre, x + 8 + i * 16, y + 16);
    }

    public static Dictionary<string, Bitmap> All() {
        var d = new Dictionary<string, Bitmap>();
        var book = "iaf:item/commoner_survival";

        d["intro_0"] = Make(2, (s, f) => {
            Tree(s, 24, 2);
            s.Ground();
            Grass(s, 112);
            Grass(s, 140, true);
            var hand = s.Figure(60, G, f == 0 ? 60 : 66, 50);
            s.Item(book, hand.X + 3, hand.Y - 3, 0.75f, f == 0 ? 0 : -8);
        });

        d["intro_1"] = Make(2, (s, f) => {
            s.Blocks("mc:block/grass_block_side", 0, G, 3);
            s.Blocks("mc:block/dirt_path_side", 48, G, 4);
            s.Blocks("mc:block/grass_block_side", 112, G, 3);
            s.Item("mc:item/oak_sign", 128, G - 12, 1.5f);
            Grass(s, 16, true);
            float step = f == 0 ? 25 : -25;
            var hand = s.Figure(72 + f * 3, G, -step, step, step, -step);
            s.Item("mc:item/stick", hand.X + 2, hand.Y - 6, 1, -30);
        });

        d["life_0"] = Make(1, (s, f) => {
            s.Blocks("mc:block/grass_block_side", 84, G - 16, 5, 1);
            s.Blocks("mc:block/grass_block_side", 100, G - 24, 3, 1, 0.5f);
            s.Blocks("mc:block/stone_bricks", 100, G - 48, 3, 3, 0.5f);
            s.Blocks("mc:block/stone_bricks", 112, G - 64, 1, 2, 0.5f);
            for (int i = 0; i < 3; i++) s.Blocks("mc:block/stone_bricks", 100 + i * 10, G - 52, 1, 1, 0.25f);
            s.Blocks("mc:block/red_wool", 117, G - 70, 1, 1, 0.375f);
            s.Ground();
            Grass(s, 4);
            var hand = s.Figure(40, G, 10, -10);
            s.Item("iaf:item/plant_fiber", hand.X + 1, hand.Y, 0.75f);
        });

        d["life_1"] = Make(2, (s, f) => {
            s.Ground();
            s.Blocks("mc:block/cobblestone", 88, G - 16, 1);
            float arm = f == 0 ? 160 : 80;
            var hand = s.Figure(64, G, arm, 30, 0, 0, 25);
            s.Item("mc:item/flint", hand.X + 2, hand.Y, 0.75f, f == 0 ? 0 : 60);
            if (f == 1) { s.Ink1(106, G - 18); s.Ink1(108, G - 20); s.Ink1(104, G - 21); s.Ink1(110, G - 16); }
            s.Item("mc:item/stick", 130, G - 3, 1, 45);
            s.Item("mc:item/stick", 136, G - 5, 1, 40);
            Grass(s, 8, true);
        });

        d["life_2"] = Make(3, (s, f) => {
            s.Night = true;
            s.Ground();
            s.Put(BookArt.Glow(BookArt.Tex("mc:environment/celestial/moon/full_moon")), 126, 8, 0.5f);
            foreach (var p in new[] { new Point(20, 10), new Point(46, 20), new Point(70, 8), new Point(96, 16), new Point(110, 6) }) s.Ink1(p.X, p.Y);
            s.Item("mc:item/campfire", 92, G - 8, 1);
            s.Item("mc:particle/flame", 92 + f, G - 12 - f * 2, 1f);
            s.Item("mc:particle/big_smoke_" + (f * 3), 94 - f, G - 30 - f * 4, 0.4f);
            s.Figure(56, G, 50, 40, 0, 0, 0, true);
            Tree(s, 128, 1);
        });

        d["gather_0"] = Make(2, (s, f) => {
            s.Ground();
            Grass(s, 8);
            float arm = f == 0 ? 20 : 150;
            var hand = s.Figure(48, G, arm, 10, 0, 0, f == 0 ? 35 : 5);
            if (f == 0) s.Pebble(hand.X, G); else s.Pebble(hand.X - 2, hand.Y + 2);
            s.Pebble(84, G);
            s.Pebble(102, G, "mc:block/stone");
            s.Item("mc:item/flint", 120, G - 4, 0.75f);
            s.Item("mc:item/stick", 142, G - 3, 1, 45);
        });

        d["gather_1"] = Make(2, (s, f) => {
            s.Ground();
            Grass(s, 96, true);
            Grass(s, 128, true);
            if (f == 0) Grass(s, 80, true);
            var hand = s.Figure(52, G, f == 0 ? 80 : 20, 0, 0, 0, 10);
            if (f == 1) s.Item("iaf:item/plant_fiber", 86, G - 6, 0.6f);
        });

        d["gather_2"] = Make(2, (s, f) => {
            s.Ground();
            int g = s.NewId();
            var bush = BookArt.Tex(f == 0 ? "mc:block/sweet_berry_bush_stage3" : "mc:block/sweet_berry_bush_stage2");
            s.Put(bush, 84, G - 16, 1, 0, 0, 0, g);
            s.Put(BookArt.Tex("mc:block/sweet_berry_bush_stage3"), 112, G - 16);
            var hand = s.Figure(56, G, f == 0 ? 80 : 40, 0);
            if (f == 1) s.Item("mc:item/sweet_berries", hand.X + 2, hand.Y, 0.75f);
            Grass(s, 140);
        });

        d["gather_3"] = Make(1, (s, f) => {
            s.Ground();
            var hand = s.Figure(36, G, 70, 20);
            s.Item("mc:item/stick", hand.X + 4, hand.Y - 2, 0.75f);
            int x = 70;
            foreach (var item in new[] { "mc:item/stick", "mc:item/flint", "iaf:item/plant_fiber" }) {
                s.Item(item, x + 8, G - 24, 1);
                x += 26;
            }
            s.Pebble(150, G - 24);
            Grass(s, 136, true);
        });

        d["work_0"] = Make(3, (s, f) => {
            s.Ground();
            s.Put(BookArt.Glow(BookArt.Tex("mc:environment/celestial/sun")), 126, 8, 0.5f);
            Rack(s, 40, 16, f == 0 ? "iaf:item/plant_fiber" : f == 1 ? "iaf:item/plant_fiber" : "iaf:item/dried_fiber");
            if (f == 1) s.Item("iaf:item/dried_fiber", 80, 32);
        });

        d["work_1"] = Make(2, (s, f) => {
            s.Ground();
            var hand = s.Figure(64, G, 70, 60);
            s.Item(f == 0 ? "iaf:item/dried_fiber" : "iaf:item/fiber_twine", hand.X + 4, hand.Y - 2, 0.9f);
            Grass(s, 16, true);
            Grass(s, 124);
        });

        d["work_2"] = Make(2, (s, f) => {
            s.Ground();
            Bench(s, 80);
            var hand = s.Figure(56, G, f == 0 ? 150 : 95, 40, 0, 0, 10);
            s.Item("mc:item/flint", hand.X + 2, hand.Y, 0.6f);
            s.Item(f == 0 ? "mc:item/flint" : "iaf:item/flint_axe_head", 100, G - 22, 0.75f);
            if (f == 1) { s.Ink1(96, G - 31); s.Ink1(104, G - 32); s.Ink1(100, G - 34); }
        });

        d["work_3"] = Make(1, (s, f) => {
            s.Ground();
            s.Item("iaf:item/flint_axe_head", 20, 34);
            s.Plus(38, 34);
            s.Item("iaf:item/tool_handle", 56, 34);
            s.Plus(74, 34);
            s.Item("iaf:item/fiber_twine", 92, 34);
            s.Arrow(106, 34);
            s.Item(BookArt.Layer(BookArt.Tex("iaf:item/tool_handle"), BookArt.Tex("iaf:item/flint_axe_head")), 134, 34, 1.25f);
        });

        d["stamina_0"] = Make(2, (s, f) => {
            s.Ground();
            Grass(s, 136, true);
            float step = f == 0 ? 45 : -35;
            s.Figure(60 + f * 4, G, -step, step, step, -step, 18);
            for (int i = 0; i < 3; i++) s.Ink1(52 - i * 3 + f, 34 + i * 2);
            Tree(s, 8, 1);
        });

        d["stamina_1"] = Make(2, (s, f) => {
            s.Ground();
            Tree(s, 32, 2);
            s.Figure(52, G, 60, 50, 0, 0, f == 0 ? -10 : -14, true);
            Grass(s, 110);
            Grass(s, 132, true);
            if (f == 1) { s.Ink1(70, 24); s.Ink1(73, 22); s.Ink1(76, 24); }
        });

        d["skills_0"] = Make(2, (s, f) => {
            s.Ground();
            float arm = f == 0 ? 60 : 170;
            var hand = s.Figure(64, G, arm, arm, 0, 0, f == 0 ? 20 : 0);
            s.Blocks("mc:block/oak_log", (int)hand.X - 6, (int)hand.Y - (f == 0 ? 0 : 12), 1, 1, 0.75f);
            s.Blocks("mc:block/oak_log", 100, G - 12, 2, 1, 0.75f);
            Grass(s, 16, true);
        });

        d["skills_1"] = Make(2, (s, f) => {
            s.Ground();
            Bench(s, 84);
            var hand = s.Figure(60, G, f == 0 ? 140 : 90, 40, 0, 0, 10);
            s.Item("mc:item/flint", hand.X + 2, hand.Y, 0.6f);
            s.Item(f == 0 ? "mc:item/flint" : "iaf:item/flint_axe_head", 104, G - 22, 0.75f);
            for (int i = 0; i <= f; i++) s.Plus(124 + i * 8, 20 - i * 4);
        });

        d["time_0"] = Make(4, (s, f) => {
            s.Ground();
            s.Blocks("mc:block/barrel_side", 88, G - 16, 1);
            s.Figure(62, G, 80, 20);
            int cx = 96, cy = 30, r = 7;
            for (int a = 0; a < 360; a += 10) {
                double rad = (a - 90) * Math.PI / 180;
                int x = cx + (int)Math.Round(Math.Cos(rad) * r), y = cy + (int)Math.Round(Math.Sin(rad) * r);
                if (a < (f + 1) * 90) s.Ink1(x, y);
                else if (a % 30 == 0) s.Ink1(x, y);
            }
            if (f == 3) s.Blocks("mc:block/barrel_top", 88, G - 20, 1, 1, 1);
        });

        d["time_1"] = Make(2, (s, f) => {
            s.Ground();
            s.Blocks("mc:block/oak_log", 92, G - 16, 1);
            var hand = s.Figure(66, G, f == 0 ? 150 : 60, 30, 0, 0, 12);
            s.Item("mc:item/stone_axe", hand.X + 2, hand.Y - 2, 0.8f, f == 0 ? -30 : 40);
            if (f == 1) { s.Ink1(110, G - 18); s.Ink1(112, G - 22); s.Ink1(108, G - 24); }
            Tree(s, 128, 1);
        });

        d["forestry_0"] = Make(2, (s, f) => {
            s.Ground();
            Tree(s, 96, 3);
            var hand = s.Figure(68, G, f == 0 ? 160 : 70, 30, 0, 0, f == 0 ? -6 : 14);
            s.Item("mc:item/stone_axe", hand.X + 2, hand.Y - 2, 0.8f, f == 0 ? -40 : 30);
            if (f == 1) { s.Ink1(92, G - 26); s.Ink1(90, G - 30); s.Ink1(94, G - 32); }
            s.Blocks("mc:block/oak_log", 128, G - 12, 1, 1, 0.75f);
            Grass(s, 20, true);
        });

        d["forestry_1"] = Make(2, (s, f) => {
            s.Ground();
            Tree(s, 92, 3);
            s.Figure(70 + f * 2, G, f == 0 ? 90 : 75, 20, 0, 0, f == 0 ? 12 : 4);
            if (f == 0) { s.Ink1(88, G - 24); s.Ink1(86, G - 22); s.Ink1(89, G - 20); }
            for (int i = 0; i < 3; i++) s.Ink1(50, 22 + i);
            s.Ink1(50, 27);
            s.Ink1(130, 20); s.Ink1(131, 18); s.Ink1(133, 18); s.Ink1(134, 20); s.Ink1(133, 22); s.Ink1(132, 23); s.Ink1(132, 26);
            Grass(s, 24);
        });

        d["clothes_0"] = Make(1, (s, f) => {
            s.Ground();
            s.Wear = BookArt.Skin("linen_trousers", "linen_shirt", "straw_sandals");
            s.Figure(24, G, 10, -10);
            s.Arrow(40, 40);
            s.Wear = BookArt.Skin("linen_trousers", "linen_shirt", "straw_sandals", "gambeson", "padded_coif");
            s.Figure(72, G, 10, -10);
            s.Arrow(88, 40);
            s.Wear = BookArt.Skin("linen_trousers", "linen_shirt", "straw_sandals", "gambeson", "padded_coif", "iron_mail_hauberk", "iron_mail_coif");
            s.Figure(120, G, 10, -10);
        });

        d["clothes_1"] = Make(1, (s, f) => {
            s.Ground();
            s.Item("iaf:item/felt_hat", 24, 22);
            s.Item("iaf:item/linen_shirt", 56, 22);
            s.Item("iaf:item/gambeson", 88, 22);
            s.Item("iaf:item/leather_gloves", 24, 48);
            s.Item("iaf:item/iron_mail_hauberk", 56, 48);
            s.Item("iaf:item/leather_shoes", 88, 48);
            s.Wear = BookArt.Skin("linen_trousers", "linen_shirt", "leather_shoes", "gambeson", "felt_hat");
            s.Figure(128, G, 10, -10);
        });

        d["clothes_2"] = Make(3, (s, f) => {
            s.Ground();
            s.Wear = BookArt.Skin("linen_trousers", "linen_shirt", "straw_sandals", "gambeson", "padded_coif", "iron_mail_hauberk");
            s.Figure(104, G, 10, -10);
            string[] w = { "mc:item/iron_sword", "mc:item/iron_spear", "mc:item/mace" };
            float[] ang = { -45, 0, -60 };
            s.Item(w[f], 56, 34, 1.25f, ang[f]);
            s.Arrow(76, 34);
        });

        d["clothes_3"] = Make(2, (s, f) => {
            s.Ground();
            s.Item("iaf:item/linen_shirt", 52, 32, 1.5f);
            s.Arrow(72, 32);
            s.Item("iaf:item/linen_shirt", 104, 32, 1.5f, f == 0 ? 0 : 8);
            if (f == 1) { s.Ink1(100, 28); s.Ink1(101, 29); s.Ink1(102, 30); s.Ink1(107, 35); s.Ink1(108, 36); s.Ink1(106, 26); }
        });

        d["place_0"] = Make(2, (s, f) => {
            s.Ground();
            s.Blocks("mc:block/stone_bricks", 0, G - 32, 3, 2);
            Rack(s, 6, 16, "iaf:item/dried_fiber");
            Bench(s, 64);
            s.Item("iaf:item/flint_axe_head", 80, G - 22, 0.75f);
            s.Item("mc:item/campfire", 128, G - 8, 1);
            s.Item("mc:particle/flame", 128 + f, G - 12 - f * 2, 1f);
        });

        d["place_1"] = Make(2, (s, f) => {
            s.Ground();
            Bench(s, 80);
            var hand = s.Figure(56, G, f == 0 ? 120 : 75, 40, 0, 0, 10);
            if (f == 0) { s.Item("iaf:item/flint_axe_head", 92, G - 22, 0.75f); s.Item("iaf:item/tool_handle", 104, G - 22, 0.75f); }
            else s.Item(BookArt.Layer(BookArt.Tex("iaf:item/tool_handle"), BookArt.Tex("iaf:item/flint_axe_head")), 98, G - 24, 1);
        });

        d["place_2"] = Make(2, (s, f) => {
            s.Ground();
            int g = s.NewId();
            s.Put(BookArt.Tex("mc:block/bricks"), 16, G - 16, 1, 0, 0, 0, g);
            s.Put(BookArt.Crop(BookArt.Tex("mc:block/deepslate_bricks"), 0, 0, 16, 3), 16, G - 19, 1, 0, 0, 0, g);
            s.Put(BookArt.Crop(BookArt.Tex("iaf:block/forge_coals_2"), 0, 0, 12, 3), 18, G - 22);
            s.Item("mc:particle/flame", 24 + f, G - 26 - f * 2, 1f);
            int b = s.NewId();
            var wood = BookArt.Tex("mc:block/dark_oak_planks");
            s.Put(BookArt.Crop(wood, 0, 0, 12, 2), 0, G - (f == 0 ? 14 : 10), 1, 0, 0, 0, b);
            s.Put(BookArt.Crop(BookArt.Tex("iaf:block/bellows_leather"), 0, 0, 10, f == 0 ? 10 : 6), 1, G - (f == 0 ? 12 : 8), 1, 0, 0, 0, b);
            s.Put(BookArt.Crop(wood, 0, 0, 12, 2), 0, G - 2, 1, 0, 0, 0, b);
            int a = s.NewId();
            var anvil = BookArt.Tex("mc:block/anvil");
            s.Put(BookArt.Crop(anvil, 0, 0, 16, 5), 96, G - 13, 1, 0, 0, 0, a);
            s.Put(BookArt.Crop(anvil, 0, 6, 8, 4), 100, G - 8, 1, 0, 0, 0, a);
            s.Put(BookArt.Crop(anvil, 0, 10, 12, 4), 98, G - 4, 1, 0, 0, 0, a);
            s.Wear = BookArt.Skin("linen_trousers", "linen_shirt", "leather_shoes", "aketon");
            var hand = s.Figure(76, G, f == 0 ? 160 : 70, 50, 0, 0, 8);
            s.Item("iaf:item/flint_hammer_head", hand.X + 2, hand.Y - 2, 0.75f, f == 0 ? -20 : 60);
            if (f == 1) { s.Ink1(108, G - 18); s.Ink1(112, G - 20); s.Ink1(104, G - 21); }
        });

        d["place_3"] = Make(2, (s, f) => {
            s.Blocks("mc:block/grass_block_side", 0, G, 4);
            s.Blocks("mc:block/dirt_path_side", 64, G, 6);
            s.Blocks("mc:block/stone_bricks", 116, G - 32, 3, 2, 0.5f);
            s.Blocks("mc:block/bricks", 124, G - 44, 1, 2, 0.5f);
            s.Item("mc:particle/big_smoke_" + (f * 3), 130, G - 52 - f * 3, 0.5f);
            s.Blocks("mc:block/oak_planks", 140, G - 32, 2, 2, 0.5f);
            Tree(s, 8, 1);
            float step = f == 0 ? 25 : -25;
            var hand = s.Figure(56 + f * 3, G, -step, step, step, -step);
            s.Item("mc:item/stick", hand.X + 2, hand.Y - 6, 1, -30);
        });

        d["gather_4"] = Make(2, (s, f) => {
            s.Ground();
            Grass(s, 12, true);
            s.Put(BookArt.Tex("mc:block/tall_dry_grass"), 96, G - 16);
            s.Put(BookArt.Tex("mc:block/short_dry_grass"), 120, G - 16);
            if (f == 0) s.Put(BookArt.Tex("mc:block/short_dry_grass"), 80, G - 16);
            var hand = s.Figure(56, G, f == 0 ? 95 : 140, 20, 0, 0, f == 0 ? 25 : 10);
            if (f == 1) s.Item("iaf:item/dried_fiber", hand.X + 2, hand.Y - 2, 0.75f);
        });

        d["fire_0"] = Make(2, (s, f) => {
            s.Ground();
            Tree(s, 136, 2);
            for (int i = 0; i < 4; i++) s.Item("mc:item/stick", 84 + i * 3, G - 5, 1, 30 + i * 35);
            var hand = s.Figure(56, G, f == 0 ? 120 : 150, 30, 0, 0, 30);
            s.Item("mc:item/stick", hand.X + 2, hand.Y - 2, 0.75f, 40);
        });

        d["fire_1"] = Make(3, (s, f) => {
            s.Ground();
            for (int i = 0; i < 4; i++) s.Item("mc:item/stick", 84 + i * 3, G - 5, 1, 30 + i * 35);
            var hand = s.Figure(60, G, 130 + f * 8, 120 - f * 8, 0, 0, 30);
            s.Item("iaf:item/fire_drill", 88, G - 16, 1, f * 20 - 20);
            if (f > 0) s.Item("mc:particle/big_smoke_" + (f * 2), 92 + f, G - 26 - f * 4, 0.35f);
        });

        d["fire_2"] = Make(3, (s, f) => {
            s.Ground();
            for (int i = 0; i < 4; i++) s.Item("mc:item/stick", 92 + i * 3, G - 5, 1, 30 + i * 35);
            s.Item("mc:particle/flame", 96 + (f == 1 ? 1 : 0), G - 12 - f, 1.2f);
            s.Item(f == 2 ? "mc:item/cooked_beef" : "mc:item/beef", 98, G - 18, 0.6f);
            s.Item("mc:particle/big_smoke_" + (f * 3), 100 - f, G - 34 - f * 4, 0.4f);
            s.Figure(60, G, 60, 40, 0, 0, 0, true);
        });

        d["roads_0"] = Make(2, (s, f) => {
            s.Blocks("mc:block/grass_block_side", 0, G, 3);
            s.Blocks("mc:block/dirt_path_side", 48, G, 4);
            s.Blocks("mc:block/grass_block_side", 112, G, 3);
            Tree(s, 136, 2);
            var hand = s.Figure(64, G, f == 0 ? 70 : 85, 60);
            s.Item("mc:item/filled_map", hand.X + 2, hand.Y - 6, 1);
        });

        d["carrying_0"] = Make(2, (s, f) => {
            s.Ground();
            Grass(s, 12, true);
            float step = f == 0 ? 25 : -25;
            s.Figure(72 + f * 3, G, -step, step, step, -step);
            s.Item("iaf:item/straw_pouch", 81 + f * 3, G - 12, 0.4f);
            s.Item("iaf:item/straw_cloth", 120, G - 8, 0.75f);
            s.Item("iaf:item/straw_cloth", 128, G - 6, 0.75f, 20);
        });

        d["clothes_4"] = Make(1, (s, f) => {
            s.Item("iaf:item/straw_sandals", 32, 32, 1.5f);
            s.Plus(64, 40);
            s.Item("iaf:item/straw_cloth", 80, 32, 1.5f);
            s.Arrow(110, 40);
            s.Item("iaf:item/straw_sandals", 132, 32, 1.5f);
        });


        return d;
    }
}
