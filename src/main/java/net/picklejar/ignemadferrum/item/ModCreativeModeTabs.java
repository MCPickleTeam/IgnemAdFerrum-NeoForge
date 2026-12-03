package net.picklejar.ignemadferrum.item;

import java.util.Objects;
import java.util.function.Supplier;

import javax.annotation.Nonnull;

import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.registry.ModCatalogContent;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeModeTabs {
    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TAB =
            DeferredRegister.create(Objects.requireNonNull(Registries.CREATIVE_MODE_TAB), IgnemAdFerrum.MODID);

    public static final Supplier<CreativeModeTab> IAF_ORES_TAB = CREATIVE_MODE_TAB.register(
            "iaf_ores_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ensureItem("tin_ore")))
                    .title(ensureComponent("creativetab.iaf.ores"))
                    .build());

    public static final Supplier<CreativeModeTab> IAF_BLOCKS_TAB = CREATIVE_MODE_TAB.register(
            "iaf_blocks_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ensureItem("alabaster_polished")))
                    .withTabsBefore(ensureLocation("iaf_ores_tab"))
                    .title(ensureComponent("creativetab.iaf.blocks"))
                    .build());

    public static final Supplier<CreativeModeTab> IAF_INGREDIENTS_TAB = CREATIVE_MODE_TAB.register(
            "iaf_ingredients_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ensureItem("steel_ingot")))
                    .withTabsBefore(ensureLocation("iaf_blocks_tab"))
                    .title(ensureComponent("creativetab.iaf.ingredients"))
                    .build());

    public static final Supplier<CreativeModeTab> IAF_FOOD_TAB = CREATIVE_MODE_TAB.register(
            "iaf_food_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ensureItem("cattail_root")))
                    .withTabsBefore(ensureLocation("iaf_blocks_tab"))
                    .title(ensureComponent("creativetab.iaf.food"))
                    .build());

    public static final Supplier<CreativeModeTab> IAF_COMBAT_TAB = CREATIVE_MODE_TAB.register(
            "iaf_combat_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ensureItem("steel_zwiehander")))
                    .withTabsBefore(ensureLocation("iaf_ingredients_tab"))
                    .title(ensureComponent("creativetab.iaf.combat"))
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TAB.register(Objects.requireNonNull(eventBus));
    }

    private static @Nonnull Item ensureItem(String id) {
        return ModCatalogContent.item(id)
                .map(s -> s.get())
                .orElseThrow(() -> new IllegalStateException("Unknown item for creative tab icon: " + id));
    }

    private static @Nonnull Component ensureComponent(@Nonnull String key) {
        return Objects.requireNonNull(Component.translatable(key));
    }

    private static @Nonnull Identifier ensureLocation(@Nonnull String tabId) {
        return Objects.requireNonNull(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, tabId));
    }
}
