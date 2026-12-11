package net.picklejar.ignemadferrum.entity;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/** The mod's creatures: for now the bandit (and his spawn egg). */
public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, IgnemAdFerrum.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Bandit>> BANDIT = ENTITIES.register("bandit",
            () -> EntityType.Builder.of(Bandit::new, MobCategory.MONSTER).sized(0.6F, 1.8F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit"))));

    /** A spear in flight (see combat/SpearItem). */
    public static final DeferredHolder<EntityType<?>, EntityType<ThrownSpear>> THROWN_SPEAR = ENTITIES.register("thrown_spear",
            () -> EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F)
                    .clientTrackingRange(4).updateInterval(20)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "thrown_spear"))));

    /** Registered by DataCraft from the catalog (common: SpecialItems); a spawn egg's payload is its creature's id. */
    public static final DeferredItem<SpawnEggItem> BANDIT_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit_spawn_egg"));

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        dev.theroer.datacraft.neoforge.registry.ItemFactories.register("iaf:spawn_egg", (entry, properties) -> new SpawnEggItem(
                properties.spawnEgg(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(
                        Identifier.parse((String) entry.extras().payload())))));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(BANDIT.get(), Bandit.createAttributes().build()));
        // what human-shaped folk are made of: the recipes in the data packs
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddServerReloadListenersEvent event) ->
                event.addListener(NpcRecipes.Loader.ID, new NpcRecipes.Loader()));
        // bandits roam the open land by day as by night, a few at a time
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(BANDIT.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Bandit::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }
}
