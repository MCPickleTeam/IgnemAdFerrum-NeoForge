package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

public final class Salvage {
    public static final float BURN_HEAT = 550;
    public static final float BURN_TICKS = 600;

    private Salvage() {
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
        return metal == null ? null : new String[] {metal.rustedFrom != null ? metal.rustedFrom : metal.id, id(stack).substring(4 + metal.id.length() + 1)};
    }

    public static boolean isPlate(ItemStack stack) {
        String[] what = metalAndPiece(stack);
        return what != null && switch (what[1]) {
            case "helmet", "cuirass", "vambraces", "greaves", "gauntlets" -> true;
            default -> false;
        };
    }

    public static boolean isMail(ItemStack stack) {
        String[] what = metalAndPiece(stack);
        return what != null && what[1].startsWith("mail_") && !what[1].equals("mail_sheet");
    }

    public static boolean hasFittings(ItemStack stack) {
        if (!isPlate(stack) || Boolean.TRUE.equals(stack.get(Smithing.STRIPPED.get()))) {
            return false;
        }
        return rusty(stack) || stack.has(Smithing.LINING.get()) || Boolean.TRUE.equals(stack.get(Smithing.CHAINED.get()));
    }

    public static ItemStack strip(ItemStack piece, Consumer<ItemStack> back, RandomSource random) {
        ItemStack result = piece.copy();
        String metal = metalAndPiece(piece)[0];
        if (Boolean.TRUE.equals(piece.get(Smithing.CHAINED.get())) || rusty(piece) && random.nextFloat() < 0.5F) {
            var chains = BuiltInRegistries.ITEM.getOptional(Identifier.parse("iaf:" + metal + "_chains"));
            back.accept(new ItemStack(chains.orElse(BuiltInRegistries.ITEM.getValue(Identifier.parse("iaf:iron_chains")))));
        }
        if (piece.has(Smithing.LINING.get()) && !rusty(piece)) {
            back.accept(item("minecraft:white_wool", 1));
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
            ItemStack sheet = item("iaf:" + what[0] + "_mail_sheet", 1);
            Quality.set(sheet, Math.max(0, quality(garment) - loss(left, random)));
            out.add(sheet);
        }
        return out;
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
        String construction = piece.get(Smithing.CONSTRUCTION.get());
        if ("riveted".equals(construction) || "moremian".equals(construction)) {
            for (int i = 0; i < 4; i++) {
                out.add(item("iaf:" + metal + "_plate", 1));
            }
        } else {
            switch (what[1]) {
                case "helmet" -> out.add(item("iaf:" + metal + "_helmet_bowl", 1));
                case "cuirass" -> {
                    out.add(item("iaf:" + metal + "_breastplate", 1));
                    out.add(item("iaf:" + metal + "_backplate", 1));
                }
                case "vambraces" -> {
                    out.add(item("iaf:" + metal + "_vambrace_tube", 1));
                    out.add(item("iaf:" + metal + "_vambrace_tube", 1));
                }
                case "greaves" -> {
                    out.add(item("iaf:" + metal + "_greave_shell", 1));
                    out.add(item("iaf:" + metal + "_greave_shell", 1));
                }
                default -> out.add(item("iaf:" + metal + "_gauntlet_plates", 1));
            }
        }
        for (ItemStack part : out) {
            Quality.set(part, Math.max(0, base - loss(left, random)));
            Heat.set(part, heat, now);
        }
        if (Boolean.TRUE.equals(piece.get(Smithing.CHAINED.get()))) {
            var chains = BuiltInRegistries.ITEM.getOptional(Identifier.parse("iaf:" + metal + "_chains"));
            chains.ifPresent(c -> out.add(new ItemStack(c)));
        }
        return out;
    }
}
