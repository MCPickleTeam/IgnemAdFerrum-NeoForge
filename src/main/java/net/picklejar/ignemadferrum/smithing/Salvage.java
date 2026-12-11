package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Old armour worked back into what it was made of. At the bench its fittings come off (a lining, mail at the joints;
 * an old rusty piece's lining has rotted, its mail may be saved) and mail is unpicked into its sheets; what is left of
 * plate armour goes into the forge, and held hot long enough the leather, the cloth and the rivets burn out of it: the
 * shaped parts remain (a helmet its bowl, a cuirass its breast and back plate), or the plain plates of a coat of
 * plates. They come out the worse for how worn the piece was:
 * <pre>
 *   worn through (almost nothing left)  -10..-15
 *   a third left or less                 -5..-10
 *   more                                  -1..-5
 *   whole                                 -1..-2
 * </pre>
 */
public final class Salvage {
    /** The heat the forge must hold, and for how long (ticks), for the leather and cloth to burn out. */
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

    /** Whether a thing is old and rusty (its metal iron, its quality what rust has left). */
    public static boolean rusty(ItemStack stack) {
        return id(stack).startsWith("iaf:rusty_");
    }

    /** The metal of a piece of armour (a rusty one's iron) and what it is ("helmet", "mail_hauberk"), or null. */
    private static String[] metalAndPiece(ItemStack stack) {
        if (rusty(stack)) {
            return new String[] {"iron", id(stack).substring("iaf:rusty_".length())};
        }
        var metal = MailWork.metalOf(stack);
        return metal == null ? null : new String[] {metal.id, id(stack).substring(4 + metal.id.length() + 1)};
    }

    /** Plate armour (a helmet, a cuirass, vambraces, greaves, gauntlets), new or rusty. */
    public static boolean isPlate(ItemStack stack) {
        String[] what = metalAndPiece(stack);
        return what != null && switch (what[1]) {
            case "helmet", "cuirass", "vambraces", "greaves", "gauntlets" -> true;
            default -> false;
        };
    }

    /** Mail (a coif, a hauberk, chausses), new or rusty. */
    public static boolean isMail(ItemStack stack) {
        String[] what = metalAndPiece(stack);
        return what != null && what[1].startsWith("mail_") && !what[1].equals("mail_sheet");
    }

    /** Whether the piece still has fittings to take off at the bench (a rusty one, until it has been stripped). */
    public static boolean hasFittings(ItemStack stack) {
        if (!isPlate(stack) || Boolean.TRUE.equals(stack.get(Smithing.STRIPPED.get()))) {
            return false;
        }
        return rusty(stack) || stack.has(Smithing.LINING.get()) || Boolean.TRUE.equals(stack.get(Smithing.CHAINED.get()));
    }

    /** Takes the fittings off (a copy is returned): a sound lining and mail come back, a rusty one's lining has rotted. */
    public static ItemStack strip(ItemStack piece, java.util.function.Consumer<ItemStack> back, RandomSource random) {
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

    /** How many sheets a mail garment was woven of. */
    private static int sheets(String piece) {
        return switch (piece) {
            case "mail_hauberk" -> 4;
            case "mail_chausses" -> 2;
            default -> 1;
        };
    }

    /** What is left of the piece: 0 worn through .. 1 whole. */
    private static float left(ItemStack stack) {
        return stack.isDamageableItem() ? 1 - (float) stack.getDamageValue() / stack.getMaxDamage() : 1;
    }

    /** The quality lost by how worn the piece was. */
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

    /** The quality the piece had (a rusty one: what rust has left of it). */
    private static int quality(ItemStack stack) {
        return stack.has(Smithing.QUALITY.get()) ? Quality.of(stack) : rusty(stack) ? 15 : Quality.of(stack);
    }

    /** Mail unpicked at the bench: its sheets (one fewer if it is badly worn), each the worse for its wear. */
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

    /** Whether the forge can burn the leftovers out of this (plate armour, new or rusty). */
    public static boolean burnable(ItemStack stack) {
        return isPlate(stack);
    }

    /**
     * The piece held in the forge's fire for a while (ticks at this heat): once it has burnt long enough, what is left
     * of it (the first goes back into its place in the fire); else null (it goes on burning).
     */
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
            // a coat of plates: the leather and the cloth burn away, the plain plates are left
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
            // mail left riveted at the joints comes out of the fire whole
            var chains = BuiltInRegistries.ITEM.getOptional(Identifier.parse("iaf:" + metal + "_chains"));
            chains.ifPresent(c -> out.add(new ItemStack(c)));
        }
        return out;
    }
}
