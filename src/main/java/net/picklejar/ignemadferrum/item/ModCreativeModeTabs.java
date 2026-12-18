package net.picklejar.ignemadferrum.item;

import java.util.Objects;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * The mod's creative tabs, one for each kind of thing, in this order: stone, wood, nature, ores and metals,
 * materials, food, weapons, clothing and armour, travel. What goes in which is decided where things are listed
 * (the DataCraft catalogs through {@code CatalogTabs}, the mod's own items where they are registered).
 */
public final class ModCreativeModeTabs {
    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TAB =
            DeferredRegister.create(Objects.requireNonNull(Registries.CREATIVE_MODE_TAB), IgnemAdFerrum.MODID);

    public static final Supplier<CreativeModeTab> STONE = tab("iaf_stone_tab", "stone", "alabaster_polished", null);
    public static final Supplier<CreativeModeTab> WOOD = tab("iaf_wood_tab", "wood", "aspen_planks", "iaf_stone_tab");
    public static final Supplier<CreativeModeTab> NATURE = tab("iaf_nature_tab", "nature", "lavender", "iaf_wood_tab");
    public static final Supplier<CreativeModeTab> METALS = tab("iaf_ores_tab", "ores", "raw_tin", "iaf_nature_tab");
    public static final Supplier<CreativeModeTab> SMITHING = tab("iaf_smithing_tab", "smithing", "smithing_anvil", "iaf_ores_tab");
    public static final Supplier<CreativeModeTab> MATERIALS =
            tab("iaf_ingredients_tab", "ingredients", "cordage", "iaf_smithing_tab");
    public static final Supplier<CreativeModeTab> FOOD = tab("iaf_food_tab", "food", "cattail_root", "iaf_ingredients_tab");
    public static final Supplier<CreativeModeTab> WEAPONS =
            tab("iaf_weapons_tab", "weapons", "iron_long_sword_blade", "iaf_food_tab");
    public static final Supplier<CreativeModeTab> EQUIPMENT =
            tab("iaf_equipment_tab", "equipment", "iron_mail_hauberk", "iaf_weapons_tab");
    public static final Supplier<CreativeModeTab> TRAVEL = tab("iaf_travel_tab", "travel", "map_scroll", "iaf_equipment_tab");
    public static final Supplier<CreativeModeTab> CREATURES = tab("iaf_creatures_tab", "creatures", "cancer_spawn_egg", "iaf_travel_tab");

    private ModCreativeModeTabs() {
    }

    private static Supplier<CreativeModeTab> tab(String id, String title, String icon, String after) {
        return CREATIVE_MODE_TAB.register(id, () -> {
            CreativeModeTab.Builder builder = CreativeModeTab.builder()
                    .icon(() -> new ItemStack(BuiltInRegistries.ITEM.getValue(
                            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, icon))))
                    .title(ensureComponent("creativetab.iaf." + title));
            if (after != null) {
                builder.withTabsBefore(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, after));
            }
            return builder.build();
        });
    }

    // whether a tab key is this mod tab (for the mod's own items, which add themselves)
    public static boolean is(ResourceKey<CreativeModeTab> key, String id) {
        return key.identifier().equals(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TAB.register(Objects.requireNonNull(eventBus));
    }

    private static @Nonnull Component ensureComponent(@Nonnull String key) {
        return Objects.requireNonNull(Component.translatable(key));
    }
}
