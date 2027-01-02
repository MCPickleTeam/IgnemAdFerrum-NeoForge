package net.picklejar.epos.equipment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimPatterns;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.handler.ServerState;
import net.picklejar.epos.network.WornS2C;
import net.picklejar.epos.smithing.Smithing;

public final class WornSync {
    private static final Map<UUID, List<String>> LAST_SENT = ServerState.perServer(new HashMap<>());

    private WornSync() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 10 == 0) {
                List<String> worn = worn(player);
                if (!worn.equals(LAST_SENT.get(player.getUUID()))) {
                    LAST_SENT.put(player.getUUID(), worn);
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new WornS2C(player.getId(), worn));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getTarget() instanceof Player seen && event.getEntity() instanceof ServerPlayer watcher) {
                PacketDistributor.sendToPlayer(watcher, new WornS2C(seen.getId(), worn(seen)));
            } else if (event.getTarget() instanceof Person bandit
                    && event.getEntity() instanceof ServerPlayer watcher) {
                PacketDistributor.sendToPlayer(watcher, new WornS2C(bandit.getId(), entries(bandit.wornList())));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) ->
                LAST_SENT.remove(event.getEntity().getUUID()));
    }

    static List<String> worn(Player player) {
        List<ItemStack> stacks = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            stacks.add(Wounds.worn(player, kind));
        }
        return entries(stacks);
    }

    public static List<String> entries(List<ItemStack> worn) {
        List<String> ids = new ArrayList<>();
        for (ItemStack stack : worn) {
            if (stack.isEmpty()) {
                ids.add("");
                continue;
            }
            var dyed = stack.get(DataComponents.DYED_COLOR);
            ids.add(BuiltInRegistries.ITEM.getKey(stack.getItem()) + variant(stack) + "#" + digit(stack, Soiling.DIRT)
                    + digit(stack, Soiling.BLOOD) + digit(stack, Soiling.WET)
                    + (dyed == null ? "" : String.format("#%06x", dyed.rgb() & 0xFFFFFF)) + trim(stack));
        }
        return ids;
    }

    private static String trim(ItemStack stack) {
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        if (trim == null) {
            return "";
        }
        var metal = net.picklejar.epos.smithing.MailWork.metalOf(stack);
        String family = net.picklejar.epos.smithing.MailWork.family(stack);
        boolean plates = family.equals("helmet") || family.equals("vambraces") || net.picklejar.epos.common.catalog.items.MetalCatalog.isFeet(family);
        boolean belt = family.equals("greaves") || trim.pattern().is(TrimPatterns.SHAPER) && !plates;
        return "%" + trim.layerAssetId(belt ? "trims/entity/humanoid_leggings" : "trims/entity/humanoid", metal == null ? EquipmentAssets.LEATHER
                : metal.id.equals("bronze") ? EquipmentAssets.COPPER : EquipmentAssets.IRON);
    }

    private static String variant(ItemStack stack) {
        List<String> parts = new ArrayList<>();
        if (stack.has(Smithing.LINING.get())) {
            parts.add("lined");
        }
        for (var upgrade : net.picklejar.epos.smithing.Upgrades.on(stack)) {
            if (!upgrade.look().isEmpty()) {
                String metal = net.picklejar.epos.smithing.Upgrades.metalOf(stack, upgrade.look());
                var own = net.picklejar.epos.smithing.MailWork.metalOf(stack);
                parts.add(metal.isEmpty() || own != null && metal.equals(own.id) ? upgrade.look() : upgrade.look() + "=" + metal);
            }
        }
        if (net.picklejar.epos.smithing.Visor.raised(stack)) {
            parts.add("up");
        }
        return parts.isEmpty() ? "" : "@" + String.join(",", parts);
    }

    private static int digit(ItemStack stack, String key) {
        return (int) Math.min(9, Math.round(Soiling.get(stack, key) * 9));
    }
}
