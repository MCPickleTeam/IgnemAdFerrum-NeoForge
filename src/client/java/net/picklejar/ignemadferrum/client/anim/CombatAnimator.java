package net.picklejar.ignemadferrum.client.anim;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.client.CombatRose;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * Plays the combat animations on players' bodies: the guard stance of the picked direction while a weapon is in hand,
 * the guard raised while blocking, and over them the actions (a swing, a blocked blow, being staggered) the server
 * announces. Also tells the first-person view what the local player is doing.
 */
public final class CombatAnimator {
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float BLEND_SECONDS = 0.12F;

    /** An action played on a body: which, in what direction, from when, for how long. */
    public record Action(int kind, AttackDirection direction, long startMs, float seconds, int style) {
        public float progress() {
            return seconds <= 0 ? 1 : Math.min(1, (System.currentTimeMillis() - startMs) / 1000F / seconds);
        }

        public boolean over() {
            return System.currentTimeMillis() - startMs >= seconds * 1000F;
        }
    }

    private static final Map<Integer, Action> ACTIONS = new HashMap<>();
    /** Bodies flinching from a blow just taken: from which side, since when, how hard. */
    private record React(AttackDirection direction, long startMs, boolean wounded) {}

    private static final Map<Integer, React> REACTS = new HashMap<>();
    /** A swing held still for a breath where it struck (hit stop): until when, at what share. */
    private record HitStop(long untilMs, float progress) {}

    private static final Map<Integer, HitStop> HIT_STOPS = new HashMap<>();
    private static final long REACT_MS = 380;
    private static final Map<Integer, AttackDirection> STANCES = new HashMap<>();
    private static final Map<Integer, Float> STANCE_WEIGHT = new HashMap<>();
    private static long lastFrameMs = System.currentTimeMillis();

    private CombatAnimator() {
    }

    public static void install() {
        SwingS2C.clientHandler = CombatAnimator::onPacket;
    }

    public static void clear() {
        ACTIONS.clear();
        REACTS.clear();
        HIT_STOPS.clear();
        STANCES.clear();
        STANCE_WEIGHT.clear();
    }

    private static void onPacket(SwingS2C packet) {
        AttackDirection direction = AttackDirection.byIndex(packet.direction());
        Player local = Minecraft.getInstance().player;
        boolean self = local != null && local.getId() == packet.entityId();
        if (packet.kind() != SwingS2C.STANCE) {
            LAST_FIGHT_MS.put(packet.entityId(), System.currentTimeMillis());
        }
        if (packet.kind() == SwingS2C.HIT) {
            if (!self || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                REACTS.put(packet.entityId(), new React(direction, System.currentTimeMillis(), (packet.style() & 1) != 0));
            }
            if ((packet.style() & 2) != 0) {
                net.picklejar.ignemadferrum.client.BodyBlood.wounded(packet.entityId());
            }
            return;
        }
        if (packet.kind() == SwingS2C.STANCE) {
            STANCES.put(packet.entityId(), direction);
            return;
        }
        if (packet.kind() == SwingS2C.ATTACK || packet.kind() == SwingS2C.COMBO) {
            net.picklejar.ignemadferrum.client.SwingTrail.onSwing(packet.entityId(), direction, packet.durationTicks());
        }
        if (packet.kind() == SwingS2C.ATTACK) {
            STANCES.put(packet.entityId(), direction);
            Action current = ACTIONS.get(packet.entityId());
            if (self && current != null && current.kind() == SwingS2C.ATTACK
                    && System.currentTimeMillis() - current.startMs() < 400) {
                return;                                        // already playing: started on the click
            }
        }
        start(packet.entityId(), packet.kind(), direction, packet.durationTicks() / 20F, packet.style());
        if (packet.kind() == SwingS2C.BLOCK && self) {
            net.picklejar.ignemadferrum.client.CameraShake.kick(1.6F);
        }
        if (packet.kind() == SwingS2C.ATTACK && !self) {
            net.picklejar.ignemadferrum.client.IncomingAttack.onSwing(packet.entityId(), direction, packet.durationTicks());
        }
    }

    public static void start(int entityId, int kind, AttackDirection direction, float seconds, int style) {
        float length = seconds;
        if (kind == SwingS2C.BLOCK) {
            length = Math.max(seconds, animationLength(blockName(direction, style), 0.5F));
        } else if (kind == SwingS2C.STAGGER) {
            length = Math.max(0.6F, seconds);
        }
        ACTIONS.put(entityId, new Action(kind, direction, System.currentTimeMillis(), length, style));
    }

