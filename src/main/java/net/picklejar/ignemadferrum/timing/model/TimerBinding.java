package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.function.BiPredicate;

/**
 * A binding that maps a target (block, item, or entity) to a TimerClass with a multiplier.
 * Supports target filters (e.g., IShearable for shears, entity tags for milkable animals).
 */
public class TimerBinding {
    private final TargetType targetType;
    private final Identifier targetId;
    private final TagKey<Block> blockTag;
    private final TagKey<Item> itemTag;
    private final TagKey<EntityType<?>> entityTypeTag;
    private final TimerClass timerClass;
    private final double multiplier;
    private final BiPredicate<InteractionContext, TimerBinding> targetFilter;

    private TimerBinding(Builder builder) {
        this.targetType = builder.targetType;
        this.targetId = builder.targetId;
        this.blockTag = builder.blockTag;
        this.itemTag = builder.itemTag;
        this.entityTypeTag = builder.entityTypeTag;
        this.timerClass = builder.timerClass;
        this.multiplier = builder.multiplier;
        this.targetFilter = builder.targetFilter;
    }

    public TargetType getTargetType() {
        return targetType;
    }

    public Identifier getTargetId() {
        return targetId;
    }

    public TagKey<Block> getBlockTag() {
        return blockTag;
    }

    public TagKey<Item> getItemTag() {
        return itemTag;
    }

    public TagKey<EntityType<?>> getEntityTypeTag() {
        return entityTypeTag;
    }

    public TimerClass getTimerClass() {
        return timerClass;
    }

    public double getMultiplier() {
        return multiplier;
    }

    /**
     * Checks if this binding matches the given interaction context.
     */
    public boolean matches(InteractionContext context) {
        boolean baseMatch;
        switch (targetType) {
            case BLOCK_ID:
                baseMatch = context.hasBlockTarget() &&
                       BuiltInRegistries.BLOCK.getKey(context.player().level().getBlockState(context.targetPos()).getBlock()).equals(targetId);
                break;
            case BLOCK_TAG:
                baseMatch = context.hasBlockTarget() &&
                       context.player().level().getBlockState(context.targetPos()).is(blockTag);
                break;
            case ITEM_ID:
                baseMatch = !context.stack().isEmpty() &&
                       BuiltInRegistries.ITEM.getKey(context.stack().getItem()).equals(targetId);
                break;
            case ITEM_TAG:
                baseMatch = !context.stack().isEmpty() &&
                       context.stack().is(itemTag);
                break;
            case ITEM_ABILITY:
                baseMatch = !context.stack().isEmpty() && targetFilter != null &&
                       targetFilter.test(context, this);
                break;
            case ENTITY_ID:
                baseMatch = context.hasEntityTarget() &&
                       BuiltInRegistries.ENTITY_TYPE.getKey(context.targetEntity().getType()).equals(targetId);
                break;
            case ENTITY_TAG:
                // In NeoForge 26.1, Entity implements TypedInstance<EntityType<?>>.
                // The .is(TagKey) method checks whether the entity's type belongs to the tag.
                baseMatch = context.hasEntityTarget() &&
                       context.targetEntity().is(entityTypeTag);
                break;
            case ENTITY_ABILITY:
                // Entity ability with custom filter (e.g., mount detection via tag + instanceof fallback)
                baseMatch = context.hasEntityTarget() && targetFilter != null &&
                       targetFilter.test(context, this);
                break;
            case CUSTOM_FILTER:
                // Pure custom filter — no base type, just the predicate
                baseMatch = targetFilter != null && targetFilter.test(context, this);
                break;
            default:
                return false;
        }
        // If targetFilter is set, also check it (for shears on sheep, bucket on cow, book on shelf)
        if (targetFilter != null && baseMatch) {
            return targetFilter.test(context, this);
        }
        return baseMatch;
    }

    public enum TargetType {
        BLOCK_ID, BLOCK_TAG, ITEM_ID, ITEM_TAG, ITEM_ABILITY, ENTITY_ID, ENTITY_TAG, ENTITY_ABILITY, CUSTOM_FILTER
    }

    public static class Builder {
        private TargetType targetType;
        private Identifier targetId;
        private TagKey<Block> blockTag;
        private TagKey<Item> itemTag;
        private TagKey<EntityType<?>> entityTypeTag;
        private TimerClass timerClass;
        private double multiplier = 1.0;
        private BiPredicate<InteractionContext, TimerBinding> targetFilter;

        public Builder target(TimerClass timerClass) {
            this.timerClass = timerClass;
            return this;
        }

        public Builder multiplier(double multiplier) {
            this.multiplier = multiplier;
            return this;
        }

        public Builder blockId(String id) {
            this.targetType = TargetType.BLOCK_ID;
            String[] parts = id.split(":");
            this.targetId = Identifier.fromNamespaceAndPath(parts[0], parts[1]);
            return this;
        }

        public Builder blockTag(TagKey<Block> tag) {
            this.targetType = TargetType.BLOCK_TAG;
            this.blockTag = tag;
            return this;
        }

        public Builder itemId(String id) {
            this.targetType = TargetType.ITEM_ID;
            String[] parts = id.split(":");
            this.targetId = Identifier.fromNamespaceAndPath(parts[0], parts[1]);
            return this;
        }

        public Builder itemTag(TagKey<Item> tag) {
            this.targetType = TargetType.ITEM_TAG;
            this.itemTag = tag;
            return this;
        }

        public Builder itemAbility(Identifier abilityId, BiPredicate<InteractionContext, TimerBinding> filter) {
            this.targetType = TargetType.ITEM_ABILITY;
            this.targetId = abilityId;
            this.targetFilter = filter;
            return this;
        }

        public Builder entityAbility(Identifier abilityId, BiPredicate<InteractionContext, TimerBinding> filter) {
            this.targetType = TargetType.ENTITY_ABILITY;
            this.targetId = abilityId;
            this.targetFilter = filter;
            return this;
        }

        public Builder entityId(String id) {
            this.targetType = TargetType.ENTITY_ID;
            String[] parts = id.split(":");
            this.targetId = Identifier.fromNamespaceAndPath(parts[0], parts[1]);
            return this;
        }

        public Builder entityTypeTag(TagKey<EntityType<?>> tag) {
            this.targetType = TargetType.ENTITY_TAG;
            this.entityTypeTag = tag;
            return this;
        }

        /**
         * Add a target filter (e.g., check entity type for shears on sheep, bucket on cow).
         * Can be chained after itemId, blockId, entityId, etc.
         * If targetType is not yet set, it defaults to CUSTOM_FILTER so the binding still works.
         */
        public Builder targetFilter(BiPredicate<InteractionContext, TimerBinding> filter) {
            this.targetFilter = filter;
            if (this.targetType == null) {
                this.targetType = TargetType.CUSTOM_FILTER;
            }
            return this;
        }

        public TimerBinding build() {
            return new TimerBinding(this);
        }
    }

    public static Builder builder() {
        return new Builder();
    }
}
