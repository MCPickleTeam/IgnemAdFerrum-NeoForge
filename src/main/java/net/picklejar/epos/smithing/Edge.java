package net.picklejar.epos.smithing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.combat.DamageProfile;
import net.picklejar.epos.combat.WeaponWear;

public final class Edge {
    private static final float STEP = 0.1F;
    private static final float BROKEN = 0.999F;

    public static final int PLACES = 8;

    private Edge() {
    }

    public static List<Float> places(ItemStack stack) {
        List<Float> own = stack.get(Smithing.EDGE_PLACES.get());
        return own != null && own.size() == PLACES ? own : Collections.nCopies(PLACES, of(stack));
    }

    static float bite(float speed) {
        return Math.clamp((speed - GrindstoneBlockEntity.SLOW) / (GrindstoneBlockEntity.BEST - GrindstoneBlockEntity.SLOW), 0, 1);
    }

    static int place(float along) {
        return Math.clamp((int) (along * PLACES), 0, PLACES - 1);
    }

    static List<Float> changed(List<Float> places, int at, float by) {
        List<Float> next = new ArrayList<>(places);
        for (int i = 0; i < next.size(); i++) {
            if (at < 0 || at == i) {
                float value = Math.clamp(next.get(i) + by, 0, 1);
                next.set(i, value > 0.995F ? 1 : value);
            }
        }
        return List.copyOf(next);
    }

    static float mean(List<Float> places) {
        float sum = 0;
        for (float place : places) {
            sum += place;
        }
        return sum / places.size();
    }

    static boolean grind(ItemStack stack, float along, float by) {
        List<Float> places = places(stack);
        int at = place(along);
        if (places.get(at) >= 1) {
            return false;
        }
        List<Float> next = changed(places, at, by);
        raise(stack, mean(next));
        if (new HashSet<>(next).size() > 1) {
            stack.set(Smithing.EDGE_PLACES.get(), next);
        }
        return true;
    }


    public static boolean has(ItemStack stack) {
        String kind = ModularTools.headKind(stack);
        return kind != null && HeadKinds.of(kind).edge() && Metals.of(WeaponWear.metalPart(stack)) != null;
    }

    public static float of(ItemStack stack) {
        return stack.getOrDefault(Smithing.EDGE.get(), 1.0F);
    }

    public static boolean broken(ItemStack stack) {
        return stack.getOrDefault(Smithing.WEAR.get(), 0.0F) >= BROKEN;
    }

    static void set(ItemStack stack, float edge) {
        stack.remove(Smithing.EDGE_PLACES.get());
        if (edge >= 1) {
            stack.remove(Smithing.EDGE.get());
        } else {
            stack.set(Smithing.EDGE.get(), Math.max(0, edge));
        }
    }

    static void dull(ItemStack stack, int points) {
        if (points > 0 && has(stack)) {
            List<Float> next = changed(places(stack), -1, -points / worth(stack.getMaxDamage()));
            set(stack, mean(next));
            if (new HashSet<>(next).size() > 1) {
                stack.set(Smithing.EDGE_PLACES.get(), next);
            }
        }
    }

    static float worth(int lasts) {
        return Math.max(1, (float) (lasts * WeaponWear.honed()));
    }

    static float dulled(float edge, int points, float worth) {
        return Math.max(0, edge - points / worth);
    }

    static int back(float from, float to, float worth) {
        return Math.round((1 - from) * worth) - Math.round((1 - to) * worth);
    }

    static void hone(ItemStack stack) {
        float from = of(stack);
        raise(stack, from + STEP > 0.995F ? 1 : from + STEP);
    }

    private static void raise(ItemStack stack, float to) {
        float from = of(stack);
        if (stack.isDamageableItem()) {
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - back(from, to, worth(stack.getMaxDamage()))));
        } else if (stack.has(Smithing.WEAR.get())) {
            float left = (float) (stack.get(Smithing.WEAR.get()) - (to - from) * WeaponWear.honed());
            if (left <= 0.001F) {
                stack.remove(Smithing.WEAR.get());
            } else {
                stack.set(Smithing.WEAR.get(), left);
            }
        }
        set(stack, to);
    }

    public static double keen(ItemStack stack) {
        return stack.has(Smithing.EDGE.get()) && has(stack) ? WeaponWear.keen(of(stack)) : 1;
    }

    public static double bites(ItemStack stack, DamageProfile panel) {
        double keen = keen(stack);
        return keen >= 1 || panel.total() <= 0 ? 1 : 1 - (1 - keen) * (panel.thrust() + panel.slash()) / panel.total();
    }
}
