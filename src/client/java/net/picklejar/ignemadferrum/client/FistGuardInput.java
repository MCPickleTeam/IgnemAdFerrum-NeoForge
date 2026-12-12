package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.network.FistGuardC2S;

/** Held right click with an empty hand, in a fight (locked on a foe): the fists come up to guard. */
public final class FistGuardInput {
    private static boolean raised;

    private FistGuardInput() {
    }

    public static boolean raised() {
        return raised;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean now = player != null && minecraft.screen == null && CombatRose.inFight() && !player.isSpectator()
                && player.getMainHandItem().isEmpty() && minecraft.options.keyUse.isDown()
                && !CombatData.isShield(player.getOffhandItem());  // a shield is raised instead
        if (now != raised && minecraft.getConnection() != null
                && minecraft.getConnection().hasChannel(FistGuardC2S.TYPE)) {
            raised = now;
            ClientPacketDistributor.sendToServer(new FistGuardC2S(now));
        }
    }
}
