package net.picklejar.ignemadferrum.guide;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.advancements.criterion.ContextAwarePredicate;
import net.minecraft.advancements.criterion.EntityPredicate;
import net.minecraft.advancements.criterion.SimpleCriterionTrigger;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class ActionTrigger extends SimpleCriterionTrigger<ActionTrigger.Instance> {
    public record Instance(Optional<ContextAwarePredicate> player, Identifier action) implements SimpleInstance {
        static final Codec<Instance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Identifier.CODEC.fieldOf("action").forGetter(Instance::action)).apply(instance, Instance::new));
    }

    @Override
    public Codec<Instance> codec() {
        return Instance.CODEC;
    }

    void fire(ServerPlayer player, Identifier action) {
        trigger(player, instance -> instance.action().equals(action));
    }
}
