package net.picklejar.ignemadferrum.client;

import java.util.Optional;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.resource.JarContentsPackResources;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class LushLook {
    private static boolean shownGrass;
    private static LeavesLook shownLeaves;

    private LushLook() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((AddPackFindersEvent event) -> {
            if (event.getPackType() == PackType.CLIENT_RESOURCES) {
                offer(event, "lush_grass", () -> ClientSettings.lushGrass);
                offer(event, "lush_leaves", () -> ClientSettings.leaves != LeavesLook.VANILLA);
                offer(event, "lush_leaves_realism", () -> ClientSettings.leaves == LeavesLook.REALISM);
            }
        });
    }

    private static void offer(AddPackFindersEvent event, String name, BooleanSupplier wanted) {
        var contents = ModList.get().getModContainerById(IgnemAdFerrum.MODID).orElseThrow().getModInfo().getOwningFile().getFile().getContents();
        Pack pack = Pack.readMetaAndCreate(
                new PackLocationInfo("picklejar/" + name, Component.translatable("pack.iaf." + name), PackSource.BUILT_IN, Optional.empty()),
                new JarContentsPackResources.JarContentsResourcesSupplier(contents, "packs/" + name), event.getPackType(),
                new PackSelectionConfig(true, Pack.Position.TOP, false));
        if (pack == null) {
            IgnemAdFerrum.LOGGER.error("Couldn't read the built-in pack {}", name);
            return;
        }
        event.addRepositorySource(consumer -> {
            ClientSettings.load();
            shownGrass = ClientSettings.lushGrass;
            shownLeaves = ClientSettings.leaves;
            if (wanted.getAsBoolean()) {
                consumer.accept(pack);
            }
        });
    }

    public static void refresh() {
        if (shownGrass != ClientSettings.lushGrass || shownLeaves != ClientSettings.leaves) {
            Minecraft.getInstance().reloadResourcePacks();
        }
    }
}
