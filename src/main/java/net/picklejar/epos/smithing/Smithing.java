package net.picklejar.epos.smithing;

import com.mojang.serialization.Codec;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.Map;
import java.util.Set;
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
import net.picklejar.epos.Epos;
import net.picklejar.epos.vat.VatBlock;
import net.picklejar.epos.equipment.EquipmentItem;
import net.picklejar.epos.handler.ServerState;

public final class Smithing {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Epos.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Heat>> HEAT =
            COMPONENTS.registerComponentType("heat", b -> b.persistent(Heat.CODEC).networkSynchronized(Heat.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> QUALITY =
            COMPONENTS.registerComponentType("quality", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WORK =
            COMPONENTS.registerComponentType("work", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> TONGS_HELD =
            COMPONENTS.registerComponentType("tongs_held", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> CHARGE =
            COMPONENTS.registerComponentType("charge", b -> b.persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> MOLTEN =
            COMPONENTS.registerComponentType("molten", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> CEMENTED =
            COMPONENTS.registerComponentType("cemented", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> FORM =
            COMPONENTS.registerComponentType("form", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ACTION =
            COMPONENTS.registerComponentType("action", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ORIGIN =
            COMPONENTS.registerComponentType("origin", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.Map<String, Float>>> FORMED =
            COMPONENTS.registerComponentType("formed", b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.FLOAT))
                    .networkSynchronized(ByteBufCodecs.map(java.util.HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT)));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.Map<String, Float>>> SHAPE =
            COMPONENTS.registerComponentType("shape", b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.FLOAT))
                    .networkSynchronized(ByteBufCodecs.map(java.util.HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT)));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> METAL =
            COMPONENTS.registerComponentType("metal", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WOVEN =
            COMPONENTS.registerComponentType("woven", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> WEAR =
            COMPONENTS.registerComponentType("wear", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> EDGE =
            COMPONENTS.registerComponentType("edge", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.List<Float>>> EDGE_PLACES =
            COMPONENTS.registerComponentType("edge_places", b -> b.persistent(Codec.FLOAT.listOf()).networkSynchronized(ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list())).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> BAG_FILL =
            COMPONENTS.registerComponentType("bag_fill", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.Map<String, Float>>> PART_WEAR =
            COMPONENTS.registerComponentType("part_wear", b -> b.persistent(Codec.unboundedMap(Codec.STRING, Codec.FLOAT))
                    .networkSynchronized(ByteBufCodecs.map(java.util.HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT)).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Float>> CRAFT =
            COMPONENTS.registerComponentType("craft", b -> b.persistent(Codec.FLOAT).networkSynchronized(ByteBufCodecs.FLOAT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.List<String>>> GUESSED =
            COMPONENTS.registerComponentType("guessed", b -> b.persistent(Codec.STRING.listOf()).networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> DICE =
            COMPONENTS.registerComponentType("dice", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PURITY =
            COMPONENTS.registerComponentType("purity", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> PAID =
            COMPONENTS.registerComponentType("paid", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> AMOUNT =
            COMPONENTS.registerComponentType("amount", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SHOWN =
            COMPONENTS.registerComponentType("shown", b -> b.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> COUNTED =
            COMPONENTS.registerComponentType("counted", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> BACK =
            COMPONENTS.registerComponentType("back", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FUR =
            COMPONENTS.registerComponentType("fur", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> GORGET =
            COMPONENTS.registerComponentType("gorget", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> REINFORCED =
            COMPONENTS.registerComponentType("reinforced", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> BELLY =
            COMPONENTS.registerComponentType("belly", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<java.util.Map<String, Fitted>>> FITTED =
            COMPONENTS.registerComponentType("fitted", b -> b.persistent(Fitted.CODEC).networkSynchronized(Fitted.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> MIRROR =
            COMPONENTS.registerComponentType("mirror", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> FACE =
            COMPONENTS.registerComponentType("face", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SHEATH_COVER =
            COMPONENTS.registerComponentType("sheath_cover", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SHEATH_WRAP =
            COMPONENTS.registerComponentType("sheath_wrap", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SHEATH_FITTINGS =
            COMPONENTS.registerComponentType("sheath_fittings", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> VISOR_UP =
            COMPONENTS.registerComponentType("visor_up", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> SHOULDERS =
            COMPONENTS.registerComponentType("shoulders", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> ELBOW =
            COMPONENTS.registerComponentType("elbow", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> KNEE =
            COMPONENTS.registerComponentType("knee", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CHEEKS =
            COMPONENTS.registerComponentType("cheeks", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> PLUME =
            COMPONENTS.registerComponentType("plume", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> NAILS =
            COMPONENTS.registerComponentType("nails", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CHAINED =
            COMPONENTS.registerComponentType("chained", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> LINING =
            COMPONENTS.registerComponentType("lining", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> EDGING =
            COMPONENTS.registerComponentType("edging", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Assembly>> ASSEMBLY =
            COMPONENTS.registerComponentType("assembly", b -> b.persistent(Assembly.CODEC).networkSynchronized(Assembly.STREAM_CODEC));


    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> STRIPPED =
            COMPONENTS.registerComponentType("stripped", b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Epos.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ForgeBlockEntity>> FORGE_ENTITY =
            BLOCK_ENTITIES.register("forge", () -> new BlockEntityType<>(ForgeBlockEntity::new, Set.of(block("forge"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AnvilBlockEntity>> ANVIL_ENTITY =
            BLOCK_ENTITIES.register("smithing_anvil", () -> new BlockEntityType<>(AnvilBlockEntity::new, Set.of(block("smithing_anvil"))));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AssemblyBenchBlockEntity>> BENCH_ENTITY =
            BLOCK_ENTITIES.register("assembly_bench", () -> new BlockEntityType<>(AssemblyBenchBlockEntity::new, Set.of(block("assembly_bench"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BloomeryBlockEntity>> BLOOMERY_ENTITY =
            BLOCK_ENTITIES.register("bloomery", () -> new BlockEntityType<>(BloomeryBlockEntity::new, Set.of(block("bloomery"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GrindstoneBlockEntity>> GRINDSTONE_ENTITY =
            BLOCK_ENTITIES.register("grindstone", () -> new BlockEntityType<>(GrindstoneBlockEntity::new, Set.of(block("grindstone"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MillstoneBlockEntity>> MILLSTONE_ENTITY =
            BLOCK_ENTITIES.register("millstone", () -> new BlockEntityType<>(MillstoneBlockEntity::new, Set.of(block("millstone"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrateBlockEntity>> CRATE_ENTITY =
            BLOCK_ENTITIES.register("bench_crate", () -> new BlockEntityType<>(CrateBlockEntity::new, Set.of(block("bench_crate"))));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FiberRackBlockEntity>> FIBER_RACK_ENTITY =
            BLOCK_ENTITIES.register("fiber_rack", () -> new BlockEntityType<>(FiberRackBlockEntity::new, Set.of(block("fiber_rack"))));
    private static final DeferredRegister<Identifier> STATS = DeferredRegister.create(Registries.CUSTOM_STAT, Epos.MODID);
    public static final DeferredHolder<Identifier, Identifier> ASSEMBLED = STATS.register("assembled", id -> id);

    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, Epos.MODID);
    public static final Supplier<MenuType<CrateMenu>> CRATE_MENU = MENUS.register("bench_crate",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new CrateMenu(id, inventory)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MouldBlockEntity>> MOULD_ENTITY =
            BLOCK_ENTITIES.register("ingot_mould", () -> new BlockEntityType<>(MouldBlockEntity::new, Set.of(block("ingot_mould"))));

    public static Consumer<BlockPos> openStation = pos -> { };

    public static volatile long clientNow;

    private Smithing() {
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(Epos.MODID, id));
    }

    public static void register(IEventBus modEventBus) {
        Assembly.rusted = Rust::rusted;
        COMPONENTS.register(modEventBus);
        Forging.register(modEventBus);
        SmithingTimers.register();
        GrassFiber.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        STATS.register(modEventBus);
        BlockFactories.register("epos:forge", (entry, properties) -> new ForgeBlock(properties));
        BlockFactories.register("epos:bellows", (entry, properties) -> new BellowsBlock(properties));
        BlockFactories.register("epos:smithing_anvil", (entry, properties) -> new AnvilBlock(properties));
        BlockFactories.register("epos:assembly_bench", (entry, properties) -> new AssemblyBenchBlock(properties));
        BlockFactories.register("epos:bloomery", (entry, properties) -> new BloomeryBlock(properties));
        BlockFactories.register("epos:ingot_mould", (entry, properties) -> new MouldBlock(properties));
        BlockFactories.register("epos:millstone", (entry, properties) -> new MillstoneBlock(properties));
        BlockFactories.register("epos:grindstone", (entry, properties) -> new GrindstoneBlock(properties));
        BlockFactories.register("epos:bench_crate", (entry, properties) -> new CrateBlock(properties));
        BlockFactories.register("epos:work_frame", (entry, properties) -> new net.picklejar.epos.craft.WorkFrameBlock(entry.id(), properties));
        BlockFactories.register("epos:fiber_rack", (entry, properties) -> new FiberRackBlock(properties));
        ItemFactories.register("epos:modular_tool", (entry, properties) -> new ModularTools.ModularToolItem(properties));
        ItemFactories.register("epos:bow", (entry, properties) -> new Bows.Bow(properties));
        ItemFactories.register("epos:crossbow", (entry, properties) -> new Bows.Crossbow(properties));
        ItemFactories.register("epos:crucible", (entry, properties) -> new Crucibles.CrucibleItem(
                properties, entry.id().contains("cementation"), entry.id().contains("ceramic")));
        ItemFactories.register("epos:tongs", (entry, properties) -> new TongsItem(properties));
        ItemFactories.register("epos:drawplate", (entry, properties) -> new Drawing.Plate(properties));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> SmithingSync.loaders().forEach(event::addListener));
        SmithingSync.register();
        TongsItem.register();
        AssemblyGuess.register();
        net.picklejar.epos.knowledge.Knowledge.generated(ModularTools::combos);
        net.picklejar.epos.knowledge.Knowledge.generated(Shaping::forgingIds);
        NeoForge.EVENT_BUS.addListener(Smithing::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Smithing::onPickup);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Smithing::onClickStation);
        NeoForge.EVENT_BUS.addListener(Smithing::onUseItemAtStation);
        NeoForge.EVENT_BUS.addListener(Smithing::onEntityTick);
        Strikes.register();
        Batches.register(modEventBus);
        Stations.register();
    }

    public static void tell(Player player, String key) {
        player.sendOverlayMessage(Component.translatable(key));
    }

    public static boolean at(Player player, BlockPos station) {
        if (player.level().isClientSide()) {
            return station.equals(clientStation);
        }
        return Stations.at(player, station);
    }

    public static volatile BlockPos clientStation;

    public static void burn(Player player) {
        if (player.level() instanceof ServerLevel server) {
            player.hurtServer(server, player.damageSources().hotFloor(), 2.0F);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.4F);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 10 != 0) {
            return;
        }
        long now = player.level().getGameTime();
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            Heat.forget(stack, now);
            if (!player.isCreative() && Heat.burns(stack, now)) {
                inventory.setItem(i, ItemStack.EMPTY);
                player.drop(stack, true);
                burn(player);
            }
        }
    }

    private static final Map<String, Long> STATION_CLICK = ServerState.perServer(new ConcurrentHashMap<>());

    static boolean station(Block block) {
        return block instanceof ForgeBlock || block instanceof AssemblyBenchBlock || block instanceof AnvilBlock
                || block instanceof VatBlock || block instanceof CrateBlock || block instanceof BloomeryBlock;
    }

    private static String clickKey(Player player) {
        return player.getUUID() + (player.level().isClientSide() ? ":c" : ":s");
    }

    public static void forgetClicks() {
        STATION_CLICK.keySet().removeIf(key -> key.endsWith(":c"));
    }

    private static void onClickStation(PlayerInteractEvent.RightClickBlock event) {
        if (station(event.getLevel().getBlockState(event.getPos()).getBlock())) {
            STATION_CLICK.put(clickKey(event.getEntity()), event.getLevel().getGameTime());
        }
    }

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

    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        var entity = event.getItemEntity();
        if (!Heat.burns(entity.getItem(), entity.level().getGameTime())) {
            return;
        }
        event.setCanPickup(TriState.FALSE);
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
            entity.setItem(cooled);
        } else if (entity.tickCount % 40 == 0) {
            ItemStack cooled = entity.getItem().copy();
            Heat.set(cooled, Heat.AIR + (t - Heat.AIR) * (float) Math.exp(-80.0 / 4800.0), now);
            entity.setItem(cooled);
        }
    }

    public static void describe(ItemStack stack, Consumer<Component> tooltip, boolean advanced) {
        MailWork.describe(stack, tooltip);
        if (!ModularTools.isTool(stack)) {
            Stringing.describe(stack, tooltip);
        }
        if (stack.has(HEAT.get())) {
            float t = Heat.of(stack, clientNow);
            int stage = Heat.stage(t);
            if (stage > 0) {
                int filled = Math.min(10, Math.round(t / 150));
                var line = Component.translatable("smithing.epos.heat." + stage).withColor(Heat.STAGE_COLOUR[stage])
                        .append(Component.literal(" " + "▌".repeat(filled)).withColor(Heat.STAGE_COLOUR[stage]))
                        .append(Component.literal("▌".repeat(10 - filled)).withColor(0x404040));
                if (advanced) {
                    line.append(Component.literal("  " + Math.round(t) + " °C").withColor(0x808080));
                }
                tooltip.accept(line);
            }
        }
        int metal = Amounts.one(stack);
        if (metal > 0 && (Metals.of(stack) != null || Crucibles.melts(stack))) {
            int whole = Amounts.base(stack);
            tooltip.accept((metal < whole && !stack.has(ORIGIN.get()) ? Component.translatable("smithing.epos.metal_of", metal, whole)
                    : Component.translatable("smithing.epos.metal", metal)).withColor(0xA0A0A0));
        }
        int purity = metal > 0 ? Forging.purity(stack) : 0;
        if (purity != 0) {
            tooltip.accept(Component.translatable(purity < 0 ? "smithing.epos.purity_dirty" : "smithing.epos.purity_clean").withColor(purity < 0 ? 0xA0603A : 0x7AB06A));
        }
        if (stack.has(QUALITY.get()) && !ModularTools.isTool(stack)) {
            tooltip.accept(Component.translatable("smithing.epos.tooltip_quality", Quality.name(Quality.of(stack)), Quality.of(stack)));
        }
    }
}
