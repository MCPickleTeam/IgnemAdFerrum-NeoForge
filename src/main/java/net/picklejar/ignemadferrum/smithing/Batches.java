package net.picklejar.ignemadferrum.smithing;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class Batches {
    private static final List<String> HEADS = List.of("_head", "_blade", "_half");
    private static final List<Supplier<? extends DataComponentType<?>>> UNSEEN = List.of(Smithing.CRAFT, Smithing.DICE,
            Smithing.FORMED, Smithing.PAID, Smithing.HEAT);
    private static final List<Supplier<? extends DataComponentType<?>>> UNFINISHED = List.of(Smithing.SHAPE, Smithing.WORK, Smithing.ORIGIN);

    private Batches() {
    }

    static void register(IEventBus modEventBus) {
        NeoForge.EVENT_BUS.addListener(Batches::onStacked);
        modEventBus.addListener((ModifyDefaultComponentsEvent event) -> event.modifyMatching((item, components) -> head(BuiltInRegistries.ITEM.getKey(item)),
                (builder, context, item) -> builder.set(DataComponents.MAX_STACK_SIZE, 1)));
    }

    private static boolean head(Identifier id) {
        return id.getNamespace().equals(IgnemAdFerrum.MODID) && HEADS.stream().anyMatch(id.getPath()::endsWith);
    }

    private static void onStacked(ItemStackedOnOtherEvent event) {
        ItemStack added = event.getCarriedItem();
        ItemStack lying = event.getStackedOnItem();
        Slot slot = event.getSlot();
        long now = event.getPlayer().level().getGameTime();
        if (!joins(lying, added, now) || !slot.mayPlace(added) || !slot.allowModification(event.getPlayer())) {
            return;
        }
        int room = Math.min(slot.getMaxStackSize(lying), lying.getMaxStackSize()) - lying.getCount();
        int moved = Math.min(room, event.getClickAction() == ClickAction.PRIMARY ? added.getCount() : 1);
        if (moved <= 0) {
            return;
        }
        ItemStack joined = lying.copy();
        join(joined, added, moved, now);
        slot.setByPlayer(joined);
        added.shrink(moved);
        event.setCanceled(true);
    }

    static boolean joins(ItemStack lying, ItemStack added, long now) {
        if (lying.isEmpty() || added.isEmpty() || lying.getItem() != added.getItem() || !lying.isStackable()
                || Heat.burns(lying, now) || Heat.burns(added, now) || ItemStack.isSameItemSameComponents(lying, added)
                || UNFINISHED.stream().anyMatch(type -> lying.has(type.get()) || added.has(type.get()))) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(bare(lying), bare(added));
    }

    private static ItemStack bare(ItemStack stack) {
        ItemStack bare = stack.copy();
        UNSEEN.forEach(type -> bare.remove(type.get()));
        return bare;
    }

    private static void join(ItemStack lying, ItemStack added, int moved, long now) {
        if (added.has(Smithing.PAID.get())) {
            lying.set(Smithing.PAID.get(), Math.max(lying.getOrDefault(Smithing.PAID.get(), 0), added.get(Smithing.PAID.get())));
        }
        Heat.set(lying, Math.max(Heat.of(lying, now), Heat.of(added, now)), now);
        lying.grow(moved);
    }
}
