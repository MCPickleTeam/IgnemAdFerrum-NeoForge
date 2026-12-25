package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class SettlementRegistration {
    private SettlementRegistration() {
    }

    public static void register(RegisterEvent event) {
        event.register(Registries.FEATURE, id("settlements"),
                () -> new SettlementFeature(NoneFeatureConfiguration.CODEC));
    }

    public static void registries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(BuildingType.REGISTRY, BuildingType.CODEC);
        event.dataPackRegistry(NameBank.REGISTRY, NameBank.CODEC);
        event.dataPackRegistry(SettlementType.REGISTRY, SettlementType.CODEC);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, path);
    }
}
