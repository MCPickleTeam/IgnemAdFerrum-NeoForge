package dev.theroer.datacraft.common.spec;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import dev.theroer.datacraft.common.data.OverlayHostSpec;

/**
 * Data model for a block definition in a DataCraft catalog.
 * Describes shape, texture, loot, recipes, derived shapes (slab, stairs, door, etc.),
 * and other properties. A builder pattern is used to construct instances.
 */
public final class BlockEntry {
    private final String id;
    private final String texture;
    private final BlockShape shape;
    private final List<OverlayHostSpec> hosts;
    private final LootSpec loot;
    private final ToolTier toolTier;
    private final Set<MineableTool> mineableTools;
    private final WorldgenSettings worldgen;
    private final AnimationSpec animation;
    private final float hardness;
    private final float resistance;
    private final String baseBlockId;
    private final PillarTextures pillarTextures;
    private final List<CookingRecipeSpec> cookingRecipes;
    private final List<CompressionRecipeSpec> compressionRecipes;
    private final List<CraftingRecipeSpec> craftingRecipes;
    private final List<ProcessingRecipeSpec> processingRecipes;
    private final List<CreativeTabEntry> creativeTabs;
    private final List<String> blockTags;
    private final List<String> itemTags;
    private final Integer flammabilityIgnition;
    private final Integer flammabilityBurn;
    private final List<DerivedShapeSpec> derivedShapes;

    private BlockEntry(String id,
            String texture,
            BlockShape shape,
            List<OverlayHostSpec> hosts,
            LootSpec loot,
            ToolTier toolTier,
            Set<MineableTool> mineableTools,
            WorldgenSettings worldgen,
            AnimationSpec animation,
            float hardness,
            float resistance,
            String baseBlockId,
            PillarTextures pillarTextures,
            List<CookingRecipeSpec> cookingRecipes,
            List<CompressionRecipeSpec> compressionRecipes,
            List<CraftingRecipeSpec> craftingRecipes,
            List<ProcessingRecipeSpec> processingRecipes,
            List<CreativeTabEntry> creativeTabs,
            List<String> blockTags,
            List<String> itemTags,
            Integer flammabilityIgnition,
            Integer flammabilityBurn,
            List<DerivedShapeSpec> derivedShapes) {
        this.id = id;
        this.texture = texture;
        this.shape = shape;
        this.hosts = hosts;
        this.loot = loot;
        this.toolTier = toolTier;
        this.mineableTools = mineableTools;
        this.worldgen = worldgen;
        this.animation = animation;
        this.hardness = hardness;
        this.resistance = resistance;
        this.baseBlockId = baseBlockId;
        this.pillarTextures = pillarTextures;
        this.cookingRecipes = cookingRecipes;
        this.compressionRecipes = compressionRecipes;
        this.craftingRecipes = craftingRecipes;
        this.processingRecipes = processingRecipes;
        this.creativeTabs = creativeTabs;
        this.blockTags = blockTags;
        this.itemTags = itemTags;
        this.flammabilityIgnition = flammabilityIgnition;
        this.flammabilityBurn = flammabilityBurn;
        this.derivedShapes = derivedShapes;
    }

    public String id() {
        return id;
    }
    public String getId() { return id; }

    public String texture() {
        return texture;
    }
    public String getTexture() { return texture; }

    public BlockShape shape() {
        return shape;
    }
    public BlockShape getShape() { return shape; }

    public List<OverlayHostSpec> hosts() {
        return hosts;
    }
    public List<OverlayHostSpec> getHosts() { return hosts; }

    public LootSpec loot() {
        return loot;
    }
    public LootSpec getLoot() { return loot; }

    public ToolTier getToolTier() { return toolTier; }

    public Set<MineableTool> getMineableTools() { return mineableTools; }

    public WorldgenSettings worldgen() {
        return worldgen;
    }
    public WorldgenSettings getWorldgen() { return worldgen; }

    public AnimationSpec getAnimation() { return animation; }

    public float getHardness() { return hardness; }
    public float getResistance() { return resistance; }
    public String getBaseBlockId() { return baseBlockId; }

    public PillarTextures pillarTextures() {
        return pillarTextures;
    }
    public PillarTextures getPillarTextures() { return pillarTextures; }

    public List<CookingRecipeSpec> cookingRecipes() {
        return cookingRecipes;
    }
    public List<CookingRecipeSpec> getCookingRecipes() { return cookingRecipes; }