    /** The swing of this player stops where it struck for a moment, then goes on from there. */
    public static void hitStop(Player player, long ms) {
        if (player == null) {
            return;
        }
        Action action = ACTIONS.get(player.getId());
        if (action == null || action.kind() != SwingS2C.ATTACK && action.kind() != SwingS2C.COMBO) {
            return;
        }
        HIT_STOPS.put(player.getId(), new HitStop(System.currentTimeMillis() + ms, action.progress()));
        ACTIONS.put(player.getId(), new Action(action.kind(), action.direction(), action.startMs() + ms, action.seconds(),
                action.style()));
    }

    /** The action now played on this entity, if any. */
    public static Action action(int entityId) {
        Action action = ACTIONS.get(entityId);
        if (action != null && action.over()) {
            ACTIONS.remove(entityId);
            return null;
        }
        return action;
    }

    public static boolean swinging(int entityId) {
        Action action = action(entityId);
        return action != null && (action.kind() == SwingS2C.ATTACK || action.kind() == SwingS2C.COMBO
                || action.kind() == SwingS2C.EXECUTION || action.kind() == SwingS2C.EXECUTED);
    }

    /**
     * In a fighting stance: a weapon (or bare fists) in hand and a fight on - for this player, a foe picked (locked
     * on); for another, a blow, block or hit seen on them in the last few seconds. A sword merely carried is carried.
     */
    static boolean armed(Player player) {
        boolean ready = CombatData.isWeapon(player.getMainHandItem()) || fists(player);
        if (!ready || player.getPose() != Pose.STANDING && player.getPose() != Pose.CROUCHING) {
            return false;
        }
        if (swinging(player.getId())) {
            return true;
        }
        if (player == Minecraft.getInstance().player) {
            return net.picklejar.ignemadferrum.client.CombatRose.inFight() || guarding(player);
        }
        return System.currentTimeMillis() - LAST_FIGHT_MS.getOrDefault(player.getId(), 0L) < FIGHT_MEMORY_MS
                || guarding(player);
    }

    /** When each fighter was last seen fighting (a blow, a block, a hit), and for how long a stance lasts after. */
    private static final Map<Integer, Long> LAST_FIGHT_MS = new HashMap<>();
    private static final long FIGHT_MEMORY_MS = 6000;

    /** Fists raised: no weapon in hand (empty, or anything that is no weapon) in a fight, or while punching. */
    static boolean fists(Player player) {
        if (net.picklejar.ignemadferrum.combat.CombatData.isWeapon(player.getMainHandItem())) {
            return false;
        }
        boolean self = player == Minecraft.getInstance().player;
        return self && net.picklejar.ignemadferrum.client.CombatRose.inFight() || swinging(player.getId());
    }

    static boolean guarding(Player player) {
        ItemStack using = player.getUseItem();
        if (player == Minecraft.getInstance().player && net.picklejar.ignemadferrum.client.FistGuardInput.raised()) {
            return true;
        }
        return player.isUsingItem() && using.has(DataComponents.BLOCKS_ATTACKS) && (CombatData.isWeapon(using) || CombatData.isShield(using))
                && !net.picklejar.ignemadferrum.combat.SpearItem.drawing(player);   // a spear drawn back to throw
    }

    /** The side a foe guards, as last told by the server (null if never told). */
    public static AttackDirection guardOf(int entityId) {
        return STANCES.get(entityId);
    }

    public static AttackDirection stance(Player player) {
        if (player == Minecraft.getInstance().player) {
            return CombatRose.chosen();
        }
        return STANCES.getOrDefault(player.getId(), AttackDirection.RIGHT);
    }

    /** The animation variant of a weapon style: one-handed (plain), two-handed sword, polearm, heavy. */
    private static String suffix(int style) {
        return switch (style) {
            case net.picklejar.ignemadferrum.combat.WeaponStats.LONGSWORD -> "_longsword";
            case net.picklejar.ignemadferrum.combat.WeaponStats.POLEARM -> "_longweapon";
            case net.picklejar.ignemadferrum.combat.WeaponStats.HEAVY -> "_heavy";
            case net.picklejar.ignemadferrum.combat.WeaponStats.FISTS -> "_fists";
            default -> "";
        };
    }

