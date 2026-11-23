package net.picklejar.ignemadferrum.timing.model;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.Minecart;
import net.minecraft.world.entity.Shearable;

/**
 * Heuristic predicates for detecting entity roles without tags or capabilities.
 *
 * These serve as the last-resort fallback when a modded entity has neither our
 * EntityType tags nor registered abilities. They inspect vanilla/NeoForge
 * interfaces and class hierarchy that most mods inherit or implement.
 *
 * Level 0 in the entity recognition hierarchy:
 *   Level 3 — EntityType tags (iaf:timer/mount, iaf:timer_target/shearable, ...)
 *   Level 2 — Registered abilities (EntityAbilities.MOUNT, ...)
 *   Level 1 — NeoForge interfaces (IShearable for blocks, Shearable for entities)
 *   Level 0 — Predicates (this class) — class hierarchy checks
 */
public final class EntityPredicates {

    private EntityPredicates() {}

    /**
     * Returns true if the entity behaves as a mountable/rideable vehicle.
     *
     * Covers via class hierarchy (all vanilla mounts + modded ones that extend these classes):
     * - AbstractBoat — all boats including chest boats (vanilla + modded boats that extend AbstractBoat)
     * - Minecart — all minecarts (vanilla + modded minecarts)
     * - AbstractHorse — horses, donkeys, mules, zombie horses, skeleton horses
     * - Llama — llamas (including trader llamas)
     * - Camel — camels
     * - Pig — pigs (can be ridden with carrot on a stick)
     * - Strider — striders (can be ridden with warped fungus on a stick)
     *
     * For modded mounts that don't extend these classes, use the EntityType tag
     * iaf:timer/mount as the primary mechanism.
     */
    public static boolean isMount(Entity entity) {
        // Vehicles: boats (including chest boats) and minecarts (modded ones usually extend these)
        if (entity instanceof AbstractBoat) return true;
        if (entity instanceof Minecart) return true;

        // Horses and variants (AbstractHorse covers horse, donkey, mule, zombie horse, skeleton horse)
        if (entity instanceof AbstractHorse) return true;

        // Other rideable animals — instanceof checks cover all vanilla mounts
        if (entity instanceof Llama) return true;
        if (entity instanceof Camel) return true;
        if (entity instanceof Pig) return true;
        if (entity instanceof Strider) return true;

        return false;
    }

}
