package dev.theroer.datacraft.neoforge.registry;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;
import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WorldgenSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.food.FoodProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * NeoForge adapter for DataCraft catalogs.
 * Listens to RegisterEvent and creates actual Minecraft Block/Item instances
 * from catalog definitions (BlockEntry/ItemEntry). Handles block shapes (cube, pillar,
 * slab, stairs, door, etc.), derived shapes, and worldgen registration.
 * <p>
 * Creative tabs are registered by the mod using DeferredRegister (not by this adapter).
 * This adapter only populates tab contents via BuildCreativeModeTabContentsEvent.
 */
public final class NeoForgeCatalogAdapter {
    private final String modId;
    private final Map<String, BlockEntry> blockEntries = new LinkedHashMap<>();
    private final Map<String, OverlayHostSpec> blockHosts = new LinkedHashMap<>();
    private final Map<String, Supplier<Block>> blockSuppliers = new LinkedHashMap<>();
    private final Map<String, Supplier<Item>> itemSuppliers = new LinkedHashMap<>();
    private final Map<String, ItemEntry> itemEntries = new LinkedHashMap<>();
    private final CreativeTabPopulator tabPopulator;
    private WorldgenRegistry worldgen;
    private boolean registered = false;

    public NeoForgeCatalogAdapter(String modId) {
        this.modId = Objects.requireNonNull(modId, "modId");
        this.tabPopulator = new CreativeTabPopulator(modId);
    }

    public void registerCatalogs() {
        registerBlocks(BlockRegistry.all());
        registerItems(ItemRegistry.all());
    }

    public void registerBlocks(Collection<BlockEntry> entries) {
        entries.stream().filter(Objects::nonNull).forEach(this::registerBlock);
    }

    public void registerItems(Collection<ItemEntry> entries) {
        entries.stream().filter(Objects::nonNull).forEach(this::registerItem);
    }

    public void register(IEventBus bus) {
        bus.addListener(this::onRegisterEvent);
        registered = true;
    }

    private void onRegisterEvent(RegisterEvent event) {
        event.register(Registries.BLOCK, helper -> {
            for (Map.Entry<String, BlockEntry> e : blockEntries.entrySet()) {
                String variantId = e.getKey();
                BlockEntry entry = e.getValue();
                OverlayHostSpec host = blockHosts.get(variantId);
                Block block = createBlock(entry, host);
                blockSuppliers.put(variantId, () -> block);
                helper.register(blockKey(variantId), block);
            }
        });

        event.register(Registries.ITEM, helper -> {
            for (Map.Entry<String, BlockEntry> e : blockEntries.entrySet()) {
                String variantId = e.getKey();
                Block block = blockSuppliers.get(variantId).get();
                BlockItem blockItem = new BlockItem(block, defaultItemProperties(variantId));
                itemSuppliers.put(variantId, () -> blockItem);
                helper.register(itemKey(variantId), blockItem);
            }
            for (Map.Entry<String, ItemEntry> e : itemEntries.entrySet()) {
                String id = e.getKey();
                if (itemSuppliers.containsKey(id)) continue;
                Item item = createItem(e.getValue(), id);
                itemSuppliers.put(id, () -> item);
                helper.register(itemKey(id), item);
            }
            // Update creative tab populator with actual item suppliers after registration
            updateTabPopulator();
        });
    }

    private void updateTabPopulator() {
        // Re-register block items with actual suppliers
        for (Map.Entry<String, BlockEntry> e : blockEntries.entrySet()) {
            String variantId = e.getKey();
            BlockEntry entry = e.getValue();
            Supplier<? extends ItemLike> supplier = () -> {
                Supplier<Item> s = itemSuppliers.get(variantId);
                return s != null ? s.get() : null;
            };
            entry.getCreativeTabs().forEach(tab -> tabPopulator.add(tab, supplier));
        }
        for (Map.Entry<String, ItemEntry> e : itemEntries.entrySet()) {
            String id = e.getKey();
            Supplier<? extends ItemLike> supplier = () -> {
                Supplier<Item> s = itemSuppliers.get(id);
                return s != null ? s.get() : null;
            };
            e.getValue().tabs().forEach(tab -> tabPopulator.add(tab, supplier));
        }
    }