    private static String blockName(AttackDirection direction, int style) {
        if (style == net.picklejar.ignemadferrum.combat.WeaponStats.FISTS) {
            return "block_fists";
        }
        return "block_" + direction.animationName;
    }

    private static float animationLength(String name, float fallback) {
        BoneAnimations.Animation animation = BoneAnimations.get(name);
        return animation == null ? fallback : animation.length;
    }

    private static BoneAnimations.Animation find(String name, String fallback) {
        BoneAnimations.Animation animation = BoneAnimations.get(name);
        return animation != null ? animation : BoneAnimations.get(fallback);
    }

    /** Called at the end of the vanilla pose of a player's model: lays the combat animation over it. */
    public static void apply(HumanoidModel<?> model, int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(entityId);
        if (entity instanceof Player player) {
            applyTo(model, player);
        } else if (entity instanceof net.minecraft.world.entity.LivingEntity foe) {
            begin(entityId);
            // a foe: its guard (when armed and not swinging), then its actions
            Action action = action(entityId);
            if (CombatData.isWeapon(foe.getMainHandItem()) && !swinging(entityId)) {
                AttackDirection guard = STANCES.getOrDefault(entityId, AttackDirection.RIGHT);
                int style = Swing.style(foe.getMainHandItem());
                BoneAnimations.Animation stance = find("stance_" + guard.animationName + suffix(style),
                        "stance_" + guard.animationName);
                if (stance != null) {
                    layer(model, stance, (System.currentTimeMillis() % 100000L) / 1000F, 1.0F);
                }
            }
            applyAction(model, action, entityId);
        react(model, entityId);
        lean(model, entityId);
        }
    }

    /** Poses a model's parts as this player's combat animation has them now (over whatever pose they have). */
    public static void applyTo(HumanoidModel<?> model, Player player) {
        int entityId = player.getId();
        begin(entityId);
        long now = System.currentTimeMillis();
        float frame = Math.min(0.1F, (now - lastFrameMs) / 1000F);
        lastFrameMs = now;
        int style = Swing.style(player.getMainHandItem());
        AttackDirection direction = stance(player);

        // the stance fades in while a weapon is held and out when it is put away
        float target = armed(player) && !player.isSprinting() ? 1 : 0;
        float weight = STANCE_WEIGHT.getOrDefault(entityId, 0F);
        weight += Math.signum(target - weight) * Math.min(Math.abs(target - weight), frame / BLEND_SECONDS * 0.5F);
        STANCE_WEIGHT.put(entityId, weight);

        Action action = action(entityId);
        if (guarding(player) && (action == null || action.kind() != SwingS2C.BLOCK)) {
            // the guard held up: the block animation at its height, still
            BoneAnimations.Animation block = find(blockName(direction, style), "block_right");
            if (block != null) {
                layer(model, block, Math.min(0.18F, block.length), 1.0F);
            }
        } else if (weight > 0.01F) {
            BoneAnimations.Animation stance = find("stance_" + direction.animationName + suffix(style),
                    "stance_" + direction.animationName);
            if (stance != null) {
                layer(model, stance, (now % 100000L) / 1000F, weight);
            }
        }
        applyAction(model, action, entityId);
        react(model, entityId);
        lean(model, entityId);
    }

    /** The action (swing, block, stagger) played over the pose. */
    private static void applyAction(HumanoidModel<?> model, Action action, int entityId) {
        if (action != null) {
            String name = switch (action.kind()) {
                case SwingS2C.ATTACK -> "attack_" + action.direction().animationName + suffix(action.style());
                case SwingS2C.BLOCK -> blockName(action.direction(), action.style());
                case SwingS2C.COMBO -> net.picklejar.ignemadferrum.combat.Combos.ALL.get(
                        Math.clamp(action.style(), 0, net.picklejar.ignemadferrum.combat.Combos.ALL.size() - 1)).animation();
                case SwingS2C.EXECUTION -> "execution_base";
                case SwingS2C.EXECUTED -> "execution_base_hit";
                default -> "stunded";
            };
            BoneAnimations.Animation animation = find(name, name.replace("_longsword", ""));
            if (animation != null) {
                HitStop stop = HIT_STOPS.get(entityId);
                if (stop != null && System.currentTimeMillis() >= stop.untilMs()) {
                    HIT_STOPS.remove(entityId);
                    stop = null;
                }
                float progress = stop != null ? stop.progress() : action.progress();
                boolean scaled = action.kind() == SwingS2C.ATTACK || action.kind() == SwingS2C.COMBO;
                float seconds = scaled ? progress * animation.length
                        : Math.min(animation.length, progress * action.seconds());
                float fade = Math.min(1, Math.min(progress * action.seconds() / 0.06F,
                        (1 - progress) * action.seconds() / BLEND_SECONDS));
                layer(model, animation, seconds, Math.clamp(fade, 0F, 1F));
            }
        }
    }

