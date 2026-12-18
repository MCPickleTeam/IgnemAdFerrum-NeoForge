package net.picklejar.ignemadferrum.equipment;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.ignemadferrum.combat.Wounds;
import net.picklejar.ignemadferrum.settings.Features;

public final class Layering {
    private Layering() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Layering::onTick);
    }

    static boolean metal(ItemStack stack) {
        return !stack.isEmpty() && net.picklejar.ignemadferrum.smithing.MailWork.metalOf(stack) != null;
    }

    public static List<EquipmentSlotKind> basesFor(EquipmentSlotKind kind, ItemStack stack) {
        if (!Features.on(Features.Feature.LAYER_RULES)) {
            return List.of();
        }
        return switch (kind) {
            case CHAINMAIL, CUIRASS, VAMBRACE -> List.of(EquipmentSlotKind.SHIRT);
            case CHAUSSES, GREAVES -> List.of(EquipmentSlotKind.TROUSERS);
            case COIF -> List.of(EquipmentSlotKind.HAT);
            case HELMET -> metal(stack) ? List.of(EquipmentSlotKind.HAT, EquipmentSlotKind.COIF) : List.of();
            default -> List.of();
        };
    }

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

    private static void onTick(PlayerTickEvent.Post event) {
        if (!Features.on(Features.Feature.LAYER_RULES)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0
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
            player.sendOverlayMessage(Component.translatable("equipment.iaf.took_off",
                    stack.getHoverName()));
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
    }
}
