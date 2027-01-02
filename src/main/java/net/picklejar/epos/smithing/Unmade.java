package net.picklejar.epos.smithing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.common.catalog.items.MetalCatalog;

public final class Unmade {
    public static final float BURN_HEAT = 550;
    public static final float BURN_TICKS = 600;

    private Unmade() {
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static ItemStack item(String id, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
    }

    public static boolean rusty(ItemStack stack) {
        var metal = MailWork.metalOf(stack);
        return metal != null && metal.rustedFrom != null;
    }

    private static String[] metalAndPiece(ItemStack stack) {
        var metal = MailWork.metalOf(stack);
        return metal == null ? null : new String[] {metal.rustedFrom != null ? metal.rustedFrom : metal.id, id(stack).substring(id(stack).indexOf(':') + 1 + metal.id.length() + 1)};
    }

    public static boolean isPlate(ItemStack stack) {
        String[] what = metalAndPiece(stack);
        return what != null && switch (what[1]) {
            case "gauntlets" -> true;
            default -> MetalCatalog.PLATE_PIECES.stream().anyMatch(part -> part.suffix().equals(what[1]));
        };
    }

    public static boolean isMail(ItemStack stack) {
        String[] what = metalAndPiece(stack);
        return what != null && what[1].startsWith("mail_") && !what[1].equals("mail_sheet") && !MetalCatalog.isFeet(what[1]);
    }

    public static boolean hasFittings(ItemStack stack) {
        if (!isPlate(stack) || !rusty(stack)) {
            return Upgrades.anyComesOff(stack);
        }
        return !Boolean.TRUE.equals(stack.get(Smithing.STRIPPED.get()));
    }

    public static ItemStack strip(ItemStack piece, Consumer<ItemStack> back, RandomSource random) {
        ItemStack result = piece.copy();
        if (!rusty(piece)) {
            Upgrades.comesOff(piece).forEach(back);
            Upgrades.takeOff(result);
            return result;
        }
        String[] what = metalAndPiece(piece);
        if (Boolean.TRUE.equals(piece.get(Smithing.CHAINED.get())) || random.nextFloat() < 0.5F) {
            var chains = BuiltInRegistries.ITEM.getOptional(Identifier.parse("epos:" + what[0] + "_chains"));
            back.accept(new ItemStack(chains.orElse(BuiltInRegistries.ITEM.getValue(Identifier.parse("epos:iron_chains")))));
        }
        result.remove(Smithing.LINING.get());
        result.remove(Smithing.CHAINED.get());
        result.set(Smithing.STRIPPED.get(), true);
        return result;
    }

    private static int sheets(String piece) {
        return switch (piece) {
            case "mail_hauberk" -> 4;
            case "mail_chausses" -> 2;
            default -> 1;
        };
    }

    private static float left(ItemStack stack) {
        return stack.isDamageableItem() ? 1 - (float) stack.getDamageValue() / stack.getMaxDamage() : 1;
    }

    private static int loss(float left, RandomSource random) {
        if (left < 0.1F) {
            return 10 + random.nextInt(6);
        }
        if (left <= 0.34F) {
            return 5 + random.nextInt(6);
        }
        if (left < 0.95F) {
            return 1 + random.nextInt(5);
        }
        return 1 + random.nextInt(2);
    }

    private static int quality(ItemStack stack) {
        return stack.has(Smithing.QUALITY.get()) ? Quality.of(stack) : rusty(stack) ? 15 : Quality.of(stack);
    }

    public static List<ItemStack> unpick(ItemStack garment, RandomSource random) {
        String[] what = metalAndPiece(garment);
        float left = left(garment);
        int count = Math.max(1, sheets(what[1]) - (left <= 0.34F ? 1 : 0));
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ItemStack sheet = item("epos:" + what[0] + "_mail_sheet", 1);
            Quality.set(sheet, Math.max(0, quality(garment) - loss(left, random)));
            out.add(sheet);
        }
        return out;
    }

    private static void add(List<ItemStack> out, String item, int count) {
        for (int i = 0; i < count; i++) {
            out.add(item(item, 1));
        }
    }

    public static boolean burnable(ItemStack stack) {
        return isPlate(stack);
    }

    public static List<ItemStack> burn(ItemStack piece, float heat, int ticks, long now, RandomSource random) {
        if (!burnable(piece) || heat < BURN_HEAT) {
            return null;
        }
        float done = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + ticks;
        if (done < BURN_TICKS) {
            piece.set(Smithing.WORK.get(), done);
            return null;
        }
        String[] what = metalAndPiece(piece);
        String metal = what[0];
        float left = left(piece);
        int base = quality(piece);
        List<ItemStack> out = new ArrayList<>();
        ArmorRecipes.Recipe recipe = ArmorRecipes.of(what[1]);
        if (recipe != null && recipe.salvage() > 0) {
            add(out, "epos:" + metal + "_plate", recipe.salvage());
        } else if (recipe != null) {
            add(out, "epos:" + metal + "_" + recipe.from(), recipe.count());
            for (MailWork.Need need : recipe.needs()) {
                if (need.item().startsWith("epos:")) {
                    add(out, need.item().replace(ArmorRecipes.METAL, metal), need.count());
                }
            }
            if (Boolean.TRUE.equals(piece.get(Smithing.BACK.get()))) {
                add(out, "epos:" + metal + "_backplate", 1);
            }
            if (piece.has(Smithing.BELLY.get()) || Visor.on(piece)) {
                add(out, "epos:" + metal + "_plate", 1);
            }
        }
        for (ItemStack part : out) {
            Quality.set(part, Math.max(0, base - loss(left, random)));
            Heat.set(part, heat, now);
        }
        if (Boolean.TRUE.equals(piece.get(Smithing.CHAINED.get()))) {
            var chains = BuiltInRegistries.ITEM.getOptional(Identifier.parse("epos:" + metal + "_chains"));
            chains.ifPresent(c -> out.add(new ItemStack(c)));
        }
        return out;
    }
}