    /** A fighter's lean: forward and back, to the sides, as they move in their stance (smoothed). */
    private static final Map<Integer, float[]> LEANS = new HashMap<>();
    private static final float MAX_FORWARD = 7.0F;
    private static final float MAX_SIDE = 9.0F;

    /**
     * A fighter in a stance leans the way they move (after Kingdom Come Combat's locked movement lean): into a step
     * forward, back from a step back, and to the side they circle; not while swinging.
     */
    private static void lean(HumanoidModel<?> model, int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(entityId);
        if (!(entity instanceof net.minecraft.world.entity.LivingEntity living)) {
            LEANS.remove(entityId);
            return;
        }
        boolean inStance = entity == minecraft.player ? net.picklejar.ignemadferrum.client.CombatRose.inFight()
                && armed((Player) entity) : STANCES.containsKey(entityId) && CombatData.isWeapon(living.getMainHandItem());
        double dx = entity.getX() - entity.xo;
        double dz = entity.getZ() - entity.zo;
        float yaw = living.yBodyRot * DEG;
        float forward = (float) (-dx * Math.sin(yaw) + dz * Math.cos(yaw));
        float side = (float) (dx * Math.cos(yaw) + dz * Math.sin(yaw));
        float wantForward = 0;
        float wantSide = 0;
        if (inStance && !swinging(entityId) && dx * dx + dz * dz > 0.0004) {
            wantForward = Mth.clamp(forward * 38.0F, -MAX_FORWARD, MAX_FORWARD);
            wantSide = Mth.clamp(-side * 46.0F, -MAX_SIDE, MAX_SIDE);
        }
        float[] lean = LEANS.computeIfAbsent(entityId, id -> new float[2]);
        lean[0] += (wantForward - lean[0]) * 0.12F;
        lean[1] += (wantSide - lean[1]) * 0.12F;
        if (Math.abs(lean[0]) < 0.05F && Math.abs(lean[1]) < 0.05F && wantForward == 0 && wantSide == 0) {
            return;
        }
        model.root().xRot += lean[0] * DEG * 0.6F;
        model.body.xRot += lean[0] * DEG * 0.4F;
        model.root().zRot += lean[1] * DEG * 0.5F;
        model.head.zRot -= lean[1] * DEG * 0.3F;
    }

    /**
     * A body flinching from a blow (after Kingdom Come Combat's hit reactions): it twists and leans away from the
     * side the blow came from, the head snaps, the arms fly out a little; sharp at once, easing back.
     */
    private static void react(HumanoidModel<?> model, int entityId) {
        React react = REACTS.get(entityId);
        if (react == null) {
            return;
        }
        float t = (System.currentTimeMillis() - react.startMs()) / (float) REACT_MS;
        if (t >= 1) {
            REACTS.remove(entityId);
            return;
        }
        float w = (t < 0.12F ? t / 0.12F : (1 - t) / 0.88F);
        w = w * w * (3 - 2 * w) * (react.wounded() ? 1.0F : 0.55F);
        float side = switch (react.direction()) {
            case LEFT -> 1.0F;
            case RIGHT -> -1.0F;
            default -> 0.0F;
        };
        model.body.yRot += side * 0.28F * w;
        model.head.zRot += side * 0.22F * w;
        model.head.xRot += (react.direction() == AttackDirection.TOP ? 0.4F : -0.15F) * w;
        model.root().xRot -= (react.direction() == AttackDirection.THRUST ? 0.16F : 0.07F) * w;
        model.rightArm.zRot += 0.32F * w;
        model.leftArm.zRot -= 0.32F * w;
    }

    /** The entity whose model is being posed now, and the turn of the weapon in each one's hand this frame. */
    private static int current = -1;
    private static final java.util.Map<Integer, float[]> ITEM = new java.util.HashMap<>();

