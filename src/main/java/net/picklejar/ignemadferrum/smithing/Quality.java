package net.picklejar.ignemadferrum.smithing;

import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * How well a piece was worked, 0 to 100 (50 if never worked), read as eight grades from Terrible to Legendary. Good
 * blows raise it, bad ones and burning lower it; at the end of a work the grade may rise or fall by the smith's skill
 * and luck ({@link #roll}). The grade sets the share of what the thing does (its life, speed, blow, protection).
 */
public final class Quality {
    public static final int DEFAULT = 50;
    /** The grades and where each begins. */
    private static final int[] FROM = {0, 10, 25, 40, 60, 75, 87, 96};
    private static final String[] NAMES = {"terrible", "poor", "crude", "common", "good", "fine", "masterwork", "legendary"};
    private static final int[] COLOURS = {0x8A3A30, 0xA0603A, 0x9A8A6A, 0xB0B0B0, 0x7AB06A, 0x5A9AD0, 0xB07AD0, 0xE0B040};
    /** What each grade makes of the thing's worth. */
    private static final float[] FACTOR = {0.6F, 0.75F, 0.88F, 1.0F, 1.12F, 1.25F, 1.4F, 1.6F};

    private Quality() {
    }

    public static int of(ItemStack stack) {
        Integer quality = stack.get(Smithing.QUALITY.get());
        return quality == null ? DEFAULT : quality;
    }

    public static void set(ItemStack stack, int quality) {
        stack.set(Smithing.QUALITY.get(), Math.clamp(quality, 0, 100));
    }

    public static void add(ItemStack stack, int amount) {
        set(stack, of(stack) + amount);
    }

    /** The grade (0 Terrible .. 7 Legendary) of a quality. */
    public static int grade(int quality) {
        int grade = 0;
        for (int i = 0; i < FROM.length; i++) {
            if (quality >= FROM[i]) {
                grade = i;
            }
        }
        return grade;
    }

    /** The share of its worth a thing of this quality has (0.6 for Terrible .. 1.6 for Legendary). */
    public static float factor(int quality) {
        return FACTOR[grade(quality)];
    }

    public static float factor(ItemStack stack) {
        return factor(of(stack));
    }

    /** The grade's name, coloured. */
    public static Component name(int quality) {
        int grade = grade(quality);
        return Component.translatable("smithing.iaf.quality." + NAMES[grade]).withColor(COLOURS[grade]);
    }

    /**
     * The end of a work: the grade may rise (a fine hand, a lucky blow) or fall (haste, a flaw in the metal). A skilled
     * smith (skill 0..1) rises more often and falls seldom; the higher the grade already, the harder to rise.
     */
    public static void roll(ItemStack stack, float skill, RandomSource random) {
        int quality = of(stack);
        int grade = grade(quality);
        float rise = (0.06F + 0.22F * skill) * (1.0F - grade / 9.0F);
        float fall = Math.max(0.02F, 0.2F - 0.18F * skill);
        float r = random.nextFloat();
        if (r < rise && grade < FROM.length - 1) {
            set(stack, FROM[grade + 1] + random.nextInt(3));
        } else if (r > 1 - fall && grade > 0) {
            set(stack, FROM[grade] - 1 - random.nextInt(3));
        }
    }
}
