package net.picklejar.ignemadferrum.equipment;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.combat.Wounds;

/**
 * What must be worn under what, as in Kingdom Come (the layer table): mail and plate never go on bare skin.
 * <ul>
 * <li>Head: a mail coif goes over a padded coif; a metal helmet needs the padded coif (or a mail coif, which has one
 * under it). A hat needs nothing.</li>
 * <li>Torso: the hauberk and the cuirass need a shirt or gambeson under them; vambraces need its sleeves.</li>
 * <li>Legs: mail chausses and greaves need trousers.</li>
 * <li>Gloves, footwear and the rest stand on their own.</li>
 * </ul>
 * A layer cannot be put on without its base, and a base cannot be taken off while something it holds up is worn.
 */
public final class Layering {
    private Layering() {
    }

    public static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Layering::onTick);
    }

    /** Metal (mail or plate): for now, the rusty pieces. */
    static boolean metal(ItemStack stack) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().startsWith("rusty_");
    }

    /** The places one of which must be worn under this thing in this place (empty if it stands alone). */
    public static List<EquipmentSlotKind> basesFor(EquipmentSlotKind kind, ItemStack stack) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.LAYER_RULES)) {
            return List.of();                                  // layer rules off: anything goes on over anything
        }
        return switch (kind) {
            case CHAINMAIL, CUIRASS, VAMBRACE -> List.of(EquipmentSlotKind.SHIRT);
            case CHAUSSES, GREAVES -> List.of(EquipmentSlotKind.TROUSERS);
            case COIF -> List.of(EquipmentSlotKind.HAT);
            case HELMET -> metal(stack) ? List.of(EquipmentSlotKind.HAT, EquipmentSlotKind.COIF) : List.of();
            default -> List.of();
        };
    }

    /** The place that must be filled before this thing can be worn here, or null if nothing is missing. */
    public static EquipmentSlotKind missingBase(Player player, EquipmentSlotKind kind, ItemStack stack) {
        List<EquipmentSlotKind> bases = basesFor(kind, stack);
        if (bases.isEmpty() || player == null) {
            return null;
        }
        for (EquipmentSlotKind base : bases) {
            if (!Wounds.worn(player, base).isEmpty()) {
                return null;
            }
        }
        return bases.get(0);
    }

    /** A place worn over this one that it holds up (which keeps it from being taken off), or null. */
    public static EquipmentSlotKind wornOver(Player player, EquipmentSlotKind kind) {
        if (player == null) {
            return null;
        }
        for (EquipmentSlotKind over : EquipmentSlotKind.values()) {
            ItemStack stack = Wounds.worn(player, over);
            List<EquipmentSlotKind> bases = basesFor(over, stack);
            if (stack.isEmpty() || !bases.contains(kind)) {
                continue;
            }
            boolean otherBase = bases.stream().anyMatch(base -> base != kind && !Wounds.worn(player, base).isEmpty());
            if (!otherBase) {
                return over;
            }
        }
        return null;
    }

    /**
     * Armour put on the quick way (right click with it in hand) skips the inventory's rule: whatever stands in a
     * vanilla armour place without its base is taken off again, into the inventory or onto the ground.
     */
    private static void onTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.LAYER_RULES)) {
            return;
        }
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) || player.tickCount % 10 != 0
                || player.isCreative() || player.isSpectator()) {
            return;
        }
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (kind.vanilla == null) {
                continue;
            }
            ItemStack stack = player.getItemBySlot(kind.vanilla);
            if (stack.isEmpty() || missingBase(player, kind, stack) == null) {
                continue;
            }
            player.setItemSlot(kind.vanilla, ItemStack.EMPTY);
            player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("equipment.iaf.took_off",
                    stack.getHoverName()));
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
    }
}
