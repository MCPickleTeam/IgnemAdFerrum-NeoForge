import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class BowString {
    private static final int RATE = 44100;
    private static final double SECONDS = 2.1;
    private static final double HERTZ = 65;

    private BowString() {
    }

    private static double[] hum() {
        double[] sound = new double[(int) (SECONDS * RATE)];
        double[] turn = new double[40];
        java.util.Random random = new java.util.Random(7);
        double soft = 0;
        for (int i = 0; i < sound.length; i++) {
            double at = (double) i / RATE;
            double glide = 1 + 0.09 * Math.exp(-at * 22) + 0.004 * Math.sin(2 * Math.PI * 6.5 * at) * Math.exp(-at * 2);
            for (int k = 1; k <= 18; k++) {
                double tone = HERTZ * k * Math.sqrt(1 + 0.0007 * k * k) * glide;
                double loud = Math.sin(Math.PI * k * 0.19) / Math.pow(k, 0.85) * Math.exp(-at * (1.5 + 0.55 * k));
                turn[2 * k] += tone / RATE;
                turn[2 * k + 1] += (tone + 0.7) / RATE;
                sound[i] += loud * (Math.sin(2 * Math.PI * turn[2 * k]) + 0.45 * Math.sin(2 * Math.PI * turn[2 * k + 1]));
            }
            soft += 0.12 * (random.nextGaussian() - soft);
            sound[i] += 1.1 * Math.sin(2 * Math.PI * 98 * at) * Math.exp(-at * 20) + 0.9 * soft * Math.exp(-at * 90);
            sound[i] *= Math.min(1, at / 0.002) * Math.min(1, (SECONDS - at) / 0.25);
        }
        return sound;
    }

    private static double[] creak(int seed) {
        java.util.Random random = new java.util.Random(seed);
        double[] sound = new double[(int) (0.34 * RATE)];
        double[] hertz = {310 + 30 * seed, 640 + 45 * seed, 1180 + 70 * seed, 2150};
        double at = 0.004;
        double apart = 0.021 - 0.002 * seed;
        while (at < 0.27) {
            double loud = (0.5 + 0.5 * random.nextDouble()) * Math.sin(Math.PI * Math.min(1, at / 0.3));
            for (int i = (int) (at * RATE); i < sound.length; i++) {
                double since = (double) i / RATE - at;
                if (since > 0.05) {
                    break;
                }
                for (int k = 0; k < hertz.length; k++) {
                    sound[i] += loud / (1 + k) * Math.sin(2 * Math.PI * hertz[k] * since) * Math.exp(-since * (110 + 60 * k));
                }
            }
            at += apart * (0.75 + 0.5 * random.nextDouble());
            apart *= 0.95;
        }
        return sound;
    }

    private static double[] slip() {
        java.util.Random random = new java.util.Random(3);
        double[] sound = new double[(int) (0.55 * RATE)];
        double soft = 0;
        for (int i = 0; i < sound.length; i++) {
            double at = (double) i / RATE;
            double noise = random.nextGaussian();
            soft += 0.35 * (noise - soft);
            sound[i] = 0.9 * noise * Math.exp(-at * 140) + 1.3 * Math.sin(2 * Math.PI * 175 * at) * Math.exp(-at * 32)
                    + 0.7 * Math.sin(2 * Math.PI * 410 * at) * Math.exp(-at * 50)
                    + 0.5 * soft * Math.exp(-at * 9) * Math.pow(Math.max(0, Math.sin(2 * Math.PI * 21 * at)), 6);
            sound[i] *= Math.min(1, (0.55 - at) / 0.1);
        }
        return sound;
    }

    private static void write(Path folder, String name, double[] sound) throws IOException {
        double most = 0;
        for (double one : sound) {
            most = Math.max(most, Math.abs(one));
        }
        for (int i = 0; i < sound.length; i++) {
            sound[i] *= 0.85 / most;
        }
        Files.createDirectories(folder);
        Files.write(folder.resolve(name + ".ogg"), Ogg.encode(sound, RATE, 1));
    }

    public static void main(String[] args) throws IOException {
        Path folder = Path.of(args[0]).resolve("item");
        write(folder, "bow_strung", hum());
        for (int i = 1; i <= 3; i++) {
            write(folder, "bow_creak" + i, creak(i));
        }
        write(folder, "bow_slipped", slip());
    }
}
