package net.picklejar.ignemadferrum.entity;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.furniture.Seat;

public final class ModEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, IgnemAdFerrum.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Person>> PERSON = ENTITIES.register("person",
            () -> EntityType.Builder.of(Person::new, MobCategory.MONSTER).sized(0.6F, 1.8F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "person"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Cancer>> CANCER = ENTITIES.register("cancer",
            () -> EntityType.Builder.of(Cancer::new, MobCategory.CREATURE).sized(0.7F, 0.5F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "cancer"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Bolotnyk>> BOLOTNYK = ENTITIES.register("bolotnyk",
            () -> EntityType.Builder.of(Bolotnyk::new, MobCategory.MONSTER).sized(1.3F, 0.9F).clientTrackingRange(8)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bolotnyk"))));

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownSpear>> THROWN_SPEAR = ENTITIES.register("thrown_spear",
            () -> EntityType.Builder.<ThrownSpear>of(ThrownSpear::new, MobCategory.MISC).noLootTable().sized(0.5F, 0.5F)
                    .clientTrackingRange(4).updateInterval(20)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "thrown_spear"))));

    public static final DeferredHolder<EntityType<?>, EntityType<Seat>> SEAT = ENTITIES.register("seat",
            () -> EntityType.Builder.<Seat>of(Seat::new, MobCategory.MISC).noLootTable().noSummon().fireImmune().sized(0.0F, 0.0F)
                    .clientTrackingRange(8).build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "seat"))));

    public static final DeferredItem<SpawnEggItem> BANDIT_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit_spawn_egg"));
    public static final DeferredItem<SpawnEggItem> CANCER_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "cancer_spawn_egg"));
    public static final DeferredItem<SpawnEggItem> BOLOTNYK_SPAWN_EGG =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bolotnyk_spawn_egg"));

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        BuiltInRegistries.ENTITY_TYPE.addAlias(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit"), Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "person"));
        ItemFactories.register("iaf:npc_egg", (entry, properties) -> {
            net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
            tag.putString("iaf_kind", (String) entry.extras().payload());
            return new SpawnEggItem(properties.spawnEgg(PERSON.get()).component(net.minecraft.core.component.DataComponents.ENTITY_DATA,
                    net.minecraft.world.item.component.TypedEntityData.of(PERSON.get(), tag)));
        });
        ItemFactories.register("iaf:spawn_egg", (entry, properties) -> new SpawnEggItem(
                properties.spawnEgg(BuiltInRegistries.ENTITY_TYPE.getValue(
                        Identifier.parse((String) entry.extras().payload())))));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(PERSON.get(), Person.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(CANCER.get(), Cancer.createAttributes().build()));
        modEventBus.addListener((EntityAttributeCreationEvent event) -> event.put(BOLOTNYK.get(), Bolotnyk.createAttributes().build()));
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(BOLOTNYK.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Bolotnyk::checkBolotnykSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(CANCER.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Cancer::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(NpcRecipes.Loader.ID, new NpcRecipes.Loader()));
        modEventBus.addListener((RegisterSpawnPlacementsEvent event) -> event.register(PERSON.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Person::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE));
    }
}
