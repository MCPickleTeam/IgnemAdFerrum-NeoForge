package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.BladeSweep;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.combat.MobSwing;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.combat.WeaponStats;

/**
 * The blade's trail, as in Kingdom Come: a pale, fading smear over the part of the arc the blade has just swept, from
 * the middle of the weapon to its tip, drawn on the path the server tests for the hit. On the player's own blows it
 * shows how far the weapon reaches; on a foe's, which way its blow comes. Fists and claws leave none.
 */
public final class SwingTrail {
    private static final RenderType RIBBON = RenderTypes.entityTranslucentEmissive(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/misc/white.png"));
    /** How much of the swing, before and after the moment it lands, the blade is drawn sweeping. */
    private static final double BEFORE = 0.22;
    private static final double AFTER = 0.12;
    /** How much of the sweep the smear trails behind the blade. */
    private static final double TAIL = 0.45;
    /** The ticks the smear takes to fade once the sweep is over. */
    private static final float FADE_TICKS = 3.0F;
    private static final int SEGMENTS = 12;

    private record Trail(AttackDirection direction, long startTick, int durationTicks, double hitAt) {}

    private static final Map<Integer, Trail> TRAILS = new HashMap<>();

    private SwingTrail() {
    }

    public static void onSwing(int entityId, AttackDirection direction, int durationTicks) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || direction == null || durationTicks <= 0) {
            return;
        }
        Entity entity = level.getEntity(entityId);
        double hitAt = entity instanceof Player ? Swing.HIT_AT : MobSwing.HIT_AT;
        TRAILS.put(entityId, new Trail(direction, level.getGameTime(), durationTicks, hitAt));
    }

    /** Forgets trails long over. */
    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            TRAILS.clear();
            return;
        }
        TRAILS.values().removeIf(trail -> level.getGameTime() - trail.startTick() > trail.durationTicks() + 10);
    }

    public static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || TRAILS.isEmpty()) {
            return;
        }
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RIBBON);
        boolean any = false;
        Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, Trail> entry = it.next();
            if (!(level.getEntity(entry.getKey()) instanceof LivingEntity entity)
                    || !CombatData.isWeapon(entity.getMainHandItem())) {
                continue;
            }
            any |= draw(consumer, poseStack.last(), entity, entry.getValue(), level.getGameTime() + partial, partial);
        }
        poseStack.popPose();
        buffers.endBatch(RIBBON);
    }

    /** The smear of one blow at this moment; false if nothing is drawn now. */
    private static boolean draw(VertexConsumer consumer, PoseStack.Pose pose, LivingEntity entity, Trail trail,
            double now, float partial) {
        double from = trail.hitAt() - BEFORE;
        double to = trail.hitAt() + AFTER;
        double share = (now - trail.startTick()) / trail.durationTicks();
        double t = (share - from) / (to - from);                         // where the blade is in its sweep
        float fade = 1.0F;
        if (t > 1) {
            fade = 1.0F - (float) ((share - to) * trail.durationTicks() / FADE_TICKS);
            t = 1;
        }
        if (t <= 0 || fade <= 0) {
            return false;
        }
        double tail = Math.max(0, t - TAIL);
        WeaponStats stats = CombatData.weapon(entity.getMainHandItem());
        Vec3 eye = entity.getEyePosition(partial);
        boolean self = entity == Minecraft.getInstance().player
                && Minecraft.getInstance().options.getCameraType().isFirstPerson();
        if (self) {
            eye = eye.add(0, -0.3, 0);                                   // below the aim, where the arms are
        }
        float yaw = Mth.rotLerp(partial, entity.yHeadRotO, entity.yHeadRot);
        float pitch = Mth.lerp(partial, entity.xRotO, entity.getXRot());
        double inner = stats.reach() * 0.4;
        double outer = stats.reach();
        Vec3 lastIn = null;
        Vec3 lastOut = null;
        float lastAlpha = 0;
        for (int i = 0; i <= SEGMENTS; i++) {
            double at = tail + (t - tail) * i / SEGMENTS;
            Vec3 along = BladeSweep.bladeAt(yaw, pitch, trail.direction(), stats.style(), (float) at);
            Vec3 in = eye.add(along.scale(inner));
            Vec3 out = eye.add(along.scale(outer));
            float alpha = (float) i / SEGMENTS * 0.75F * fade;       // the oldest part faint, the blade's edge bright
            if (lastIn != null) {
                quad(consumer, pose, lastIn, lastOut, out, in, lastAlpha, alpha);
            }
            lastIn = in;
            lastOut = out;
            lastAlpha = alpha;
        }
        return true;
    }

    /** A piece of the smear, both faces; the inner edge fainter than the tip's. */
    private static void quad(VertexConsumer consumer, PoseStack.Pose pose, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
            float alphaAB, float alphaCD) {
        vertex(consumer, pose, a, alphaAB * 0.4F);
        vertex(consumer, pose, b, alphaAB);
        vertex(consumer, pose, c, alphaCD);
        vertex(consumer, pose, d, alphaCD * 0.4F);
        vertex(consumer, pose, d, alphaCD * 0.4F);
        vertex(consumer, pose, c, alphaCD);
        vertex(consumer, pose, b, alphaAB);
        vertex(consumer, pose, a, alphaAB * 0.4F);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 point, float alpha) {
        int a = Math.clamp((int) (alpha * 255), 0, 255);
        consumer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z)
                .setColor(0xD8, 0xE6, 0xF4, a)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(pose, 0, 1, 0);
    }

    public static void clear() {
        TRAILS.clear();
    }
}
