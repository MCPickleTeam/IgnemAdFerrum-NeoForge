package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.HashMap;
import java.util.Map;

/**
 * Timer class defines a base duration (in ticks) and executor type for a category of interactions.
 * Each timer class has a unique identifier, base duration, and how the interaction is executed.
 */
public enum TimerClass {
    CONTAINER("iaf:container", 25, ExecutorType.VANILLA_USE),
    WORKSTATION("iaf:workstation", 25, ExecutorType.VANILLA_USE),
    BED("iaf:bed", 25, ExecutorType.VANILLA_USE),
    MOUNT("iaf:mount", 20, ExecutorType.VANILLA_USE),
    TILL("iaf:till", 20, ExecutorType.VANILLA_USE),
    PATH("iaf:path", 20, ExecutorType.VANILLA_USE),
    PLANT("iaf:plant", 20, ExecutorType.VANILLA_USE),
    BONE_MEAL("iaf:bone_meal", 20, ExecutorType.VANILLA_USE),
    HARVEST("iaf:harvest", 20, ExecutorType.VANILLA_USE),
    HANG("iaf:hang", 20, ExecutorType.VANILLA_USE),
    SHEAR("iaf:shear", 20, ExecutorType.VANILLA_USE),
    MILK("iaf:milk", 20, ExecutorType.VANILLA_USE),
    PLACE_BLOCK("iaf:place_block", 10, ExecutorType.VANILLA_USE),
    BUCKET("iaf:bucket", 15, ExecutorType.VANILLA_USE),
    /** Work at a smith's station (laying, taking, a step of assembling): the block's own use, replayed whole. */
    SMITHING("iaf:smithing", 10, ExecutorType.CUSTOM);

    private static final Map<Identifier, TimerClass> BY_ID = new HashMap<>();

    static {
        for (TimerClass tc : values()) {
            BY_ID.put(tc.id, tc);
        }
    }

    private final Identifier id;
    private final int baseTicks;
    private final ExecutorType executorType;
    private TagKey<Block> blockTag;
    private TagKey<Item> itemTag;
    private TagKey<EntityType<?>> entityTypeTag;

    TimerClass(String id, int baseTicks, ExecutorType executorType) {
        String[] parts = id.split(":");
        this.id = Identifier.fromNamespaceAndPath(parts[0], parts[1]);
        this.baseTicks = baseTicks;
        this.executorType = executorType;
    }

    private void ensureTags() {
        if (blockTag != null) return;
        String tagPath = "timer/" + id.getPath();
        Identifier tagId = Identifier.fromNamespaceAndPath(id.getNamespace(), tagPath);
        this.blockTag = TagKey.create(BuiltInRegistries.BLOCK.key(), tagId);
        this.itemTag = TagKey.create(BuiltInRegistries.ITEM.key(), tagId);
        this.entityTypeTag = TagKey.create(BuiltInRegistries.ENTITY_TYPE.key(), tagId);
    }

    /** TagKey for blocks — addon makers can add blocks to iaf:timer/<id> via data packs. */
    public TagKey<Block> getBlockTag() { ensureTags(); return blockTag; }

    /** TagKey for items — addon makers can add items to iaf:timer/<id> via data packs. */
    public TagKey<Item> getItemTag() { ensureTags(); return itemTag; }

    /** TagKey for entity types — addon makers can add entities to iaf:timer/<id> via data packs. */
    public TagKey<EntityType<?>> getEntityTypeTag() { ensureTags(); return entityTypeTag; }

    public Identifier getId() {
        return id;
    }

    public int getBaseTicks() {
        return baseTicks;
    }

    public ExecutorType getExecutorType() {
        return executorType;
    }

    public static TimerClass getById(Identifier id) {
        return BY_ID.get(id);
    }

    /**
     * Finds a TimerClass by block tag. Returns null if the block is not in any timer tag.
     */
    public static TimerClass getByBlockTag(TagKey<Block> tag) {
        for (TimerClass tc : values()) {
            if (tc.blockTag.equals(tag)) return tc;
        }
        return null;
    }

    /**
     * Finds a TimerClass by item tag. Returns null if the item is not in any timer tag.
     */
    public static TimerClass getByItemTag(TagKey<Item> tag) {
        for (TimerClass tc : values()) {
            if (tc.itemTag.equals(tag)) return tc;
        }
        return null;
    }

    /**
     * Finds a TimerClass by entity type tag. Returns null if the entity is not in any timer tag.
     */
    public static TimerClass getByEntityTypeTag(TagKey<EntityType<?>> tag) {
        for (TimerClass tc : values()) {
            if (tc.entityTypeTag.equals(tag)) return tc;
        }
        return null;
    }

    /**
     * How the interaction is executed after the timer completes.
     */
    public enum ExecutorType {
        /** Replays the vanilla interaction sequence (useItemOn -> PASS -> useItem). */
        VANILLA_USE,
        /** Custom logic (e.g., harvest_crop with stage reset). */
        CUSTOM
    }
}
