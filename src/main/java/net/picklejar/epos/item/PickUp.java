package net.picklejar.epos.item;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.picklejar.epos.entity.Downed;
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.equipment.RightHand;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.mixin.ItemEntityAccessor;
import net.picklejar.epos.settings.Features;

public final class PickUp {
    private static final double SLACK = 1;
    private static final double WIDER = 0.14;
    private static final int NEVER = 32767;
    private static ServerPlayer taking;

    private PickUp() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ItemEntityPickupEvent.Pre event) -> {
            if (Features.on(Features.Feature.PICK_BY_HAND)) {
                event.setCanPickup(event.getPlayer() == taking ? TriState.TRUE : TriState.FALSE);
            }
        });
    }

    public static double reach(Player player) {
        return player.blockInteractionRange();
    }

    public static AABB grip(ItemEntity item) {
        return item.getBoundingBox().inflate(WIDER, 0.05, WIDER);
    }

    public static void take(ServerPlayer player, int id) {
        if (!Features.on(Features.Feature.PICK_BY_HAND) || player.isSpectator() || !player.isAlive() || Downed.is(player)
                || !(player.level().getEntity(id) instanceof ItemEntity item) || !item.isAlive() || ((ItemEntityAccessor) item).epos$delay() == NEVER
                || item.getTarget() != null && !item.getTarget().equals(player.getUUID())) {
            return;
        }
        Vec3 eye = player.getEyePosition();
        double reach = reach(player) + SLACK;
        if (grip(item).distanceToSqr(eye) > reach * reach) {
            return;
        }
        var inventory = player.getInventory();
        boolean room = TooHeavyTho.free(player, item.getItem()) >= 0 || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0;
        boolean hand = !room && RightHand.free(player);
        if (Theft.owned(item.getItem()) && (room || hand)) {
            item.setItem(Theft.taken(player, item.getItem().copy()));
        }
        taking = player;
        try {
            if (hand) {
                intoHand(player, item);
            } else {
                item.playerTouch(player);
            }
        } finally {
            taking = null;
        }
        player.swing(InteractionHand.MAIN_HAND, true);
    }

    private static void intoHand(ServerPlayer player, ItemEntity item) {
        if (EventHooks.fireItemPickupPre(item, player).canPickup().isFalse()) {
            return;
        }
        ItemStack stack = item.getItem();
        ItemStack taken = stack.copy();
        RightHand.take(player, stack.copyAndClear());
        EventHooks.fireItemPickupPost(item, player, taken);
        player.take(item, taken.getCount());
        item.discard();
        player.awardStat(Stats.ITEM_PICKED_UP.get(taken.getItem()), taken.getCount());
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), taken);
    }
}
