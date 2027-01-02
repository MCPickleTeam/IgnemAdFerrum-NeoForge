package net.picklejar.epos.equipment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.network.CarriedS2C;
import net.picklejar.epos.smithing.HeadKinds;
import net.picklejar.epos.smithing.MailWork;
import net.picklejar.epos.smithing.ModularTools;
import net.picklejar.epos.smithing.Smithing;
import net.picklejar.epos.trade.Coin;
import net.picklejar.epos.handler.ServerState;

public final class Carried {
    public enum Spot {
        BAG, BELT, IN_BAG, IN_BELT, BLADE, HIP, BACK, BOW;

        static Spot of(ItemStack weapon) {
            HeadKinds.Kind kind = HeadKinds.of(ModularTools.headKind(weapon));
            return kind.shoots() ? BOW : kind.carry().equals("back") || kind.handle().equals("long") ? BACK : kind.blade() ? BLADE : HIP;
        }
    }

    private static final TagKey<Item> RATTLES = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Epos.MODID, "rattles"));
    private static final Map<UUID, List<ItemStack>> LAST_SENT = ServerState.perServer(new HashMap<>());

    private Carried() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 3 == 0) {
                List<ItemStack> now = of(player);
                if (!ItemStack.listMatches(now, LAST_SENT.getOrDefault(player.getUUID(), List.of()))) {
                    LAST_SENT.put(player.getUUID(), now);
                    send(player, now);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking event) -> {
            if (event.getEntity() instanceof ServerPlayer watcher) {
                List<ItemStack> seen = event.getTarget() instanceof Player player ? of(player) : event.getTarget() instanceof Person person ? of(person) : null;
                if (seen != null) {
                    PacketDistributor.sendToPlayer(watcher, new CarriedS2C(event.getTarget().getId(), seen));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> LAST_SENT.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> LAST_SENT.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> LAST_SENT.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((LivingEvent.LivingJumpEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                rattle(player);
            }
        });
    }

    public static void send(Entity one, List<ItemStack> carried) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(one, new CarriedS2C(one.getId(), carried));
    }

    private static List<ItemStack> nothing() {
        return new ArrayList<>(Collections.nCopies(Spot.values().length, ItemStack.EMPTY));
    }

    private static void put(List<ItemStack> places, Spot spot, ItemStack stack) {
        if (places.get(spot.ordinal()).isEmpty()) {
            places.set(spot.ordinal(), stack);
        }
    }

    private static Spot inside(Spot bag) {
        return bag == Spot.BAG ? Spot.IN_BAG : Spot.IN_BELT;
    }

    private static ItemStack seen(ItemStack bag, float fill) {
        ItemStack copy = bag.copy();
        copy.remove(DataComponents.CONTAINER);
        copy.set(Smithing.BAG_FILL.get(), fill);
        return copy;
    }

    static List<ItemStack> of(Player player) {
        List<ItemStack> places = nothing();
        Inventory inventory = player.getInventory();
        for (EquipmentSlotKind kind : TooHeavyTho.BELT) {
            ItemStack bag = Wounds.worn(player, kind);
            if (bag.isEmpty()) {
                continue;
            }
            Spot spot = kind == EquipmentSlotKind.BAG ? Spot.BAG : Spot.BELT;
            int start = TooHeavyTho.start(player, kind);
            int count = TooHeavyTho.places(bag);
            int filled = 0;
            for (int i = 0; i < count; i++) {
                filled += inventory.getItem(start + i).isEmpty() ? 0 : 1;
            }
            TooHeavyTho.Holds holds = TooHeavyTho.holds(bag);
            boolean sheath = holds != null && holds.sheath();
            places.set(spot.ordinal(), seen(bag, sheath || count == 0 ? 0 : filled / (float) count));
            if (sheath && holds.takes(inventory.getItem(start))) {
                places.set(inside(spot).ordinal(), inventory.getItem(start).copy());
            }
        }
        for (int n = 0; n <= Inventory.INVENTORY_SIZE; n++) {
            int i = n < Inventory.INVENTORY_SIZE ? n : RightHand.PLACE;
            ItemStack stack = inventory.getItem(i);
            if (i != inventory.getSelectedSlot() && ModularTools.isTool(stack) && !TooHeavyTho.onlyFor(player, i)) {
                put(places, Spot.of(stack), stack.copyWithCount(1));
            }
        }
        return places;
    }

    public static List<ItemStack> of(Person person) {
        return hung(person.worn(EquipmentSlotKind.BAG), person.worn(EquipmentSlotKind.BELT), person.stowed());
    }

    public static List<ItemStack> hung(ItemStack bag, ItemStack belt, ItemStack weapon) {
        List<ItemStack> places = nothing();
        ItemStack loose = ModularTools.isTool(weapon) ? weapon.copy() : ItemStack.EMPTY;
        for (Spot spot : List.of(Spot.BAG, Spot.BELT)) {
            ItemStack one = spot == Spot.BAG ? bag : belt;
            if (one.isEmpty()) {
                continue;
            }
            TooHeavyTho.Holds holds = TooHeavyTho.holds(one);
            boolean sheath = holds != null && holds.sheath();
            places.set(spot.ordinal(), seen(one, sheath ? 0 : TooHeavyTho.fill(one)));
            var contents = one.get(DataComponents.CONTAINER);
            if (!sheath) {
                continue;
            }
            if (contents != null) {
                places.set(inside(spot).ordinal(), contents.copyOne());
            } else if (!loose.isEmpty() && holds.takes(loose)) {
                places.set(inside(spot).ordinal(), loose);
                loose = ItemStack.EMPTY;
            }
        }
        if (!loose.isEmpty()) {
            put(places, Spot.of(loose), loose);
        }
        return places;
    }

    static boolean rattles(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(RATTLES) || Coin.of(stack) != null || MailWork.metalOf(stack) != null);
    }

    private static void rattle(ServerPlayer player) {
        int pieces = 0;
        for (EquipmentSlotKind kind : TooHeavyTho.BELT) {
            ItemStack bag = Wounds.worn(player, kind);
            int start = TooHeavyTho.start(player, kind);
            for (int i = 0; TooHeavyTho.holds(bag) == null && i < TooHeavyTho.places(bag); i++) {
                ItemStack stack = player.getInventory().getItem(start + i);
                pieces += rattles(stack) ? stack.getCount() : 0;
            }
        }
        if (pieces > 0) {
            float much = Math.min(1, pieces / 32.0F);
            player.level().playSound(null, player.getX(), player.getY() + 0.8, player.getZ(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS,
                    0.25F + 0.45F * much, 1.9F - 0.4F * much + player.getRandom().nextFloat() * 0.1F);
        }
    }
}
