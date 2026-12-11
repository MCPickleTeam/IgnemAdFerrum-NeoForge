package net.picklejar.ignemadferrum.smithing;

import com.mojang.serialization.Codec;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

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
    /** How far a piece has been worked on the anvil. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WORK =
            COMPONENTS.registerComponentType("work", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> TONGS_HELD =
            COMPONENTS.registerComponentType("tongs_held", b -> b.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));

    /** What a crucible holds, whether it is molten, how far its iron has cemented. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<net.minecraft.world.item.component.ItemContainerContents>> CHARGE =
            COMPONENTS.registerComponentType("charge", b -> b.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
                    .networkSynchronized(net.minecraft.world.item.component.ItemContainerContents.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> MOLTEN =
            COMPONENTS.registerComponentType("molten", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> CEMENTED =
            COMPONENTS.registerComponentType("cemented", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));

    /** The form picked for a piece on the anvil (AnvilWork). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> FORM =
            COMPONENTS.registerComponentType("form", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** Mail: the metal of rings, sheets and garments woven of them (iron, steel). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> METAL =
            COMPONENTS.registerComponentType("metal", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    /** Mail: how many rows of a sheet are woven. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WOVEN =
            COMPONENTS.registerComponentType("woven", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    /** A head part taken off a worn tool: how worn it is (0..1); re-forging takes it away. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WEAR =
            COMPONENTS.registerComponentType("wear", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    /** Plate armour: how it was made: "shaped" (parts shaped on the anvil) or "riveted" (armour plates on leather). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> CONSTRUCTION =
            COMPONENTS.registerComponentType("construction", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    /** Plate armour: the metal of the nails it is riveted with; whether it has mail at the joints. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> NAILS =
            COMPONENTS.registerComponentType("nails", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CHAINED =
            COMPONENTS.registerComponentType("chained", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    /** Mail: the lining sewn in (wool) and the edging round it (leather), if any. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> LINING =
            COMPONENTS.registerComponentType("lining", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> EDGING =
            COMPONENTS.registerComponentType("edging", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    /** A modular tool's modules (ModularTools): each a module key, which is also the model shown for it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HEAD_LEFT =
            COMPONENTS.registerComponentType("head_left", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HEAD_RIGHT =
            COMPONENTS.registerComponentType("head_right", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> HANDLE =
            COMPONENTS.registerComponentType("handle", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> WRAP =
            COMPONENTS.registerComponentType("wrap", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    /** rust on a metal part (a blade, a head, a guard): looks it, wears quicker, hits softer. re-forging takes it off */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> RUSTED =
            COMPONENTS.registerComponentType("rusted", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    /** which of a tool's metal parts are rusty (the model reads these two) */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> HEAD_RUST =
            COMPONENTS.registerComponentType("head_rust", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GUARD_RUST =
            COMPONENTS.registerComponentType("guard_rust", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** Old armour whose fittings have been taken off at the bench (Salvage). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> STRIPPED =
            COMPONENTS.registerComponentType("stripped", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> GUARD =
            COMPONENTS.registerComponentType("guard", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BINDING =
            COMPONENTS.registerComponentType("binding", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    /** Each part's own quality in a modular tool, by its slot (kept when it is taken off). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.Map<String, Integer>>> PART_QUALITY =
            COMPONENTS.registerComponentType("part_quality", b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.INT))
                    .networkSynchronized(ByteBufCodecs.map(java.util.HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT)));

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
    private static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.MENU, IgnemAdFerrum.MODID);
    /** The crate's places over the smith's things. */
    public static final java.util.function.Supplier<net.minecraft.world.inventory.MenuType<CrateMenu>> CRATE_MENU = MENUS.register("bench_crate",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create((id, inventory, buffer) -> new CrateMenu(id, inventory)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MouldBlockEntity>> MOULD_ENTITY =
            BLOCK_ENTITIES.register("ingot_mould", () -> new BlockEntityType<>(MouldBlockEntity::new, Set.of(block("ingot_mould"))));

    /** Steps up to a station (an anvil, the assembly bench) on the client (set by the client; nothing on a server). */
    public static java.util.function.Consumer<net.minecraft.core.BlockPos> openStation = pos -> { };

    /** The client's game time, for tooltips (set by the client each tick). */
    public static volatile long clientNow;

    private Smithing() {
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        SmithingTimers.register();
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:forge", (entry, properties) -> new ForgeBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:bellows", (entry, properties) -> new BellowsBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:smithing_anvil", (entry, properties) -> new AnvilBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:assembly_bench", (entry, properties) -> new AssemblyBenchBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:quench_tub", (entry, properties) -> new QuenchTubBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:bloomery", (entry, properties) -> new BloomeryBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:ingot_mould", (entry, properties) -> new MouldBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:millstone", (entry, properties) -> new MillstoneBlock(properties));
        dev.theroer.datacraft.neoforge.registry.BlockFactories.register("iaf:bench_crate", (entry, properties) -> new CrateBlock(properties));
        dev.theroer.datacraft.neoforge.registry.ItemFactories.register("iaf:modular_tool", (entry, properties) -> new ModularTools.ModularToolItem(properties));
        dev.theroer.datacraft.neoforge.registry.ItemFactories.register("iaf:crucible", (entry, properties) -> new Crucibles.CrucibleItem(
                properties, entry.id().contains("cementation"), entry.id().contains("ceramic")));
        dev.theroer.datacraft.neoforge.registry.ItemFactories.register("iaf:tongs", (entry, properties) -> new TongsItem(properties));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> {
            event.addListener(Metals.Loader.ID, new Metals.Loader());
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
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, Smithing::onClickStation);
        NeoForge.EVENT_BUS.addListener(Smithing::onUseItemAtStation);
        NeoForge.EVENT_BUS.addListener(Smithing::onEntityTick);
        Strikes.register();
    }

    public static void tell(Player player, String key) {
        player.sendOverlayMessage(Component.translatable(key));
    }

    /** The station each player works at (stepped up to it), by the client's word (StationC2S). */
    private static final java.util.Map<java.util.UUID, net.minecraft.core.BlockPos> STATIONS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void setStation(Player player, net.minecraft.core.BlockPos station) {
        if (station == null) {
            STATIONS.remove(player.getUUID());
        } else {
            STATIONS.put(player.getUUID(), station.immutable());
        }
    }

    /** Whether a player works at this station now (on a client: as the client sees itself). */
    public static boolean at(Player player, net.minecraft.core.BlockPos station) {
        if (player.level().isClientSide()) {
            return station.equals(clientStation);
        }
        return station.equals(STATIONS.get(player.getUUID()));
    }

    /** The station this client's player works at (set by the client), or null. */
    public static volatile net.minecraft.core.BlockPos clientStation;

    /** Hot iron in a bare hand. */
    public static void burn(Player player) {
        player.hurt(player.damageSources().hotFloor(), 2.0F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.4F);
        tell(player, "smithing.iaf.burnt");
    }

    /** Hot metal carried without tongs burns and is dropped. */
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

    /** When each player last clicked a smith's station (game time, by side): the thing's own use that follows is not done. */
    private static final java.util.Map<String, Long> STATION_CLICK = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean station(net.minecraft.world.level.block.Block block) {
        return block instanceof ForgeBlock || block instanceof AssemblyBenchBlock || block instanceof AnvilBlock
                || block instanceof QuenchTubBlock || block instanceof CrateBlock || block instanceof BloomeryBlock;
    }

    private static String clickKey(net.minecraft.world.entity.player.Player player) {
        return player.getUUID() + (player.level().isClientSide() ? "c" : "s");
    }

    /** A click on a station, noted (the use of the item in hand that the game sends after it is then not done). */
    private static void onClickStation(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (station(event.getLevel().getBlockState(event.getPos()).getBlock())) {
            STATION_CLICK.put(clickKey(event.getEntity()), event.getLevel().getGameTime());
        }
    }

    /**
     * A thing that is put on (armour, clothing) used on a smith's station is laid there, not put on: the station takes
     * the click (its timer, its own use), and the thing's own use (to wear it), which the game tries after, is not done.
     */
    private static void onUseItemAtStation(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        var player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!stack.has(net.minecraft.core.component.DataComponents.EQUIPPABLE)
                && !(stack.getItem() instanceof net.picklejar.ignemadferrum.equipment.EquipmentItem)) {
            return;
        }
        Long clicked = STATION_CLICK.get(clickKey(player));
        if (clicked != null && player.level().getGameTime() - clicked <= 1) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        }
    }

    /** Hot metal on the ground cannot be picked up by hand. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        var entity = event.getItemEntity();
        if (!Heat.burns(entity.getItem(), entity.level().getGameTime())) {
            return;
        }
        event.setCanPickup(TriState.FALSE);
        // empty tongs in either hand take it up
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

    /** Hot metal on the ground cools faster than in the tongs (half as fast again), and at once in water, hissing. */
    private static void onEntityTick(net.neoforged.neoforge.event.tick.EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity entity) || entity.level().isClientSide()
                || entity.tickCount % 10 != 0 || !entity.getItem().has(HEAT.get())) {
            return;
        }
        long now = entity.level().getGameTime();
        float t = Heat.of(entity.getItem(), now);
        if (entity.isInWater()) {
            if (t > 100) {
                entity.level().playSound(null, entity.blockPosition(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.7F, 1.2F);
                ((net.minecraft.server.level.ServerLevel) entity.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        entity.getX(), entity.getY() + 0.3, entity.getZ(), 6, 0.1, 0.1, 0.1, 0.02);
            }
            ItemStack cooled = entity.getItem().copy();
            Heat.set(cooled, Heat.AIR, now);
            entity.setItem(cooled);                            // told to clients, so its glow goes out
        } else {
            ItemStack cooled = entity.getItem().copy();
            Heat.set(cooled, Heat.AIR + (t - Heat.AIR) * (float) Math.exp(-20.0 / 4800.0), now);
            entity.setItem(cooled);
        }
    }

    /**
     * The heat (its stage by colour and a bar of ten, the degrees too with advanced tooltips) and the quality of a
     * piece, for its tooltip.
     */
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
