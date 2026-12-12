package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.Codec;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;

/**
 * Smithing in the world, as in Kingdom Come (see docs/SMITHING.md): the forge and its bellows, tongs, the anvil and the
 * hammer, metal that is hot and cools, and how well it was worked. The blocks and the tongs are in the catalog
 * (common: SmithingBlocks, SpecialItems), made by the factories here; metals and what the anvil makes are data.
 */
public final class Smithing {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, IgnemAdFerrum.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Heat>> HEAT =
            COMPONENTS.registerComponentType("heat", b -> b.persistent(Heat.CODEC).networkSynchronized(Heat.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> QUALITY =
            COMPONENTS.registerComponentType("quality", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    // anvil progress
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WORK =
            COMPONENTS.registerComponentType("work", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> TONGS_HELD =
            COMPONENTS.registerComponentType("tongs_held", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    // crucible: contents, molten, cementation
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> CHARGE =
            COMPONENTS.registerComponentType("charge", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> MOLTEN =
            COMPONENTS.registerComponentType("molten", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> CEMENTED =
            COMPONENTS.registerComponentType("cemented", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));

    // form picked (AnvilWork)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> FORM =
            COMPONENTS.registerComponentType("form", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    // mail metal
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> METAL =
            COMPONENTS.registerComponentType("metal", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    // rows woven
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WOVEN =
            COMPONENTS.registerComponentType("woven", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    // head off a worn tool: wear 0..1, reforge clears
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WEAR =
            COMPONENTS.registerComponentType("wear", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    // plate made "shaped" (anvil parts) or "riveted" (plates on leather)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> CONSTRUCTION =
            COMPONENTS.registerComponentType("construction", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    // nail metal and mail at joints
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> NAILS =
            COMPONENTS.registerComponentType("nails", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CHAINED =
            COMPONENTS.registerComponentType("chained", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    // lining (wool) and edging (leather)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> LINING =
            COMPONENTS.registerComponentType("lining", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> EDGING =
            COMPONENTS.registerComponentType("edging", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    // module keys (= model names)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HEAD_LEFT =
            COMPONENTS.registerComponentType("head_left", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HEAD_RIGHT =
            COMPONENTS.registerComponentType("head_right", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HANDLE =
            COMPONENTS.registerComponentType("handle", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> WRAP =
            COMPONENTS.registerComponentType("wrap", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    // rust on blade/head/guard: looks it, wears faster, hits softer. reforge removes
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> RUSTED =
            COMPONENTS.registerComponentType("rusted", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    // which parts rusty (model reads these)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> HEAD_RUST =
            COMPONENTS.registerComponentType("head_rust", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GUARD_RUST =
            COMPONENTS.registerComponentType("guard_rust", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    // fittings taken off (Salvage)
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> STRIPPED =
            COMPONENTS.registerComponentType("stripped", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> GUARD =
            COMPONENTS.registerComponentType("guard", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BINDING =
            COMPONENTS.registerComponentType("binding", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    // part qualities by slot, kept on take off
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Map<String, Integer>>> PART_QUALITY =
            COMPONENTS.registerComponentType("part_quality", b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT))
                    .networkSynchronized(ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT)));

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IgnemAdFerrum.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ForgeBlockEntity>> FORGE_ENTITY =
            BLOCK_ENTITIES.register("forge", () -> new BlockEntityType<>(ForgeBlockEntity::new, Set.of(block("forge"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnvilBlockEntity>> ANVIL_ENTITY =
            BLOCK_ENTITIES.register("smithing_anvil", () -> new BlockEntityType<>(AnvilBlockEntity::new, Set.of(block("smithing_anvil"))));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AssemblyBenchBlockEntity>> BENCH_ENTITY =
            BLOCK_ENTITIES.register("assembly_bench", () -> new BlockEntityType<>(AssemblyBenchBlockEntity::new, Set.of(block("assembly_bench"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BloomeryBlockEntity>> BLOOMERY_ENTITY =
            BLOCK_ENTITIES.register("bloomery", () -> new BlockEntityType<>(BloomeryBlockEntity::new, Set.of(block("bloomery"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MillstoneBlockEntity>> MILLSTONE_ENTITY =
            BLOCK_ENTITIES.register("millstone", () -> new BlockEntityType<>(MillstoneBlockEntity::new, Set.of(block("millstone"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrateBlockEntity>> CRATE_ENTITY =
            BLOCK_ENTITIES.register("bench_crate", () -> new BlockEntityType<>(CrateBlockEntity::new, Set.of(block("bench_crate"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FiberRackBlockEntity>> FIBER_RACK_ENTITY =
            BLOCK_ENTITIES.register("fiber_rack", () -> new BlockEntityType<>(FiberRackBlockEntity::new, Set.of(block("fiber_rack"))));
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, IgnemAdFerrum.MODID);
    // crate slots over the smiths stuff
    public static final Supplier<MenuType<CrateMenu>> CRATE_MENU = MENUS.register("bench_crate",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new CrateMenu(id, inventory)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MouldBlockEntity>> MOULD_ENTITY =
            BLOCK_ENTITIES.register("ingot_mould", () -> new BlockEntityType<>(MouldBlockEntity::new, Set.of(block("ingot_mould"))));

    // client only, nothing on server
    public static Consumer<BlockPos> openStation = pos -> { };

    // client time for tooltips
    public static volatile long clientNow;

    private Smithing() {
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        SmithingTimers.register();
        GrassFiber.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        BlockFactories.register("iaf:forge", (entry, properties) -> new ForgeBlock(properties));
        BlockFactories.register("iaf:bellows", (entry, properties) -> new BellowsBlock(properties));
        BlockFactories.register("iaf:smithing_anvil", (entry, properties) -> new AnvilBlock(properties));
        BlockFactories.register("iaf:assembly_bench", (entry, properties) -> new AssemblyBenchBlock(properties));
        BlockFactories.register("iaf:quench_tub", (entry, properties) -> new QuenchTubBlock(properties));
        BlockFactories.register("iaf:bloomery", (entry, properties) -> new BloomeryBlock(properties));
        BlockFactories.register("iaf:ingot_mould", (entry, properties) -> new MouldBlock(properties));
        BlockFactories.register("iaf:millstone", (entry, properties) -> new MillstoneBlock(properties));
        BlockFactories.register("iaf:bench_crate", (entry, properties) -> new CrateBlock(properties));
        BlockFactories.register("iaf:fiber_rack", (entry, properties) -> new FiberRackBlock(properties));
        ItemFactories.register("iaf:modular_tool", (entry, properties) -> new ModularTools.ModularToolItem(properties));
        ItemFactories.register("iaf:crucible", (entry, properties) -> new Crucibles.CrucibleItem(
                properties, entry.id().contains("cementation"), entry.id().contains("ceramic")));
        ItemFactories.register("iaf:tongs", (entry, properties) -> new TongsItem(properties));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> {
            event.addListener(Metals.Loader.ID, new Metals.Loader());
            event.addListener(HeadKinds.Loader.ID, new HeadKinds.Loader());
            event.addListener(AnvilWork.Loader.ID, new AnvilWork.Loader());
            event.addListener(Crushing.Loader.ID, new Crushing.Loader());
            event.addListener(BloomeryBlockEntity.Loader.ID, new BloomeryBlockEntity.Loader());
            event.addListener(Crucibles.MeltLoader.ID, new Crucibles.MeltLoader());
            event.addListener(Crucibles.CementLoader.ID, new Crucibles.CementLoader());
            event.addListener(Crucibles.AlloyLoader.ID, new Crucibles.AlloyLoader());
            event.addListener(Milling.Loader.ID, new Milling.Loader());
            event.addListener(ModularTools.ModuleLoader.ID, new ModularTools.ModuleLoader());
            event.addListener(ModularTools.MaterialLoader.ID, new ModularTools.MaterialLoader());
        });
        NeoForge.EVENT_BUS.addListener(Smithing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Smithing::onPickup);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Smithing::onClickStation);
        NeoForge.EVENT_BUS.addListener(Smithing::onUseItemAtStation);
        NeoForge.EVENT_BUS.addListener(Smithing::onEntityTick);
        Strikes.register();
    }

    public static void tell(Player player, String key) {
        player.sendOverlayMessage(Component.translatable(key));
    }

    // station each player works at, by the clients word (StationC2S)
    private static final Map<UUID, BlockPos> STATIONS = new ConcurrentHashMap<>();

    public static void setStation(Player player, BlockPos station) {
        if (station == null) {
            STATIONS.remove(player.getUUID());
        } else {
            STATIONS.put(player.getUUID(), station.immutable());
        }
    }

    public static boolean at(Player player, BlockPos station) {
        if (player.level().isClientSide()) {
            return station.equals(clientStation);
        }
        return station.equals(STATIONS.get(player.getUUID()));
    }

    public static volatile BlockPos clientStation;

    // hot iron bare hand
    public static void burn(Player player) {
        if (player.level() instanceof ServerLevel server) {
            player.hurtServer(server, player.damageSources().hotFloor(), 2.0F);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.4F);
        tell(player, "smithing.iaf.burnt");
    }

    // hot metal without tongs burns and drops
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0 || player.isCreative()) {
            return;
        }
        long now = player.level().getGameTime();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && Heat.burns(stack, now)) {
                inventory.setItem(i, ItemStack.EMPTY);
                player.drop(stack, true);
                burn(player);
            }
        }
    }

    // last station click per player and side, the item use right after gets skipped
    private static final Map<String, Long> STATION_CLICK = new ConcurrentHashMap<>();

    private static boolean station(Block block) {
        return block instanceof ForgeBlock || block instanceof AssemblyBenchBlock || block instanceof AnvilBlock
                || block instanceof QuenchTubBlock || block instanceof CrateBlock || block instanceof BloomeryBlock;
    }

    private static String clickKey(Player player) {
        return player.getUUID() + (player.level().isClientSide() ? "c" : "s");
    }

    private static void onClickStation(PlayerInteractEvent.RightClickBlock event) {
        if (station(event.getLevel().getBlockState(event.getPos()).getBlock())) {
            STATION_CLICK.put(clickKey(event.getEntity()), event.getLevel().getGameTime());
        }
    }

    // wearables used on a station get laid there not worn. station takes the click,
    // the wear use mc tries after is skipped
    private static void onUseItemAtStation(PlayerInteractEvent.RightClickItem event) {
        var player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!stack.has(DataComponents.EQUIPPABLE)
                && !(stack.getItem() instanceof EquipmentItem)) {
            return;
        }
        Long clicked = STATION_CLICK.get(clickKey(player));
        if (clicked != null && player.level().getGameTime() - clicked <= 1) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    // hot metal on the ground, no hands
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        var entity = event.getItemEntity();
        if (!Heat.burns(entity.getItem(), entity.level().getGameTime())) {
            return;
        }
        event.setCanPickup(TriState.FALSE);
        // empty tongs pick it up
        Player player = event.getPlayer();
        for (ItemStack tongs : new ItemStack[] {player.getMainHandItem(), player.getOffhandItem()}) {
            if (tongs.getItem() instanceof TongsItem && TongsItem.held(tongs).isEmpty() && !entity.level().isClientSide()) {
                TongsItem.hold(tongs, entity.getItem().split(1));
                if (entity.getItem().isEmpty()) {
                    entity.discard();
                }
                entity.level().playSound(null, player.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.6F, 1.2F);
                return;
            }
        }
    }

    // cools faster on ground (1.5x), instantly in water with a hiss
    private static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ItemEntity entity) || entity.level().isClientSide()
                || entity.tickCount % 10 != 0 || !entity.getItem().has(HEAT.get())) {
            return;
        }
        long now = entity.level().getGameTime();
        float t = Heat.of(entity.getItem(), now);
        if (entity.isInWater()) {
            if (t > 100) {
                entity.level().playSound(null, entity.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
                ((ServerLevel) entity.level()).sendParticles(ParticleTypes.CLOUD,
                        entity.getX(), entity.getY() + 0.3, entity.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
            }
            ItemStack cooled = entity.getItem().copy();
            Heat.set(cooled, Heat.AIR, now);
            entity.setItem(cooled);  // synced so the glow goes out
        } else {
            ItemStack cooled = entity.getItem().copy();
            Heat.set(cooled, Heat.AIR + (t - Heat.AIR) * (float) Math.exp(-20.0 / 4800.0), now);
            entity.setItem(cooled);
        }
    }

    // tooltip: heat (stage by colour, 10 pips, degrees with advanced) and quality
    public static void describe(ItemStack stack, Consumer<Component> tooltip, boolean advanced) {
        MailWork.describe(stack, tooltip);
        if (stack.has(HEAT.get())) {
            float t = Heat.of(stack, clientNow);
            int stage = Heat.stage(t);
            if (stage > 0) {
                int filled = Math.min(10, Math.round(t / 150));
                var line = Component.translatable("smithing.iaf.heat." + stage).withColor(Heat.STAGE_COLOUR[stage])
                        .append(Component.literal(" " + "▌".repeat(filled)).withColor(Heat.STAGE_COLOUR[stage]))
                        .append(Component.literal("▌".repeat(10 - filled)).withColor(0x404040));
                if (advanced) {
                    line.append(Component.literal("  " + Math.round(t) + " °C").withColor(0x808080));
                }
                tooltip.accept(line);
            }
        }
        if (stack.has(QUALITY.get())) {
            tooltip.accept(Component.translatable("smithing.iaf.tooltip_quality", Quality.name(Quality.of(stack)), Quality.of(stack)));
        }
    }
}
