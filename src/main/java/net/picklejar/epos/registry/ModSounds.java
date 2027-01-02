package net.picklejar.epos.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;

public final class ModSounds {
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Epos.MODID);
    private static final float FAR = 64;

    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_SCREAM = far("entity.blindling.scream");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_NOTICE = far("entity.blindling.notice");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_MURMUR = near("entity.blindling.murmur");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_GROWL = near("entity.blindling.growl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_SNARL = near("entity.blindling.snarl");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_SNIFF = near("entity.blindling.sniff");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_ATTACK = near("entity.blindling.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_HURT = near("entity.blindling.hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_DEATH = near("entity.blindling.death");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_STRANGE_ATTACK = near("entity.blindling.strange_attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_STRANGE_HURT = near("entity.blindling.strange_hurt");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLINDLING_STRANGE_DEATH = near("entity.blindling.strange_death");
    public static final DeferredHolder<SoundEvent, SoundEvent> PICKAXE_RING = near("block.pickaxe_ring");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_STRUNG = near("item.bow_strung");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_CREAK = near("item.bow_creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOW_SLIPPED = near("item.bow_slipped");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> near(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> far(String name) {
        return SOUNDS.register(name, id -> SoundEvent.createFixedRangeEvent(id, FAR));
    }

    public static void register(IEventBus modEventBus) {
        SOUNDS.register(modEventBus);
    }
}
