package net.picklejar.ignemadferrum.client.anim;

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
import net.picklejar.ignemadferrum.client.BodyBlood;
import net.picklejar.ignemadferrum.client.CameraShake;
import net.picklejar.ignemadferrum.client.CombatRose;
import net.picklejar.ignemadferrum.client.FistGuardInput;
import net.picklejar.ignemadferrum.client.IncomingAttack;
import net.picklejar.ignemadferrum.client.SwingTrail;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.CombatData;
import net.picklejar.ignemadferrum.combat.Combos;
import net.picklejar.ignemadferrum.combat.SpearItem;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.combat.WeaponStats;
import net.picklejar.ignemadferrum.network.SwingS2C;

/**
 * Plays the combat animations on players' bodies: the guard stance of the picked direction while a weapon is in hand,
 * the guard raised while blocking, and over them the actions (a swing, a blocked blow, being staggered) the server
 * announces. Also tells the first-person view what the local player is doing.
 */
public final class CombatAnimator {
    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float BLEND_SECONDS = 0.12F;

    // action on a body: which, direction, start, length
    public record Action(int kind, AttackDirection direction, long startMs, float seconds, int style) {
        public float progress() {
            return seconds <= 0 ? 1 : Math.min(1, (System.currentTimeMillis() - startMs) / 1000F / seconds);
        }

        public boolean over() {
            return System.currentTimeMillis() - startMs >= seconds * 1000F;
        }
    }

    private static final Map<Integer, Action> ACTIONS = new HashMap<>();
    // flinch: side, since, how hard
    private record React(AttackDirection direction, long startMs, boolean wounded) {}

    private static final Map<Integer, React> REACTS = new HashMap<>();
    // hit stop: until when, at what share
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
                return;  // already on, started on click
            }
        }
        start(packet.entityId(), packet.kind(), direction, packet.durationTicks() / 20F, packet.style());
        if (packet.kind() == SwingS2C.BLOCK && self) {
            CameraShake.kick(1.6F);
        }
        if (packet.kind() == SwingS2C.ATTACK && !self) {
            IncomingAttack.onSwing(packet.entityId(), direction, packet.durationTicks());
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

    // swing freezes a moment where it hit then goes on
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
                || action.kind() == SwingS2C.EXECUTION || action.kind() == SwingS2C.EXECUTED);
    }

    // stance: weapon or fists and a fight on. own player = locked on, others = blow/block/hit seen lately.
    // just carrying a sword isn't a stance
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

    // last seen fighting and how long the stance holds after
    private static final Map<Integer, Long> LAST_FIGHT_MS = new HashMap<>();
    private static final long FIGHT_MEMORY_MS = 6000;

    // fists up: nothing weapon-ish in hand in a fight, or punching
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
                && !SpearItem.drawing(player);  // spear drawn to throw
    }

    public static AttackDirection guardOf(int entityId) {
        return STANCES.get(entityId);
    }

    public static AttackDirection stance(Player player) {
        if (player == Minecraft.getInstance().player) {
            return CombatRose.chosen();
        }
        return STANCES.getOrDefault(player.getId(), AttackDirection.RIGHT);
    }

    // animation variant: one hand, two hand sword, polearm, heavy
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

    // end of the vanilla pose, lay ours over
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
            // foe: guard (armed, not swinging) then actions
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

    public static void applyTo(HumanoidModel<?> model, Player player) {
        int entityId = player.getId();
        begin(entityId);
        long now = System.currentTimeMillis();
        float frame = Math.min(0.1F, (now - lastFrameMs) / 1000F);
        lastFrameMs = now;
        int style = Swing.style(player.getMainHandItem());
        AttackDirection direction = stance(player);

        // stance fades in/out with the weapon
        float target = armed(player) && !player.isSprinting() ? 1 : 0;
        float weight = STANCE_WEIGHT.getOrDefault(entityId, 0F);
        weight += Math.signum(target - weight) * Math.min(Math.abs(target - weight), frame / BLEND_SECONDS * 0.5F);
        STANCE_WEIGHT.put(entityId, weight);

        Action action = action(entityId);
        if (guarding(player) && (action == null || action.kind() != SwingS2C.BLOCK)) {
            // guard up, block animation at its height, still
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

    private static void applyAction(HumanoidModel<?> model, Action action, int entityId) {
        if (action != null) {
            String name = switch (action.kind()) {
                case SwingS2C.ATTACK -> "attack_" + action.direction().animationName + suffix(action.style());
                case SwingS2C.BLOCK -> blockName(action.direction(), action.style());
                case SwingS2C.COMBO -> Combos.ALL.get(
                        Math.clamp(action.style(), 0, Combos.ALL.size() - 1)).animation();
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

    private static final Map<Integer, float[]> LEANS = new HashMap<>();
    private static final float MAX_FORWARD = 7.0F;
    private static final float MAX_SIDE = 9.0F;

    // lean into movement (from kcc locked movement lean): fwd, back, sideways when circling. not while swinging
    private static void lean(HumanoidModel<?> model, int entityId) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(entityId);
        if (!(entity instanceof LivingEntity living)) {
            LEANS.remove(entityId);
            return;
        }
        boolean inStance = entity == minecraft.player ? CombatRose.inFight()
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

    // flinch (from kcc hit reactions): twist away, head snaps, arms fly a bit. sharp then eases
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

    // whose model is posed now and weapon turn per entity this frame
    private static int current = -1;
    private static final Map<Integer, float[]> ITEM = new HashMap<>();

    private static void begin(int entityId) {
        current = entityId;
        ITEM.remove(entityId);
    }

    // weapon turn in main hand ("item" bone: rot xyz deg, pos xyz px) or null
    public static float[] itemPose(int entityId) {
        return ITEM.get(entityId);
    }

    // like kcc ItemBoneTransformApplier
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

    // one layer at a moment mixed by weight
    private static void layer(HumanoidModel<?> model, BoneAnimations.Animation animation, float seconds, float weight) {
        if (weight <= 0) {
            return;
        }
        // arms and torso take the pose, head and legs add on top
        replace(model.rightArm, animation.sample("rightArm", seconds), weight);
        replace(model.leftArm, animation.sample("leftArm", seconds), weight);
        add(model.head, animation.sample("head", seconds), weight * 0.5F);
        add(model.rightLeg, animation.sample("rightLeg", seconds), weight * 0.6F);
        add(model.leftLeg, animation.sample("leftLeg", seconds), weight * 0.6F);
        add(model.body, animation.sample("torso", seconds), weight);
        // "item" turns the weapon (polearm haft along the arms)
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
        // "body" twists the whole figure
        BoneAnimations.BonePose body = animation.sample("body", seconds);
        if (body != null && body.rotation() != null) {
            ModelPart root = model.root();
            root.xRot += body.rotation()[0] * DEG * weight * 0.5F;
            root.yRot += body.rotation()[1] * DEG * weight;
            root.zRot += body.rotation()[2] * DEG * weight * 0.5F;
            // head keeps looking ahead (kcc turns it back too)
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
