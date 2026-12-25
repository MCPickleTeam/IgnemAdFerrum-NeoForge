package net.picklejar.ignemadferrum.fire;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public final class Hearths {
    public record Fuel(String what, int size, int burnTicks) {
        boolean matches(ItemStack stack) {
            return what.startsWith("#")
                    ? stack.is(TagKey.create(Registries.ITEM, Identifier.parse(what.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(what);
        }
    }

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, IgnemAdFerrum.MODID);
    public static final Supplier<net.minecraft.core.component.DataComponentType<Integer>> DONENESS =
            COMPONENTS.registerComponentType("doneness", builder -> builder.persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT));
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IgnemAdFerrum.MODID);
    public static final Supplier<BlockEntityType<HearthBlockEntity>> HEARTH_ENTITY =
            ENTITIES.register("hearth", () -> new BlockEntityType<>(HearthBlockEntity::new, Set.of(block("brushwood"))));
    private static volatile List<Fuel> fuels = List.of();
    public static volatile int capacity = 16;
    private static final int EMBER_LIGHT = 5;

    private Hearths() {
    }

    public static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static void registerFactories() {
        BlockFactories.register("iaf:hearth", (entry, properties) -> new HearthBlock(properties.noOcclusion().lightLevel(state -> state.getValue(HearthBlock.LIT) ? ModConfigs.getInstall().getHearthLight() : state.getValue(HearthBlock.EMBERS) ? EMBER_LIGHT : 0)));
        BlockFactories.register("iaf:ash_layer", (entry, properties) -> new AshLayerBlock(properties.noOcclusion()));
        ItemFactories.register("iaf:fire_drill", (entry, properties) -> new FireDrillItem(properties));
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hearth_fuel"), new Loader()));
    }

    public static Fuel fuel(ItemStack stack) {
        for (Fuel fuel : fuels) {
            if (fuel.matches(stack)) {
                return fuel;
            }
        }
        return null;
    }

    static final class Loader extends SimplePreparableReloadListener<List<Fuel>> {
        @Override
        protected List<Fuel> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Fuel> found = new ArrayList<>();
            resources.listResources("iaf_hearth/fuel", path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    int size = json.has("size") ? json.get("size").getAsInt() : 1;
                    int burn = json.has("burn_seconds") ? json.get("burn_seconds").getAsInt() * 20 : 600;
                    JsonElement items = json.get("items");
                    if (items.isJsonArray()) {
                        items.getAsJsonArray().forEach(one -> found.add(new Fuel(one.getAsString(), size, burn)));
                    } else {
                        found.add(new Fuel(items.getAsString(), size, burn));
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad hearth fuel " + file + ": " + exception.getMessage());
                }
            });
            found.sort((a, b) -> Boolean.compare(a.what().startsWith("#"), b.what().startsWith("#")));
            return found;
        }

        @Override
        protected void apply(List<Fuel> loaded, ResourceManager resources, ProfilerFiller profiler) {
            fuels = List.copyOf(loaded);
        }
    }
}
