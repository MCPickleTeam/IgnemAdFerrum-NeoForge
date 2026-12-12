package net.picklejar.ignemadferrum.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrumClient;
import net.picklejar.ignemadferrum.client.anim.CombatAnimator;
import net.picklejar.ignemadferrum.combat.BladeSweep;
import net.picklejar.ignemadferrum.combat.CombatDamage;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.network.FoeStaminaS2C;
import net.picklejar.ignemadferrum.network.LockTargetS2C;
import net.picklejar.ignemadferrum.network.SwingS2C;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.glfw.GLFW;

/**
 * Locking onto a foe, as in Kingdom Come: a fight locks the view on the foe by itself (when someone strikes the player
 * in close combat, or the player strikes first with a weapon), and the lock key does it by hand on the living thing
 * nearest the crosshair. While locked the view follows the foe, the player circles it with the movement keys, and
 * the mouse no longer turns the view but picks the direction of the next blow on the combat rose (shown only then).
 * The lock lets go when the foe dies, gets too far, stays out of sight, the player runs (sprints) away, or the key is
 * pressed again. The foe's name and health show at the top of the screen.
 */
public final class LockOn {
    public static final KeyMapping LOCK_KEY =
            new KeyMapping("key.iaf.lock_on", GLFW.GLFW_KEY_LEFT_ALT, IgnemAdFerrumClient.KEYS);

    private static final double SEEK_RANGE = 12.0;
    private static final double KEEP_RANGE = 14.0;
    private static final int LOST_SIGHT_TICKS = 40;
    private static final float FOLLOW = 0.35F;

    private static LivingEntity target;
    private static int unseenTicks;
    private static float heldYaw;
    private static float heldPitch;
    private static boolean holding;

    private LockOn() {
    }

    public static boolean active() {
        return target != null;
    }

    public static LivingEntity target() {
        return target;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean pressed = false;
        while (LOCK_KEY.consumeClick()) {
            pressed = true;
        }
        if (player == null) {
            release();
            return;
        }
        if (pressed) {
            if (target != null) {
                release();
            } else {
                target = seek(player);
                unseenTicks = 0;
                holding = false;
            }
        }
        if (target != null) {
            if (!target.isAlive() || target.isRemoved() || player.distanceTo(target) > KEEP_RANGE
                    || player.isDeadOrDying() || player.isSpectator() || player.isSprinting()) {
                release();
            } else if (!player.hasLineOfSight(target)) {
                if (++unseenTicks > LOST_SIGHT_TICKS) {
                    release();
                }
            } else {
                unseenTicks = 0;
            }
        }
    }

    // locks onto this foe (as the key would on the one nearest the crosshair)
    public static void lockOnto(LivingEntity foe) {
        target = foe;
        unseenTicks = 0;
        holding = false;
    }

    private static void release() {
        if (target != null) {
            CombatRose.reset();
        }
        target = null;
        holding = false;
    }

