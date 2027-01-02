package net.picklejar.epos.client.anim;

import net.picklejar.epos.equipment.Sheathing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.client.BodyBlood;
import net.picklejar.epos.client.CameraShake;
import net.picklejar.epos.client.CombatRose;
import net.picklejar.epos.client.FistGuardInput;
import net.picklejar.epos.client.IncomingAttack;
import net.picklejar.epos.client.SwingTrail;
import net.picklejar.epos.combat.AttackDirection;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.Combos;
import net.picklejar.epos.combat.SpearItem;
import net.picklejar.epos.combat.Swing;
import net.picklejar.epos.combat.WeaponStats;
import net.picklejar.epos.client.smithing.HammerHand;
import net.picklejar.epos.network.SwingS2C;

public final class CombatAnimator {
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float BLEND_SECONDS = 0.12F;

    public record Action(int kind, AttackDirection direction, long startMs, float seconds, int style) {
        public float progress() {
            return seconds <= 0 ? 1 : Math.min(1, (System.currentTimeMillis() - startMs) / 1000F / seconds);
        }

        public boolean over() {
            return System.currentTimeMillis() - startMs >= seconds * 1000F;
        }
    }

    private static final Map<Integer, Action> ACTIONS = new HashMap<>();
    private record React(AttackDirection direction, long startMs, boolean wounded) {}

    private static final Map<Integer, React> REACTS = new HashMap<>();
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

    public static final float WORK_REST = 0.13F;

    public static void cancel(int entityId) {
        Action action = ACTIONS.get(entityId);
        if (action != null && action.kind() == SwingS2C.WORK) {
            ACTIONS.remove(entityId);
        }
    }

    public static void strikeNow(int entityId) {
        Action action = ACTIONS.get(entityId);
        if (action != null && action.kind() == SwingS2C.WORK && action.progress() < 0.8F) {
            ACTIONS.put(entityId, new Action(SwingS2C.WORK, action.direction(), System.currentTimeMillis() - 1000, 1.25F, action.style()));
        }
    }

    public static void clear() {
        ACTIONS.clear();
        REACTS.clear();
        HIT_STOPS.clear();
        STANCES.clear();
        STANCE_WEIGHT.clear();
        StationPose.clear();
        GatherPose.clear();
    }

    private static void onPacket(SwingS2C packet) {
        AttackDirection direction = AttackDirection.byIndex(packet.direction());
        Player local = Minecraft.getInstance().player;
        boolean self = local != null && local.getId() == packet.entityId();
        if (packet.kind() == SwingS2C.SMITH) {
            if (!self || !HammerHand.swing()) {
                start(packet.entityId(), packet.kind(), direction, packet.durationTicks() / 20F, packet.style());
            }
            return;
        }
        if (packet.kind() == SwingS2C.DRAW || packet.kind() == SwingS2C.SHEATHE) {
            start(packet.entityId(), packet.kind(), direction, packet.durationTicks() / 20F, packet.style());
            return;
        }
        if (packet.kind() != SwingS2C.STANCE) {
            LAST_FIGHT_MS.put(packet.entityId(), System.currentTimeMillis());
        }
        if (packet.kind() == SwingS2C.HIT) {
            if (!self || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                REACTS.put(packet.entityId(), new React(direction, System.currentTimeMillis(), (packet.style() & 1) != 0));
            }
            if ((packet.style() & 2) != 0) {
                BodyBlood.wounded(packet.entityId());
            }
            return;
        }
        if (packet.kind() == SwingS2C.STANCE) {
            STANCES.put(packet.entityId(), direction);
            return;
        }
        if (packet.kind() == SwingS2C.ATTACK || packet.kind() == SwingS2C.COMBO) {
            SwingTrail.onSwing(packet.entityId(), direction, packet.durationTicks());
        }
        if (packet.kind() == SwingS2C.ATTACK) {
            STANCES.put(packet.entityId(), direction);
            Action current = ACTIONS.get(packet.entityId());
            if (self && current != null && current.kind() == SwingS2C.ATTACK
                    && System.currentTimeMillis() - current.startMs() < 400) {
                return;
            }
        }
        start(packet.entityId(), packet.kind(), direction, packet.durationTicks() / 20F, packet.style());
        if (packet.kind() == SwingS2C.BLOCK && self) {
            CameraShake.kick(1.6F);
        }
        if (packet.kind() == SwingS2C.ATTACK && !self) {
            IncomingAttack.onSwing(packet.entityId(), direction, packet.durationTicks(), packet.at());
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
                || action.kind() == SwingS2C.EXECUTION || action.kind() == SwingS2C.EXECUTED
                || action.kind() == SwingS2C.FINISH || action.kind() == SwingS2C.FINISHED);
    }