    public void registerWorldgen(IEventBus bus) {
        registerWorldgen(bus, null);
    }

    public void registerWorldgen(IEventBus bus, Function<BlockEntry, WorldgenSettings> provider) {
        if (worldgen == null) {
            List<RegisteredBlock> blocks = buildRegisteredBlocks();
            worldgen = new WorldgenRegistry(modId, blocks, provider);
        }
        worldgen.register(bus);
    }

    private List<RegisteredBlock> buildRegisteredBlocks() {
        return blockEntries.entrySet().stream().map(e -> {
            String variantId = e.getKey();
            return new RegisteredBlock(variantId, e.getValue(), blockHosts.get(variantId),
                    blockSuppliers.get(variantId), itemSuppliers.get(variantId));
        }).toList();
    }

    public void populateTabs(BuildCreativeModeTabContentsEvent event) {
        tabPopulator.populate(event);
    }

    public Optional<Supplier<Block>> block(String id) {
        return Optional.ofNullable(blockSuppliers.get(id));
    }

    public Optional<Supplier<Item>> blockItem(String id) {
        return Optional.ofNullable(itemSuppliers.get(id));
    }

    public Optional<Supplier<Item>> item(String id) {
        return Optional.ofNullable(itemSuppliers.get(id));
    }

    public Collection<Supplier<Block>> blocks() {
        return blockSuppliers.values();
    }

    public Collection<Supplier<Item>> items() {
        return itemSuppliers.values();
    }

    private void registerBlock(BlockEntry entry) {
        List<OverlayHostSpec> hosts = entry.getHosts();
        if (hosts == null || hosts.isEmpty()) {
            registerBlockVariant(entry, null);
            return;
        }
        hosts.forEach(host -> registerBlockVariant(entry, host));
    }

    private void registerBlockVariant(BlockEntry entry, OverlayHostSpec host) {
        String variantId = host == null ? entry.getId() : host.applyToName(entry.getId());
        if (blockEntries.containsKey(variantId)) {
            throw new IllegalStateException("Duplicate block registration for id " + variantId);
        }
        blockEntries.put(variantId, entry);
        blockHosts.put(variantId, host);
        entry.getCreativeTabs().forEach(tab -> tabPopulator.add(tab, () -> null));
    }

    private Block createBlock(BlockEntry entry, OverlayHostSpec host) {
        String blockId = host == null ? entry.getId() : host.applyToName(entry.getId());
        Block template = host != null ? resolveHostBlock(host) : resolveBaseBlock(entry.getBaseBlockId());
        // Use safeCopy instead of ofFullCopy to avoid copying state properties (like axis)
        // from the template that are incompatible with the target block type (e.g. DoorBlock).
        BlockBehaviour.Properties props = safeCopy(template)
                .strength(entry.getHardness(), entry.getResistance());
        if (entry.getToolTier() != ToolTier.NONE) {
            props = props.requiresCorrectToolForDrops();
        }
        Block block = switch (entry.getShape()) {
            case PILLAR -> new RotatedPillarBlock(props.setId(blockKey(blockId)));
            case SLAB -> new SlabBlock(props.setId(blockKey(blockId)));
            case STAIRS -> new StairBlock(Blocks.STONE.defaultBlockState(), props.setId(blockKey(blockId)));
            case WALL -> new WallBlock(props.setId(blockKey(blockId)));
            case FENCE -> new FenceBlock(props.setId(blockKey(blockId)));
            case FENCE_GATE -> new FenceGateBlock(WoodType.OAK, props.noOcclusion().setId(blockKey(blockId)));
            case DOOR -> new DoorBlock(BlockSetType.IRON, props.noOcclusion().setId(blockKey(blockId)));
            case TRAPDOOR -> new TrapDoorBlock(BlockSetType.IRON, props.noOcclusion().setId(blockKey(blockId)));
            case BUTTON -> new ButtonBlock(BlockSetType.STONE, 20, props.setId(blockKey(blockId)));
            case PRESSURE_PLATE -> new PressurePlateBlock(BlockSetType.STONE,
                    props.setId(blockKey(blockId)));
            case CUBE -> new Block(props.setId(blockKey(blockId)));
        };
        applyFlammability(block, entry);
        return block;
    }