    // the next foe (R while locked): another hostile creature close by and in front, nearest to where the view
    // points, other than the one locked on; with none, the lock is let go. True if it switched
    public static boolean switchTarget() {
        Minecraft minecraft = Minecraft.getInstance();
        if (target == null || minecraft.player == null || minecraft.level == null) {
            return false;
        }
        var player = minecraft.player;
        Vec3 look = player.getViewVector(1.0F);
        LivingEntity best = null;
        double bestScore = -1;
        for (LivingEntity foe : minecraft.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(12))) {
            if (foe == target || foe == player || !foe.isAlive() || !(foe instanceof Enemy
                    || foe instanceof Mob mob && mob.getTarget() == player)) {
                continue;
            }
            Vec3 to = foe.getEyePosition().subtract(player.getEyePosition()).normalize();
            double score = to.dot(look);
            if (score > 0.2 && score > bestScore && player.hasLineOfSight(foe)) {
                best = foe;
                bestScore = score;
            }
        }
        if (best == null) {
            release();
            return false;
        }
        lockOnto(best);
        return true;
    }

    // lets go of the foe (drawing a bow, for one)
    public static void letGo() {
        release();
    }

    // a fight began with this entity (told by the server): lock on it, unless already locked or running
    public static void install() {
        LockTargetS2C.clientHandler = entityId -> {
            Minecraft minecraft = Minecraft.getInstance();
            LocalPlayer player = minecraft.player;
            if (target != null || player == null || minecraft.level == null || player.isSprinting()
                    || !CombatData.isWeapon(player.getMainHandItem())) {
                return;
            }
            if (minecraft.level.getEntity(entityId) instanceof LivingEntity foe && foe.isAlive()) {
                lockOnto(foe);
            }
        };
    }

    // the living thing nearest the line of sight, within range and in view
    private static LivingEntity seek(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(SEEK_RANGE))) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvisible()
                    || !player.hasLineOfSight(living)) {
                continue;
            }
            Vec3 to = living.getBoundingBox().getCenter().subtract(eye);
            double distance = to.length();
            double cosine = to.normalize().dot(look);
            if (distance > SEEK_RANGE || cosine < Math.cos(Math.toRadians(35))) {
                continue;
            }
            double score = (1 - cosine) * 40 + distance * 0.2;
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    // each frame, after the mouse moved the view: the movement is handed to the rose, and the view is turned back
    // towards the foe
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (target == null || player == null || event.getCamera().entity() != player) {
            holding = false;
            return;
        }
        if (!holding) {
            heldYaw = player.getYRot();
            heldPitch = player.getXRot();
            holding = true;
        }
        float mouseYaw = player.getYRot() - heldYaw;
        float mousePitch = player.getXRot() - heldPitch;
        CombatRose.feed(mouseYaw, -mousePitch);

        float partial = (float) event.getPartialTick();
        Vec3 eye = player.getEyePosition(partial);
        Vec3 aim = target.getPosition(partial).add(0, target.getBbHeight() * 0.75, 0);
        Vec3 to = aim.subtract(eye);
        float wantedYaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F;
        float wantedPitch = (float) -(Mth.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)) * Mth.RAD_TO_DEG);
        heldYaw = heldYaw + Mth.wrapDegrees(wantedYaw - heldYaw) * FOLLOW;
        heldPitch = Mth.clamp(heldPitch + (wantedPitch - heldPitch) * FOLLOW, -60.0F, 60.0F);

        player.setYRot(heldYaw);
        player.setXRot(heldPitch);
        player.yRotO = heldYaw;
        player.xRotO = heldPitch;
        player.setYHeadRot(heldYaw);
        event.setYaw(heldYaw);
        event.setPitch(heldPitch);
        // over the shoulder (third person from behind): the view aims at the foe from where the camera is
        if (event.getCamera().isDetached()
                && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            Vec3 fromCamera = aim.subtract(event.getCamera().position());
            event.setYaw((float) (Mth.atan2(fromCamera.z, fromCamera.x) * Mth.RAD_TO_DEG) - 90.0F);
            event.setPitch(Mth.clamp((float) -(Mth.atan2(fromCamera.y,
                    Math.sqrt(fromCamera.x * fromCamera.x + fromCamera.z * fromCamera.z)) * Mth.RAD_TO_DEG), -60.0F, 60.0F));
        }
    }

    // the foe's name and health at the top of the screen, and brackets around the crosshair
    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (target == null || minecraft.options.hideGui) {
            return;
        }
        int centre = graphics.guiWidth() / 2;
        int y = 8;
        int width = 120;
        float ratio = Mth.clamp(target.getHealth() / Math.max(1.0F, target.getMaxHealth()), 0.0F, 1.0F);
        graphics.text(minecraft.font, target.getDisplayName(), centre - minecraft.font.width(target.getDisplayName()) / 2, y,
                0xFFE8D5B0, true);
        int barY = y + 11;
        graphics.fill(centre - width / 2 - 1, barY - 1, centre + width / 2 + 1, barY + 4, 0xFF1A120C);
        graphics.fill(centre - width / 2, barY, centre + width / 2, barY + 3, 0xFF2E2219);
        graphics.fill(centre - width / 2, barY, centre - width / 2 + Math.round(width * ratio), barY + 3, 0xFF8E2A22);
        // its breath, under its health (as in Kingdom Come): gold, dimmed and blinking when winded
        if (target instanceof Player && target != minecraft.player) {
            // another player: their stamina is not sent; nothing shown
        } else {
            float[] breath = FOE_STAMINA.getOrDefault(target.getId(), new float[]{1F, 0F});
            int staminaY = barY + 5;
            boolean winded = breath[1] > 0;
            boolean blink = (System.currentTimeMillis() / 300) % 2 == 0;
            graphics.fill(centre - width / 2 - 1, staminaY - 1, centre + width / 2 + 1, staminaY + 3, 0xFF1A120C);
            graphics.fill(centre - width / 2, staminaY, centre - width / 2 + Math.round(width * breath[0]), staminaY + 2,
                    winded ? (blink ? 0xFF8A6A2A : 0xFF5A4420) : 0xFFD8B04A);
        }

        // brackets round the foe itself, where it is on the screen (round the crosshair if it cannot be placed)
        int cx = markVisible ? Math.round(markX) : graphics.guiWidth() / 2;
        int cy = markVisible ? Math.round(markY) : graphics.guiHeight() / 2;
        int half = markVisible ? Mth.clamp(Math.round(markHeight * 0.55F), 10, 90) : 18;
        int halfW = Math.max(8, Math.round(half * 0.6F));
        boolean finish = finishable(minecraft);
        long now = System.currentTimeMillis();
        int colour = finish ? ((now / 250) % 2 == 0 ? 0xFFF0C24A : 0xFFB8862A) : 0xFFC0473A;
        int arm = Math.max(4, half / 4);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                int x = cx + sx * halfW;
                int yy = cy + sy * half;
                graphics.fill(Math.min(x, x - sx * arm), yy, Math.max(x, x - sx * arm) + 1, yy + 1, colour);
                graphics.fill(x, Math.min(yy, yy - sy * arm), x + 1, Math.max(yy, yy - sy * arm) + 1, colour);
            }
        }
        if (finish) {
            // ready to be finished: a mark over the foe's head
            Component mark = Component.translatable("combat.iaf.finish_ready");
            graphics.text(minecraft.font, mark, cx - minecraft.font.width(mark) / 2, cy - half - 11, colour, true);
        }
    }

    // the breath of the foes this client has been told about: ratio, winded (1/0)
    private static final Map<Integer, float[]> FOE_STAMINA = new HashMap<>();

    public static void installFoeStamina() {
        FoeStaminaS2C.clientHandler = packet -> FOE_STAMINA.put(packet.entityId(),
                new float[]{packet.ratio(), packet.winded() ? 1F : 0F});
    }

    private static boolean markVisible;
    private static float markX;
    private static float markY;
    private static float markHeight;

    // whether the locked foe could be finished now (the same rule as the server's, as far as the client knows)
    private static boolean finishable(Minecraft minecraft) {
        if (!(target instanceof Mob || target instanceof Player)
                || minecraft.player == null
                || !CombatData.isWeapon(minecraft.player.getMainHandItem())
                || !target.typeHolder().is(CombatDamage.HUMANOID)) {
            return false;
        }
        // in reach and in front, as the server asks before it finishes
        double reach = CombatData.weapon(minecraft.player.getMainHandItem()).reach() + 0.5;
        Vec3 to = target.position().subtract(minecraft.player.position()).multiply(1, 0, 1).normalize();
        Vec3 look = minecraft.player.getViewVector(1.0F).multiply(1, 0, 1).normalize();
        if (!BladeSweep.within(minecraft.player, target, reach) || to.dot(look) <= 0.75) {
            return false;
        }
        float share = target.getHealth() / Math.max(1.0F, target.getMaxHealth());
        var action = CombatAnimator.action(target.getId());
        boolean staggered = action != null && action.kind() == SwingS2C.STAGGER;
        return share <= 0.15F || share <= 0.35F && staggered;
    }

    // places the locked foe on the screen (its middle and its height there), each frame
    public static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentParticles event) {
        markVisible = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (target == null || minecraft.level == null) {
            return;
        }
        var camera = event.getLevelRenderState().cameraRenderState;
        float partial = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 feet = target.getPosition(partial);
        float[] bottom = project(camera, feet);
        float[] top = project(camera, feet.add(0, target.getBbHeight(), 0));
        if (bottom == null || top == null) {
            return;
        }
        markX = (bottom[0] + top[0]) / 2;
        markY = (bottom[1] + top[1]) / 2;
        markHeight = Math.abs(bottom[1] - top[1]);
        markVisible = true;
    }

    // a world point on the GUI (scaled) screen, or null if behind the view
    private static float[] project(CameraRenderState camera, Vec3 point) {
        Vec3 rel = point.subtract(camera.pos);
        Vector4f v = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0F);
        new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix).transform(v);
        if (v.w <= 0.05F) {
            return null;
        }
        var window = Minecraft.getInstance().getWindow();
        float x = (v.x / v.w * 0.5F + 0.5F) * window.getGuiScaledWidth();
        float y = (1 - (v.y / v.w * 0.5F + 0.5F)) * window.getGuiScaledHeight();
        return new float[]{x, y};
    }
}
