package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WeaponForm;

public final class ToolItems {
    private ToolItems() {
    }

    public enum Entry implements ItemDefinition {
        FIRE_DRILL(ItemEntry.builder("fire_drill").factory("epos:fire_drill").durability(12)
                .recipe(RecipePresets.shapeless("fire_drill", 1, "minecraft:stick", "minecraft:stick", "fiber_twine", "fiber_twine"))
                .name("en_us", "Fire Drill").name("uk_ua", "Вогневе свердло")),
        LINEN_BANDAGE(ItemEntry.builder("linen_bandage").factory("epos:bandage").stack(16)
                .recipe(RecipePresets.shapeless("linen_bandage", 2, "fiber_twine", "fiber_twine", "fiber_twine"))
                .name("en_us", "Linen Bandage").name("uk_ua", "Лляний бинт")),
        TONGS(ItemEntry.builder("tongs").factory("epos:tongs").stack(1).durability(400).ownItemModel()
                .name("en_us", "Tongs").name("uk_ua", "Ковальські кліщі")),
        DRAWPLATE(ItemEntry.builder("drawplate").factory("epos:drawplate").stack(1).durability(240)
                .name("en_us", "Draw Plate").name("uk_ua", "Волочильна дошка")),
        WOODEN_TONGS(ItemEntry.builder("wooden_tongs").factory("epos:tongs").stack(1).durability(24).ownItemModel()
                .name("en_us", "Wooden Tongs").name("uk_ua", "Дерев'яні кліщі")),
        STONE_HAMMER(ItemEntry.builder("stone_hammer").ownItemModel()
                .weapon(new ItemEntry.WeaponSpec(ToolTier.STONE, 1.5F, -2.8F,
                        WeaponForm.HAMMER))
                .name("en_us", "Stone Hammer").name("uk_ua", "Кам'яний молот")),
        WOODEN_ROUND_SHIELD(ItemEntry.builder("wooden_round_shield").factory("epos:shield").stack(1).durability(180).ownModel(false)
                .name("en_us", "Wooden Round Shield").name("uk_ua", "Дерев'яний круглий щит"));

        private final ItemEntry.Builder builder;

        Entry(ItemEntry.Builder builder) {
            this.builder = builder;
        }

        @Override
        public ItemEntry toItemEntry() {
            return builder.build();
        }
    }
}
