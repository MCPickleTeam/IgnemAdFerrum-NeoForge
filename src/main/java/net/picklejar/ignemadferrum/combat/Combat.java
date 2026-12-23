package net.picklejar.ignemadferrum.combat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.network.CombatDataS2C;
import net.picklejar.ignemadferrum.skills.Skills;

public final class Combat {
    private Combat() {
    }

    public static void register(IEventBus modEventBus) {
        Stamina.register(modEventBus);
        Clubs.register(modEventBus);
        Shields.register(modEventBus);
        Axes.register();
        SpearItem.register();
        CombatMode.register();
        Skills.register(modEventBus);
        Combos.register(modEventBus);
        Guard.register(modEventBus);
        Swing.register();
        Wounds.register(modEventBus);
        Archery.register();
        FistGuard.register();
        MobSwing.register();
        BeastLunge.register();
        Threat.register();
        WeaponBlood.register();
        MobGuard.register();
        Executions.register();
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(CombatData.Loader.ID, new CombatData.Loader()));
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(net.picklejar.ignemadferrum.smithing.Arms.Loader.ID, new net.picklejar.ignemadferrum.smithing.Arms.Loader()));
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> CombatData.forget());
        NeoForge.EVENT_BUS.addListener(CombatDamage::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) ->
                event.getRelevantPlayers().forEach(Combat::sendData));
    }

    private static void sendData(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new CombatDataS2C(CombatData.serialized()));
    }
}