    /**
     * Copies only the basic material/sound properties from a template block,
     * without copying its state definition (properties like axis, waterlevel, etc.).
     * This prevents crashes when the target block type differs from the template.
     */
    private BlockBehaviour.Properties safeCopy(Block template) {
        return BlockBehaviour.Properties.of()
                .destroyTime(template.defaultDestroyTime())
                .explosionResistance(template.getExplosionResistance())
                .sound(template.defaultBlockState().getSoundType())
                .friction(template.getFriction());
    }

    private Block resolveHostBlock(OverlayHostSpec host) {
        return resolveBlock(host.baseBlockId());
    }

    private Block resolveBaseBlock(String id) {
        return resolveBlock(id);
    }

    private Block resolveBlock(String id) {
        try {
            Identifier key = Identifier.parse(id);
            if (!BuiltInRegistries.BLOCK.containsKey(key)) {
                return Blocks.STONE;
            }
            Block block = BuiltInRegistries.BLOCK.getValue(key);
            return block == null || block == Blocks.AIR ? Blocks.STONE : block;
        } catch (Exception ignored) {
            return Blocks.STONE;
        }
    }

    private void applyFlammability(Block block, BlockEntry entry) {
    }

    private void registerItem(ItemEntry entry) {
        String id = entry.id();
        if (itemEntries.containsKey(id)) {
            return;
        }
        itemEntries.put(id, entry);
        entry.tabs().forEach(tab -> tabPopulator.add(tab, () -> null));
    }

    private Item createItem(ItemEntry entry, String id) {
        if (entry.weaponSpec() != null) {
            ItemEntry.WeaponSpec spec = entry.weaponSpec();
            ItemAttributeModifiers.Builder modifiers = ItemAttributeModifiers.builder();
            modifiers.add(
                    Attributes.ATTACK_DAMAGE,
                    new AttributeModifier(
                            resource("weapon_damage_" + id),
                            (double) spec.attackDamage(),
                            AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
            modifiers.add(
                    Attributes.ATTACK_SPEED,
                    new AttributeModifier(
                            resource("weapon_speed_" + id),
                            (double) spec.attackSpeed(),
                            AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND);
            int durability = durabilityFor(spec.tier());
            Item.Properties props = defaultItemProperties(id)
                    .attributes(modifiers.build());
            if (durability > 0) {
                props = props.durability(durability);
            }
            return new Item(props);
        }
        if (entry.food() != null) {
            FoodProperties.Builder food = new FoodProperties.Builder()
                    .nutrition(entry.food().nutrition())
                    .saturationModifier(entry.food().saturation());
            if (entry.food().alwaysEdible()) {
                food = food.alwaysEdible();
            }
            return new Item(defaultItemProperties(id).food(food.build()));
        }
        return new Item(defaultItemProperties(id));
    }

    private Item.Properties defaultItemProperties(String id) {
        return new Item.Properties().setId(itemKey(id));
    }

    private int durabilityFor(ToolTier tier) {
        return switch (tier) {
            case NONE -> 0;
            case STONE -> 131;
            case IRON -> 250;
            case DIAMOND -> 1561;
        };
    }

    private Identifier resource(String path) {
        return Identifier.fromNamespaceAndPath(modId, path);
    }

    private ResourceKey<Block> blockKey(String id) {
        return ResourceKey.create(Registries.BLOCK, namespaced(id));
    }

    private ResourceKey<Item> itemKey(String id) {
        return ResourceKey.create(Registries.ITEM, namespaced(id));
    }

    private Identifier namespaced(String id) {
        return Identifier.fromNamespaceAndPath(modId, id);
    }
}