    private static void begin(int entityId) {
        current = entityId;
        ITEM.remove(entityId);
    }

    /**
     * How the animations turn the weapon in an entity's main hand now (the "item" bone: rotation x, y, z in degrees,
     * then position x, y, z in pixels), or null.
     */
    public static float[] itemPose(int entityId) {
        return ITEM.get(entityId);
    }

    /** Turns the weapon in the hand as the animations have it, as Kingdom Come Combat does (its ItemBoneTransformApplier). */
    public static void applyItemPose(com.mojang.blaze3d.vertex.PoseStack poseStack, int entityId) {
        float[] pose = ITEM.get(entityId);
        if (pose == null) {
            return;
        }
        poseStack.translate(-pose[3] / 16.0F, -pose[5] / 16.0F, pose[4] / 16.0F);
        poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-pose[1]));
        poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-pose[2]));
        poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-pose[0]));
    }

    /** One animation layer at a moment, mixed in by {@code weight}. */
    private static void layer(HumanoidModel<?> model, BoneAnimations.Animation animation, float seconds, float weight) {
        if (weight <= 0) {
            return;
        }
        // arms and torso take the animation's pose; head and legs add to what they do (looking, walking)
        replace(model.rightArm, animation.sample("rightArm", seconds), weight);
        replace(model.leftArm, animation.sample("leftArm", seconds), weight);
        add(model.head, animation.sample("head", seconds), weight * 0.5F);
        add(model.rightLeg, animation.sample("rightLeg", seconds), weight * 0.6F);
        add(model.leftLeg, animation.sample("leftLeg", seconds), weight * 0.6F);
        add(model.body, animation.sample("torso", seconds), weight);
        // "item" turns the weapon in the hand (a polearm's haft laid along the arms)
        BoneAnimations.BonePose item = animation.sample("item", seconds);
        if (item != null && current >= 0) {
            float[] pose = ITEM.computeIfAbsent(current, id -> new float[6]);
            for (int i = 0; i < 3; i++) {
                if (item.rotation() != null) {
                    pose[i] = lerp(pose[i], item.rotation()[i], weight);
                }
                if (item.position() != null) {
                    pose[3 + i] = lerp(pose[3 + i], item.position()[i], weight);
                }
            }
        }
        // "body" turns the whole figure (the twist of a swing)
        BoneAnimations.BonePose body = animation.sample("body", seconds);
        if (body != null && body.rotation() != null) {
            ModelPart root = model.root();
            root.xRot += body.rotation()[0] * DEG * weight * 0.5F;
            root.yRot += body.rotation()[1] * DEG * weight;
            root.zRot += body.rotation()[2] * DEG * weight * 0.5F;
            // the head keeps looking ahead while the body turns (as Kingdom Come Combat turns it back)
            model.head.yRot -= body.rotation()[1] * DEG * weight;
        }
    }

    private static void replace(ModelPart part, BoneAnimations.BonePose pose, float weight) {
        if (pose == null) {
            return;
        }
        PartPose initial = part.getInitialPose();
        if (pose.rotation() != null) {
            part.xRot = lerp(part.xRot, initial.xRot() + pose.rotation()[0] * DEG, weight);
            part.yRot = lerp(part.yRot, initial.yRot() + pose.rotation()[1] * DEG, weight);
            part.zRot = lerp(part.zRot, initial.zRot() + pose.rotation()[2] * DEG, weight);
        }
        if (pose.position() != null) {
            part.x = lerp(part.x, initial.x() + pose.position()[0], weight);
            part.y = lerp(part.y, initial.y() - pose.position()[1], weight);
            part.z = lerp(part.z, initial.z() + pose.position()[2], weight);
        }
    }

    private static void add(ModelPart part, BoneAnimations.BonePose pose, float weight) {
        if (pose == null) {
            return;
        }
        if (pose.rotation() != null) {
            part.xRot += pose.rotation()[0] * DEG * weight;
            part.yRot += pose.rotation()[1] * DEG * weight;
            part.zRot += pose.rotation()[2] * DEG * weight;
        }
        if (pose.position() != null) {
            part.x += pose.position()[0] * weight;
            part.y -= pose.position()[1] * weight;
            part.z += pose.position()[2] * weight;
        }
    }

    private static float lerp(float from, float to, float weight) {
        return from + (to - from) * weight;
    }
}