    public List<CompressionRecipeSpec> compressionRecipes() {
        return compressionRecipes;
    }
    public List<CompressionRecipeSpec> getCompressionRecipes() { return compressionRecipes; }

    public List<CraftingRecipeSpec> getCraftingRecipes() { return craftingRecipes; }
    public List<ProcessingRecipeSpec> getProcessingRecipes() { return processingRecipes; }
    public List<CreativeTabEntry> getCreativeTabs() { return creativeTabs; }

    public List<String> blockTags() {
        return blockTags;
    }
    public List<String> getBlockTags() { return blockTags; }

    public List<String> itemTags() {
        return itemTags;
    }
    public List<String> getItemTags() { return itemTags; }

    public Integer flammabilityIgnition() {
        return flammabilityIgnition;
    }
    public Integer getFlammabilityIgnition() { return flammabilityIgnition; }

    public Integer flammabilityBurn() {
        return flammabilityBurn;
    }
    public Integer getFlammabilityBurn() { return flammabilityBurn; }

    public List<DerivedShapeSpec> derivedShapes() {
        return derivedShapes;
    }
    public List<DerivedShapeSpec> getDerivedShapes() { return derivedShapes; }

    public static Builder builder(String id) {
        Objects.requireNonNull(id, "BlockEntry id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("BlockEntry id must not be blank");
        }
        return new Builder(id);
    }

    public static final class Builder {
        private final String id;
        private String texture;
        private BlockShape shape = BlockShape.CUBE;
        private List<OverlayHostSpec> hosts = List.of();
        private LootSpec loot = LootSpec.dropSelf();
        private ToolTier toolTier = ToolTier.NONE;
        private Set<MineableTool> mineableTools = Set.of(MineableTool.PICKAXE);
        private WorldgenSettings worldgen;
        private AnimationSpec animation;
        private float hardness = 1.5f;
        private float resistance = 6.0f;
        private String baseBlockId = "minecraft:stone";
        private PillarTextures pillarTextures;
        private final List<CookingRecipeSpec> cookingRecipes = new ArrayList<>();
        private final Set<String> compressionIngredients = new LinkedHashSet<>();
        private final List<CraftingRecipeSpec> craftingRecipes = new ArrayList<>();
        private final List<ProcessingRecipeSpec> processingRecipes = new ArrayList<>();
        private final List<CreativeTabEntry> creativeTabs = new ArrayList<>();
        private final Set<String> blockTags = new LinkedHashSet<>();
        private final Set<String> itemTags = new LinkedHashSet<>();
        private Integer flammabilityIgnition;
        private Integer flammabilityBurn;
        private final List<DerivedShapeSpec> derivedShapes = new ArrayList<>();

        private Builder(String id) {
            if (id == null || id.isBlank()) {
                throw new IllegalArgumentException("BlockEntry id must not be null/blank");
            }
            this.id = id;
            this.texture = id;
        }

        public Builder texture(String texture) {
            if (texture != null && !texture.isBlank()) {
                this.texture = texture;
            }
            return this;
        }

        public Builder shape(BlockShape shape) {
            if (shape != null) {
                this.shape = shape;
            }
            return this;
        }

        public Builder hosts(List<OverlayHostSpec> hosts) {
            this.hosts = hosts == null ? List.of() : List.copyOf(hosts);
            return this;
        }

        public Builder hosts(OverlayHostSpec... hosts) {
            this.hosts = hosts == null || hosts.length == 0 ? List.of() : List.of(hosts);
            return this;
        }

        public Builder dropItem(String itemId) {
            this.loot = LootSpec.drop(itemId, true);
            return this;
        }

        public Builder dropSelf() {
            this.loot = LootSpec.dropSelf();
            return this;
        }

        public Builder needsTool(ToolTier toolTier) {
            this.toolTier = toolTier;
            return this;
        }

        public Builder mineableWith(MineableTool... tools) {
            this.mineableTools = tools == null || tools.length == 0 ? Set.of() : Set.of(tools);
            return this;
        }

        public Builder animation(AnimationSpec animation) {
            this.animation = animation;
            return this;
        }

        public Builder strength(float hardness, float resistance) {
            this.hardness = hardness;
            this.resistance = resistance;
            return this;
        }

        public Builder baseBlock(String blockId) {
            this.baseBlockId = blockId;
            return this;
        }

