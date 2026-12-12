package net.picklejar.ignemadferrum.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.combat.Dodge;
import net.picklejar.ignemadferrum.network.DodgeC2S;
import net.picklejar.ignemadferrum.skills.Skills;
import org.lwjgl.glfw.GLFW;

/**
 * The dodge key (C by default): in a fight (locked on a foe), on the ground, with breath to spare, it throws the body
 * the way the movement keys point (aside, or back when none or forward is held); the server makes close blows miss
 * for a moment.
 */
public final class DodgeInput {
    public static final KeyMapping DODGE_KEY = new KeyMapping("key.iaf.dodge", GLFW.GLFW_KEY_C, IgnemAdFerrumClient.KEYS);
    private static final double PUSH = 0.85;
    private static final long COOLDOWN_MS = 700;

    private static long lastMs;

    private DodgeInput() {
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        boolean pressed = false;
        while (DODGE_KEY.consumeClick()) {
            pressed = true;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (!pressed || player == null || !CombatRose.inFight() || !player.onGround() || player.isPassenger()
                || StaminaHud.winded() || StaminaHud.stamina() < Dodge.COST * Skills.dodgeCost(player)
                || System.currentTimeMillis() - lastMs < COOLDOWN_MS) {
            return;
        }
        lastMs = System.currentTimeMillis();
        Vec2 move = player.input.getMoveVector();
        // x: left (+) / right (-); y: forward (+) / back (-)
        double side = Math.abs(move.x) > 0.1F ? Math.signum(move.x) : 0;
        double back = side == 0 || move.y < -0.1F ? -1 : 0;
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        Vec3 forward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 left = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
        Vec3 push = left.scale(side).add(forward.scale(back)).normalize().scale(PUSH);
        player.setDeltaMovement(player.getDeltaMovement().add(push.x, 0.18, push.z));
        CombatFeedback.dodged((int) side);
        ClientPacketDistributor.sendToServer(DodgeC2S.INSTANCE);
    }
}
