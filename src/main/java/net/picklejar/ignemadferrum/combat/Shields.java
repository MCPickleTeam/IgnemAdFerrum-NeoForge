package net.picklejar.ignemadferrum.combat;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Shields: items (listed in the catalog, made by the {@code iaf:shield} factory) that guard at once when raised,
 * every blow handed to the guard rule ({@link Guard}) with what the shield does (combat/shields). Held in the other
 * hand, a shield is what the right button raises, with a one-handed weapon or none in the main hand; a two-handed
 * weapon leaves no hand for it, and guards by itself.
 */
public final class Shields {
    private Shields() {
    }

    public static void register(IEventBus modEventBus) {
        BlocksAttacks guard = new BlocksAttacks(0.0F, 1.0F,
                List.of(new BlocksAttacks.DamageReduction(100.0F, Optional.empty(), 0.0F, 1.0F)),
                BlocksAttacks.ItemDamageFunction.DEFAULT, Optional.empty(), Optional.empty(), Optional.empty());
        ItemFactories.register("iaf:shield", (entry, properties) -> new Item(properties.component(DataComponents.BLOCKS_ATTACKS, guard)));
        NeoForge.EVENT_BUS.addListener(Shields::onUse);
        NeoForge.EVENT_BUS.addListener(Shields::onTick);
    }

    // both hands go to a two-handed weapon: a shield in the other hand is put away (or dropped, with no room)
    private static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 5 != 0) {
            return;
        }
        ItemStack offhand = player.getOffhandItem();
        if (!CombatData.isShield(offhand) || !twoHanded(player.getMainHandItem())) {
            return;
        }
        player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        if (!player.getInventory().add(offhand)) {
            player.drop(offhand, false);
        }
        Guard.tell(player, "combat.iaf.shield_put_away");
    }

    // a weapon held in both hands
    public static boolean twoHanded(ItemStack weapon) {
        int style = CombatData.weapon(weapon).style();
        return CombatData.isWeapon(weapon) && (style == WeaponStats.LONGSWORD || style == WeaponStats.POLEARM);
    }

    private static void onUse(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (!CombatData.isShield(off) || CombatData.isShield(main)) {
            return;
        }
        if (event.getHand() == InteractionHand.MAIN_HAND && !twoHanded(main) && main.has(DataComponents.BLOCKS_ATTACKS)) {
            // the weapon's own guard gives way to the shield in the other hand
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.PASS);
        } else if (event.getHand() == InteractionHand.OFF_HAND && twoHanded(main)) {
            event.setCanceled(true);  // both hands on the weapon: no hand for the shield
            event.setCancellationResult(InteractionResult.PASS);
        }
    }
}
