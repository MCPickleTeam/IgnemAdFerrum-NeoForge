package net.picklejar.ignemadferrum.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * wolf variants in terrumbra. vanilla picks them by vanilla biomes or tags like #is_savanna, and we keep our biomes
 * out of those (other mods worldgen would come in). so: biome tag iaf:wolf_variant/<variant> (made by the worldgen
 * generator from fauna.json) and the first wolf of a pack gets that variant, the pack follows it
 */
public final class TerrumbraWolves {
    private static final TagKey<Biome> TERRUMBRA = TagKey.create(Registries.BIOME,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "terrumbra_biomes"));

    private TerrumbraWolves() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TerrumbraWolves::onSpawn);
    }

    private static void onSpawn(FinalizeSpawnEvent event) {
        if (!(event.getEntity() instanceof Wolf) || event.getSpawnData() != null
                || event.getSpawnType() == EntitySpawnReason.BREEDING || event.getSpawnType() == EntitySpawnReason.SPAWN_ITEM_USE) {
            return;  // pack mates get the first ones data, bred pups and eggs do their own thing
        }
        Holder<Biome> biome = event.getLevel().getBiome(event.getEntity().blockPosition());
        if (!biome.is(TERRUMBRA)) {
            return;
        }
        var variants = event.getLevel().registryAccess().lookupOrThrow(Registries.WOLF_VARIANT);
        for (Holder.Reference<WolfVariant> variant : variants.listElements().toList()) {
            TagKey<Biome> tag = TagKey.create(Registries.BIOME,
                    Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "wolf_variant/" + variant.key().identifier().getPath()));
            if (biome.is(tag)) {
                event.setSpawnData(new Wolf.WolfPackData(variant));
                return;
            }
        }
    }
}
