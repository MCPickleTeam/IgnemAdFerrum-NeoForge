package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Shearable;

/**
 * Heuristic predicates for detecting entity roles without tags or capabilities.
 *
 * These serve as the last-resort fallback when a modded entity has neither our
 * EntityType tags nor registered abilities. They inspect vanilla/NeoForge
 * interfaces and class hierarchy that most mods inherit or implement.
 */
public final class EntityPredicates {

    private EntityPredicates() {}

}