    static boolean armed(Player player) {
        boolean ready = CombatData.isWeapon(player.getMainHandItem()) || fists(player);
        if (!ready || player.getPose() != Pose.STANDING && player.getPose() != Pose.CROUCHING) {
            return false;
        }
        if (swinging(player.getId())) {
            return true;
        }
        if (player == Minecraft.getInstance().player) {
            return CombatRose.inFight() || guarding(player);
        }
        return System.currentTimeMillis() - LAST_FIGHT_MS.getOrDefault(player.getId(), 0L) < FIGHT_MEMORY_MS
                || guarding(player);
    }

    private static final Map<Integer, Long> LAST_FIGHT_MS = new HashMap<>();
    private static final long FIGHT_MEMORY_MS = 6000;

    static boolean fists(Player player) {
        if (CombatData.isWeapon(player.getMainHandItem())) {
            return false;
        }
        boolean self = player == Minecraft.getInstance().player;
        return self && CombatRose.inFight() || swinging(player.getId());
    }

    static boolean guarding(Player player) {
        ItemStack using = player.getUseItem();
        if (player == Minecraft.getInstance().player && FistGuardInput.raised()) {
            return true;
        }
        return player.isUsingItem() && using.has(DataComponents.BLOCKS_ATTACKS) && (CombatData.isWeapon(using) || CombatData.isShield(using))
                && !SpearItem.drawing(player);
    }

    public static AttackDirection guardOf(int entityId) {
        return STANCES.get(entityId);
    }

    private static boolean roused(LivingEntity entity) {
        return !(entity instanceof net.minecraft.world.entity.Mob mob) || mob.isAggressive();
    }

    public static AttackDirection stance(Player player) {
        if (player == Minecraft.getInstance().player) {
            return CombatRose.chosen();
        }
        return STANCES.getOrDefault(player.getId(), AttackDirection.RIGHT);
    }

    private static String suffix(int style) {
        return switch (style) {
            case WeaponStats.LONGSWORD -> "_longsword";
            case WeaponStats.POLEARM -> "_longweapon";
            case WeaponStats.HEAVY -> "_heavy";
            case WeaponStats.FISTS -> "_fists";
            default -> "";
        };
    }