        public Builder pillarTextures(String sideTexture, String endTexture) {
            if (sideTexture != null && !sideTexture.isBlank() && endTexture != null && !endTexture.isBlank()) {
                this.pillarTextures = new PillarTextures(sideTexture, endTexture);
                this.shape = BlockShape.PILLAR;
            }
            return this;
        }

        /**
         * Use default pattern: block/{id}_side and block/{id}_top.
         */
        public Builder pillarTextures() {
            this.pillarTextures = PillarTextures.defaultFor(id);
            this.shape = BlockShape.PILLAR;
            return this;
        }

        /**
         * Use a prefix for side/top: block/{prefix}_side and block/{prefix}_top.
         */
        public Builder pillarTextures(String texturePrefix) {
            if (texturePrefix != null && !texturePrefix.isBlank()) {
                this.pillarTextures = PillarTextures.prefix(texturePrefix);
                this.shape = BlockShape.PILLAR;
            }
            return this;
        }

        public Builder smelting(String inputItem, String resultItem, float experience, int smeltTime, int blastTime) {
            cookingRecipes.add(new CookingRecipeSpec(recipeName(inputItem), inputItem, resultItem, experience, smeltTime,
                    blastTime));
            return this;
        }

        public Builder compressionFrom(String ingredientItem) {
            compressionIngredients.add(ingredientItem);
            return this;
        }

        public Builder craftingRecipe(CraftingRecipeSpec recipe) {
            if (recipe != null) {
                craftingRecipes.add(recipe);
            }
            return this;
        }

        public Builder processingRecipe(ProcessingRecipeSpec recipe) {
            if (recipe != null) {
                processingRecipes.add(recipe);
            }
            return this;
        }

        public Builder creativeTab(CreativeTabEntry entry) {
            if (entry != null) {
                creativeTabs.add(entry);
            }
            return this;
        }

        public Builder flammable(int ignition, int burn) {
            this.flammabilityIgnition = ignition;
            this.flammabilityBurn = burn;
            return this;
        }

        public Builder blockTag(String tagId) {
            if (tagId != null && !tagId.isBlank()) {
                blockTags.add(tagId);
            }
            return this;
        }

        public Builder itemTag(String tagId) {
            if (tagId != null && !tagId.isBlank()) {
                itemTags.add(tagId);
            }
            return this;
        }

        public Builder derivedShape(DerivedShapeSpec spec) {
            if (spec != null) {
                derivedShapes.add(spec);
            }
            return this;
        }

        public Builder derivedShapes(List<DerivedShapeSpec> specs) {
            if (specs != null) {
                specs.forEach(this::derivedShape);
            }
            return this;
        }

        public BlockEntry build() {
            List<OverlayHostSpec> resolvedHosts = hosts == null ? List.of() : List.copyOf(hosts);
            Set<MineableTool> resolvedTools = mineableTools == null || mineableTools.isEmpty()
                    ? Set.of(MineableTool.PICKAXE)
                    : Set.copyOf(mineableTools);
            LootSpec resolvedLoot = loot == null ? LootSpec.dropSelf() : loot;
            String resolvedTexture = texture == null || texture.isBlank() ? id : texture;
            String resolvedBase = baseBlockId == null ? "minecraft:stone" : baseBlockId;
            PillarTextures resolvedPillar = pillarTextures;
            List<CookingRecipeSpec> resolvedCooking = List.copyOf(cookingRecipes);
            List<CompressionRecipeSpec> resolvedCompression = compressionIngredients.stream()
                    .map(item -> new CompressionRecipeSpec(id, item))
                    .toList();
            List<CraftingRecipeSpec> resolvedCrafting = List.copyOf(craftingRecipes);
            List<ProcessingRecipeSpec> resolvedProcessing = List.copyOf(processingRecipes);
            List<CreativeTabEntry> resolvedTabs = List.copyOf(creativeTabs);
            List<String> resolvedBlockTags = List.copyOf(blockTags);
            List<String> resolvedItemTags = List.copyOf(itemTags);
            List<DerivedShapeSpec> resolvedDerived = List.copyOf(derivedShapes);
            return new BlockEntry(
                    id,
                    resolvedTexture,
                    shape,
                    resolvedHosts,
                    resolvedLoot,
                    toolTier,
                    resolvedTools,
                    worldgen,
                    animation,
                    hardness,
                    resistance,
                    resolvedBase,
                    resolvedPillar,
                    resolvedCooking,
                    resolvedCompression,
                    resolvedCrafting,
                    resolvedProcessing,
                    resolvedTabs,
                    resolvedBlockTags,
                    resolvedItemTags,
                    flammabilityIgnition,
                    flammabilityBurn,
                    resolvedDerived);
        }

