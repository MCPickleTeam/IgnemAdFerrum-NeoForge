package net.picklejar.epos.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.data.OreHostRegistry;
import dev.theroer.datacraft.common.data.OverlayHost;
import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.data.OverlayHosts;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockType;
import dev.theroer.datacraft.common.spec.ToolTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.NonNull;

public final class OreBlocks {
    private OreBlocks() {
    }

    private static List<OverlayHostSpec> withoutVanillaBlock() {
        List<OverlayHostSpec> hosts = new ArrayList<>(List.of(OverlayHost.GRANITE, OverlayHost.DIORITE, OverlayHost.ANDESITE));
        for (BuildingBlocks.Entry stone : BuildingBlocks.Entry.values()) {
            if (stone.isOreHost()) {
                hosts.add(OverlayHosts.custom(stone.id() + "_", "epos:" + stone.id(), "epos:block/" + stone.id(),
                        OreHostRegistry.DEFAULT_TARGET_TAG));
            }
        }
        return hosts;
    }

    public enum Entry implements BlockDefinition {
        TIN_ORE("tin_ore", "epos:stony_tin_ore", "epos:tin_ingot"),
        POOR_TIN_ORE("poor_tin_ore", "epos:small_stony_tin_ore", "epos:tin_nugget"),
        MORALITE_ORE("moralite_ore", "epos:stony_moralite_ore", "epos:moralite_ingot"),
        POOR_MORALITE_ORE("poor_moralite_ore", "epos:small_stony_moralite_ore", "epos:moralite_nugget"),
        SILVER_ORE("silver_ore", "epos:stony_silver_ore", "epos:silver_ingot"),
        POOR_SILVER_ORE("poor_silver_ore", "epos:small_stony_silver_ore", "epos:silver_nugget"),
        IRON_ORE("iron_ore", "epos:stony_iron_ore", "minecraft:iron_ingot", true),
        COPPER_ORE("copper_ore", "epos:stony_copper_ore", "minecraft:copper_ingot", true),
        GOLD_ORE("gold_ore", "epos:stony_gold_ore", "minecraft:gold_ingot", true),
        COAL_ORE("coal_ore", "minecraft:coal", "minecraft:coal", true),
        REDSTONE_ORE("redstone_ore", "minecraft:redstone", "minecraft:redstone", true),
        LAPIS_ORE("lapis_ore", "minecraft:lapis_lazuli", "minecraft:lapis_lazuli", true),
        DIAMOND_ORE("diamond_ore", "minecraft:diamond", "minecraft:diamond", true),
        EMERALD_ORE("emerald_ore", "minecraft:emerald", "minecraft:emerald", true),
        POOR_IRON_ORE("poor_iron_ore", "epos:small_stony_iron_ore", "minecraft:iron_nugget"),
        POOR_COPPER_ORE("poor_copper_ore", "epos:small_stony_copper_ore", "minecraft:copper_nugget"),
        POOR_GOLD_ORE("poor_gold_ore", "epos:small_stony_gold_ore", "minecraft:gold_nugget"),
        POOR_COAL_ORE("poor_coal_ore", "minecraft:coal", "minecraft:coal"),
        POOR_REDSTONE_ORE("poor_redstone_ore", "minecraft:redstone", "minecraft:redstone"),
        POOR_LAPIS_ORE("poor_lapis_ore", "minecraft:lapis_lazuli", "minecraft:lapis_lazuli"),
        POOR_DIAMOND_ORE("poor_diamond_ore", "minecraft:diamond", "minecraft:diamond"),
        POOR_EMERALD_ORE("poor_emerald_ore", "minecraft:emerald", "minecraft:emerald");

        private static final Set<String> HARD = Set.of("minecraft:redstone", "minecraft:diamond", "minecraft:emerald");

        private final String id;
        private final String drop;
        private final String smeltResult;
        private final boolean vanilla;

        Entry(String id, String drop, String smeltResult) {
            this(id, drop, smeltResult, false);
        }

        Entry(String id, String drop, String smeltResult, boolean vanilla) {
            this.id = id;
            this.drop = drop;
            this.smeltResult = smeltResult;
            this.vanilla = vanilla;
        }

        @NonNull public String id() { return id; }

        public BlockEntry toEntry() {
            BlockEntry.Builder builder = (vanilla ? BlockPresets.ore(id, withoutVanillaBlock()) : BlockPresets.ore(id))
                    .dropItem(drop);
            builder.blockType(BlockType.ORE);
            if (HARD.contains(drop)) {
                builder.needsTool(ToolTier.IRON);
            }
            return builder.build();
        }
    }
}
