import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

public class Grindstone {
    static final int[] STONE = {0x6F675A, 0x80776A, 0x8F8677, 0x9D9484, 0xAAA191, 0xB8AF9F};
    static final int[] WATER = {0x2F4650, 0x38525C, 0x436069, 0x587781};
    static final int[] CLOTH = {0x75613F, 0x8D7850, 0xA48E63, 0xB9A477};
    static final int[] IRON = {0x2B2D31, 0x3A3D42, 0x4B4F55, 0x62676D, 0x7C8187};

    interface Ink {
        int at(int x, int y);
    }

    static void save(String name, int size, Ink ink) throws Exception {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int color = ink.at(x, y);
                image.setRGB(x, y, color < 0 ? 0 : 0xFF000000 | color);
            }
        }
        ImageIO.write(image, "png", new File("src/main/resources/assets/epos/textures/block/" + name + ".png"));
    }

    static int noise(int x, int y, int seed) {
        return new Random(x * 7919L + y * 104729L + seed * 31L).nextInt(100);
    }

    public static void main(String[] args) throws Exception {
        save("grindstone_side", 32, (x, y) -> {
            double dx = x - 15.5, dy = y - 15.5, far = Math.hypot(dx, dy) / 16;
            double turn = Math.toRadians(22.5), angle = Math.atan2(dy, dx);
            double flat = far * Math.cos(angle - Math.round(angle / turn) * turn);
            if (flat > 1) {
                return -1;
            }
            int tone = 3;
            tone += noise(x / 2, y / 2, 1) < 22 ? -1 : noise(x / 2, y / 2, 2) < 16 ? 1 : 0;
            if (flat > 0.9) {
                tone = 5;
            } else if (Math.abs(far - 0.66) < 0.035 || Math.abs(far - 0.4) < 0.03) {
                tone -= 1;
            } else if (far < 0.24) {
                tone = 1;
            }
            tone += dy > 9 ? -1 : 0;
            return STONE[Math.clamp(tone, 0, 5)];
        });
        save("grindstone_rim", 32, (x, y) -> {
            int across = x % 8;
            int tone = across == 0 || across == 7 ? 2 : across == 1 || across == 6 ? 3 : 4;
            tone += noise(x, y / 2, 3) < 18 ? -1 : noise(x, y, 4) < 10 ? 1 : 0;
            return STONE[Math.clamp(tone, 0, 5)];
        });
        save("grindstone_water", 16, (x, y) -> WATER[noise(x / 3, y, 5) < 12 ? 3 : noise(x / 4, y, 6) < 40 ? 2 : noise(x, y, 7) < 15 ? 0 : 1]);
        save("grindstone_iron", 16, (x, y) -> IRON[noise(x, y, 8) < 15 ? 1 : noise(x, y, 9) < 15 ? 3 : 2]);
        save("armour_stand_cloth", 16, (x, y) -> CLOTH[Math.clamp((x + y) % 2 + 1 + (noise(x / 2, y / 2, 10) < 20 ? 1 : 0) - (y % 8 == 7 ? 1 : 0), 0, 3)]);
    }
}