        private static String recipeName(String item) {
            int colon = item.indexOf(':');
            return colon >= 0 ? item.substring(colon + 1) : item;
        }
    }

    public record PillarTextures(String sideTexture, String endTexture) {
        public static PillarTextures defaultFor(String id) {
            return new PillarTextures(id + "_side", id + "_top");
        }

        public static PillarTextures prefix(String prefix) {
            return new PillarTextures(prefix + "_side", prefix + "_top");
        }
    }

    public enum BlockShape {
        CUBE,
        PILLAR,
        SLAB,
        STAIRS,
        WALL,
        FENCE,
        FENCE_GATE,
        DOOR,
        TRAPDOOR,
        BUTTON,
        PRESSURE_PLATE
    }

    /** Enum for filtering derived shapes by category (pressure plates, buttons, doors, etc.) */
    public enum DerivedShapeType {
        SLAB,
        STAIRS,
        WALL,
        FENCE,
        FENCE_GATE,
        BUTTON,
        PRESSURE_PLATE,
        DOOR,
        TRAPDOOR
    }

    public record DerivedShapeSpec(
            BlockShape shape,
            String suffix,
            String texture,
            List<String> blockTags,
            List<String> itemTags,
            List<CraftingRecipeSpec> craftingRecipes,
            DerivedShapeType type) {

        public DerivedShapeSpec {
            if (shape == null) {
                throw new IllegalArgumentException("Derived shape must not be null");
            }
            suffix = suffix == null ? "" : suffix;
            blockTags = blockTags == null ? List.of() : List.copyOf(blockTags);
            itemTags = itemTags == null ? List.of() : List.copyOf(itemTags);
            craftingRecipes = craftingRecipes == null ? List.of() : List.copyOf(craftingRecipes);
        }

        public DerivedShapeSpec withTexture(String overrideTexture) {
            return new DerivedShapeSpec(shape, suffix, overrideTexture, blockTags, itemTags, craftingRecipes, type);
        }

        public DerivedShapeSpec withBlockTags(List<String> tags) {
            return new DerivedShapeSpec(shape, suffix, texture, tags, itemTags, craftingRecipes, type);
        }

        public DerivedShapeSpec withItemTags(List<String> tags) {
            return new DerivedShapeSpec(shape, suffix, texture, blockTags, tags, craftingRecipes, type);
        }

        public DerivedShapeSpec withCrafting(List<CraftingRecipeSpec> recipes) {
            return new DerivedShapeSpec(shape, suffix, texture, blockTags, itemTags, recipes, type);
        }

        public static DerivedShapeSpec slab(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.SLAB,
                    "_slab",
                    null,
                    List.of("minecraft:slabs"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("BBB"),
                            java.util.Map.of('B', CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            new CraftingRecipeSpec.ItemStackSpec(baseId + "_slab", 6))),
                    DerivedShapeType.SLAB);
        }