    private static String blockName(AttackDirection direction, int style) {
        if (style == WeaponStats.FISTS) {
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

    public static void apply(HumanoidModel<?> model, int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        Entity entity = minecraft.level.getEntity(entityId);
        if (entity instanceof Player player) {
            applyTo(model, player);
        } else if (entity instanceof LivingEntity foe) {
            begin(entityId);
            Action action = action(entityId);
            if (roused(foe) && CombatData.isWeapon(foe.getMainHandItem()) && !swinging(entityId)) {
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
        if (entity instanceof LivingEntity one) {
            CaptivePose.apply(model, one);
        }
    }

    public static void applyTo(HumanoidModel<?> model, Player player) {
        int entityId = player.getId();
        begin(entityId);
        long now = System.currentTimeMillis();
        float frame = Math.min(0.1F, (now - lastFrameMs) / 1000F);
        lastFrameMs = now;
        int style = Swing.style(player.getMainHandItem());
        AttackDirection direction = stance(player);

        float target = armed(player) && !player.isSprinting() ? 1 : 0;
        float weight = STANCE_WEIGHT.getOrDefault(entityId, 0F);
        weight += Math.signum(target - weight) * Math.min(Math.abs(target - weight), frame / BLEND_SECONDS * 0.5F);
        STANCE_WEIGHT.put(entityId, weight);

        Action action = action(entityId);
        if (guarding(player) && (action == null || action.kind() != SwingS2C.BLOCK)) {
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
        StationPose.apply(model, player);
        StringPose.apply(model, player);
        applyAction(model, action, entityId);
        react(model, entityId);
        lean(model, entityId);
        GatherPose.apply(model, player);
    }

    static float drawn(Action action) {
        return action == null ? -1 : action.kind() == SwingS2C.DRAW ? action.progress() : action.kind() == SwingS2C.SHEATHE ? 1 - action.progress() : -1;
    }

    static float reach(Action action) {
        return Mth.clamp((action.style() - 7) / 9F, 0, 1);
    }

    static float part(float t, float from, float to) {
        float p = Mth.clamp((t - from) / (to - from), 0, 1);
        return p * p * (3 - 2 * p);
    }

    static final float OUT = 0.75F;

    private static void draw(HumanoidModel<?> model, Action action) {
        float t = drawn(action);
        float reached = part(t, 0, Sheathing.DRAWN);
        float out = part(t, Sheathing.DRAWN, OUT);
        float back = part(t, OUT, 1);
        float far = reach(action);
        float weight = reached * (1 - back);
        int where = action.direction().ordinal();
        if (where != Sheathing.HIP) {
            boolean head = where == Sheathing.HEAD;
            model.rightArm.xRot = lerp(model.rightArm.xRot, head ? lerp(-2.25F, -2.7F, out) : lerp(-2.95F, -1.6F, out), weight);
            model.rightArm.yRot = lerp(model.rightArm.yRot, head ? -0.5F : lerp(0.25F, -0.1F, out), weight);
            model.rightArm.zRot = lerp(model.rightArm.zRot, 0, weight);
            return;
        }
        model.rightArm.xRot = lerp(model.rightArm.xRot, lerp(-0.95F, lerp(-1.2F, -2.2F, far), out), weight);
        model.rightArm.yRot = lerp(model.rightArm.yRot, lerp(-1.15F, lerp(-0.7F, -0.25F, far), out), weight);
        model.rightArm.zRot = lerp(model.rightArm.zRot, 0, weight);
        float hold = reached * (1 - out);
        model.leftArm.xRot = lerp(model.leftArm.xRot, 0.35F, hold);
        model.leftArm.zRot = lerp(model.leftArm.zRot, -0.12F, hold);
        model.head.xRot += 0.25F * hold;
        if (current >= 0) {
            float[] pose = ITEM.computeIfAbsent(current, id -> new float[6]);
            pose[0] = lerp(pose[0], lerp(130, 35, out), weight);
        }
    }

    private static void applyAction(HumanoidModel<?> model, Action action, int entityId) {
        if (drawn(action) >= 0) {
            draw(model, action);
        } else if (action != null) {
            String name = switch (action.kind()) {
                case SwingS2C.ATTACK, SwingS2C.WORK, SwingS2C.SMITH -> "attack_" + action.direction().animationName + suffix(action.style());
                case SwingS2C.BLOCK -> blockName(action.direction(), action.style());
                case SwingS2C.COMBO -> Combos.ALL.get(
                        Math.clamp(action.style(), 0, Combos.ALL.size() - 1)).animation();
                case SwingS2C.EXECUTION -> "execution_base";
                case SwingS2C.EXECUTED -> "execution_base_hit";
                case SwingS2C.FINISH -> "finish_downed";
                case SwingS2C.FINISHED -> "finish_downed_hit";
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
                boolean scaled = action.kind() == SwingS2C.ATTACK || action.kind() == SwingS2C.COMBO || action.kind() == SwingS2C.WORK
                        || action.kind() == SwingS2C.SMITH;
                float timeline = action.kind() == SwingS2C.WORK
                        ? (progress < WORK_REST ? 0 : progress < 0.8F ? (progress - WORK_REST) / (0.8F - WORK_REST) * 0.42F
                        : 0.42F + (progress - 0.8F) / 0.2F * 0.58F) : progress;
                float seconds = scaled ? timeline * animation.length
                        : Math.min(animation.length, progress * action.seconds());
                float fade = Math.min(1, Math.min(progress * action.seconds() / 0.06F,
                        (1 - progress) * action.seconds() / BLEND_SECONDS));
                if (action.kind() == SwingS2C.WORK) {
                    fade = Math.min(fade, (progress - WORK_REST) / 0.1F);
                }
                layer(model, animation, seconds, Math.clamp(fade, 0F, 1F));
            }
        }
    }

    private static final Map<Integer, float[]> LEANS = new HashMap<>();
    private static final float MAX_FORWARD = 7.0F;
    private static final float MAX_SIDE = 9.0F;

    private static void lean(HumanoidModel<?> model, int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(entityId);
        if (!(entity instanceof LivingEntity living)) {
            LEANS.remove(entityId);
            return;
        }
        boolean inStance = entity == minecraft.player ? CombatRose.inFight()
                && armed((Player) entity) : STANCES.containsKey(entityId) && roused(living) && CombatData.isWeapon(living.getMainHandItem());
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

    private static int current = -1;
    private static final Map<Integer, float[]> ITEM = new HashMap<>();

    private static void begin(int entityId) {
        current = entityId;
        ITEM.remove(entityId);
    }

    public static float[] itemPose(int entityId) {
        return ITEM.get(entityId);
    }

    public static void applyItemPose(PoseStack poseStack, int entityId) {
        float[] pose = ITEM.get(entityId);
        if (pose == null) {
            return;
        }
        poseStack.translate(-pose[3] / 16.0F, -pose[5] / 16.0F, pose[4] / 16.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-pose[1]));
        poseStack.mulPose(Axis.YP.rotationDegrees(-pose[2]));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pose[0]));
    }

    private static void layer(HumanoidModel<?> model, BoneAnimations.Animation animation, float seconds, float weight) {
        if (weight <= 0) {
            return;
        }
        replace(model.rightArm, animation.sample("rightArm", seconds), weight);
        replace(model.leftArm, animation.sample("leftArm", seconds), weight);
        add(model.head, animation.sample("head", seconds), weight * 0.5F);
        add(model.rightLeg, animation.sample("rightLeg", seconds), weight * 0.6F);
        add(model.leftLeg, animation.sample("leftLeg", seconds), weight * 0.6F);
        add(model.body, animation.sample("torso", seconds), weight);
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
        BoneAnimations.BonePose body = animation.sample("body", seconds);
        if (body != null && body.rotation() != null) {
            ModelPart root = model.root();
            root.xRot += body.rotation()[0] * DEG * weight * 0.5F;
            root.yRot += body.rotation()[1] * DEG * weight;
            root.zRot += body.rotation()[2] * DEG * weight * 0.5F;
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