        public static DerivedShapeSpec stairs(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.STAIRS,
                    "_stairs",
                    null,
                    List.of("minecraft:stairs"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("B  ", "BB ", "BBB"),
                            java.util.Map.of('B', CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            new CraftingRecipeSpec.ItemStackSpec(baseId + "_stairs", 4))),
                    DerivedShapeType.STAIRS);
        }

        public static DerivedShapeSpec wall(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.WALL,
                    "_wall",
                    null,
                    List.of("minecraft:walls"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("BBB", "BBB"),
                            java.util.Map.of('B', CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            new CraftingRecipeSpec.ItemStackSpec(baseId + "_wall", 6))),
                    DerivedShapeType.WALL);
        }

        /** Stone fence (thick posts) — uses stone-like recipe pattern. */
        public static DerivedShapeSpec fence(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.FENCE,
                    "_fence",
                    null,
                    List.of("minecraft:fences"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("BSB", "BSB"),
                            java.util.Map.of(
                                    'B', CraftingRecipeSpec.IngredientSpec.item(baseId),
                                    'S', CraftingRecipeSpec.IngredientSpec.item("minecraft:stick")),
                            new CraftingRecipeSpec.ItemStackSpec(baseId + "_fence", 6))),
                    DerivedShapeType.FENCE);
        }

        /** Wood fence gate — only for wood-like blocks. */
        public static DerivedShapeSpec fenceGate(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.FENCE_GATE,
                    "_fence_gate",
                    null,
                    List.of("minecraft:fence_gates"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("SBS", "SBS"),
                            java.util.Map.of(
                                    'B', CraftingRecipeSpec.IngredientSpec.item(baseId),
                                    'S', CraftingRecipeSpec.IngredientSpec.item("minecraft:stick")),
                            CraftingRecipeSpec.ItemStackSpec.of(baseId + "_fence_gate"))),
                    DerivedShapeType.FENCE_GATE);
        }

        public static DerivedShapeSpec button(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.BUTTON,
                    "_button",
                    null,
                    List.of("minecraft:buttons"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shapeless(
                            List.of(CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            CraftingRecipeSpec.ItemStackSpec.of(baseId + "_button"))),
                    DerivedShapeType.BUTTON);
        }

        public static DerivedShapeSpec pressurePlate(String baseId) {
            return new DerivedShapeSpec(
                    BlockShape.PRESSURE_PLATE,
                    "_pressure_plate",
                    null,
                    List.of("minecraft:pressure_plates"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("BB"),
                            java.util.Map.of('B', CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            CraftingRecipeSpec.ItemStackSpec.of(baseId + "_pressure_plate"))),
                    DerivedShapeType.PRESSURE_PLATE);
        }

        /** Door — only for wood-like blocks. Uses vanilla iron_door recipe pattern (6 blocks → 3 doors). */
        public static DerivedShapeSpec door(String baseId, String texture) {
            return new DerivedShapeSpec(
                    BlockShape.DOOR,
                    "_door",
                    texture,
                    List.of("minecraft:doors"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("BB", "BB", "BB"),
                            java.util.Map.of('B', CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            new CraftingRecipeSpec.ItemStackSpec(baseId + "_door", 3))),
                    DerivedShapeType.DOOR);
        }

        /** Trapdoor — only for wood-like blocks. Uses vanilla iron_trapdoor recipe (5 blocks → 2 trapdoors). */
        public static DerivedShapeSpec trapdoor(String baseId, String texture) {
            return new DerivedShapeSpec(
                    BlockShape.TRAPDOOR,
                    "_trapdoor",
                    texture,
                    List.of("minecraft:trapdoors"),
                    List.of(),
                    List.of(CraftingRecipeSpec.shaped(
                            List.of("BBB", " BBB"),
                            java.util.Map.of('B', CraftingRecipeSpec.IngredientSpec.item(baseId)),
                            new CraftingRecipeSpec.ItemStackSpec(baseId + "_trapdoor", 2))),
                    DerivedShapeType.TRAPDOOR);
        }

        /**
         * Natural stone derived shapes: slab, stairs, wall, fence, button, pressure_plate.
         * For natural stone blocks (stone, granite, diorite, slate, etc.).
         * No doors, trapdoors, or fence gates (those are wood-only).
         */
        public static List<DerivedShapeSpec> stoneLike(String baseId) {
            return List.of(
                    slab(baseId),
                    stairs(baseId),
                    wall(baseId),
                    fence(baseId),
                    button(baseId),
                    pressurePlate(baseId));
        }

        /**
         * Artificial stone derived shapes: slab, stairs, wall, fence.
         * For man-made blocks (bricks, tiles, cracked bricks, mossy bricks, etc.).
         * No button, pressure plate, door, trapdoor, or fence gate.
         */
        public static List<DerivedShapeSpec> artificialStone(String baseId) {
            return List.of(
                    slab(baseId),
                    stairs(baseId),
                    wall(baseId),
                    fence(baseId));
        }

        /**
         * Wood-like derived shapes: slab, stairs, fence, fence_gate, button, pressure_plate, door, trapdoor.
         * No wall (walls are stone-only).
         */
        public static List<DerivedShapeSpec> woodLike(String baseId, String doorTexture) {
            return List.of(
                    slab(baseId),
                    stairs(baseId),
                    fence(baseId),
                    fenceGate(baseId),
                    button(baseId),
                    pressurePlate(baseId),
                    door(baseId, doorTexture),
                    trapdoor(baseId, baseId + "_trapdoor"));
        }
    }
}
