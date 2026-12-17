package net.picklejar.ignemadferrum.combat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.picklejar.ignemadferrum.guide.Guide;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.equipment.EquipmentItem;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.entity.Bandit;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.equipment.PlayerEquipment;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Melee damage in the manner of Kingdom Come: a blow is split into thrust, strike and slash by the weapon's damage
 * panel; it lands on one part of a humanoid body; every worn layer covering that part stops each kind of damage by
 * how far the blow's penetration falls short of (or exceeds) the layer's defense there; what gets through is scaled
 * by the part (the head and neck suffer most). Vanilla armour points then no longer reduce melee damage on humanoids.
 *
 * <p>The penetration rule follows Kingdom Come Combat (MIT, by ardrxrd): no penetration beyond the defense stops a
 * kind of damage entirely; up to 10 points beyond it the stopped share falls from all to half; beyond that it falls on
 * to nothing. Unlike there, the raw damage is spread over the kinds (not multiplied by the panel), so an unarmoured
 * body takes about the vanilla damage times the part's factor.
 */
public final class CombatDamage {
    // humanoid body (parts, worn armour). tag iaf:humanoid
    public static final TagKey<EntityType<?>> HUMANOID =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "humanoid"));
    private static final double REACH = 6.0;
    private static final double PENETRATION_PER_DAMAGE = 6.0;
    // how much of a layers impact soak comes off the blunt share that gets through
    private static final double BLUNT_SOAK = 0.7;
    // min share a winded body feels from a blow on armour
    private static final double WINDED_FLOOR = 0.25;
    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private CombatDamage() {
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.getDirectEntity() instanceof Projectile projectile) {
            Archery.onProjectileHit(event, projectile);
            return;
        }
        if (source.getEntity() instanceof LivingEntity sparring && source.getDirectEntity() == sparring && !source.is(DamageTypes.THORNS)
                && CombatData.weapon(sparring.getMainHandItem()).isTraining()
                && !(event.getEntity() instanceof Player dodger && Dodge.evading(dodger))) {
            trainingBlow(event, sparring);
            return;
        }
        if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker
                || !(source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                        || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) {
            return;
        }
        if (!Features.on(Features.Feature.COMBAT)) {
            // kcd fight off: vanilla damage minus what armour holds
            event.setAmount((float) (event.getAmount() * (1 - plainProtection(event.getEntity()))));
            return;
        }
        if (event.getEntity() instanceof Player dodger && Dodge.evading(dodger)) {
            event.setCanceled(true);  // dodged
            Skills.dodged(dodger);
            return;
        }
        LivingEntity target = event.getEntity();
        if (!target.typeHolder().is(HUMANOID)) {
            return;
        }
        WeaponStats weapon = CombatData.weapon(attacker.getMainHandItem());
        if (weapon.panel().total() <= 0) {
            return;
        }
        // rose direction: kind, power, where
        AttackDirection direction = AttackDirection.of(attacker);
        DamageProfile panel = direction.panel(weapon.panel());
        // tired attacker hits weaker, tired defenders armour worse
        double base = event.getAmount() * Stamina.attackMultiplier(attacker) * Wounds.attackMultiplier(attacker)
                * Swing.masterDamage()
                * direction.effectiveness(weapon.panel())
                * Skills.meleeDamage(attacker, weapon.style());
        BodyPart part = attacker instanceof Player && Features.on(Features.Feature.BODY_AIM)
                ? direction.part(aimedPart(attacker, target)) : randomPart(attacker.getRandom());
        // perks vs mail/plate
        boolean armoured = worn(target).stream().anyMatch(layer -> layer.column() == 2 && layer.stats().coverOf(part) != null);
        base *= Skills.againstArmour(attacker, weapon.style(), armoured);
        // other mods first (cancel = vanilla)
        var hitEvent = NeoForge.EVENT_BUS.post(new IafEvents.CombatHit(attacker, target, attacker.getMainHandItem(),
                part.name().toLowerCase(Locale.ROOT), base));
        if (hitEvent.isCanceled()) {
            return;
        }
        base = hitEvent.damage();
        Hit hit = resolveLayers(base, panel, part, worn(target), 1 - Stamina.armourReduction(target), Stamina.winded(target));
        // armour held it but you still lose breath
        double soaked = base * part.damageMultiplier - hit.damage();
        if (soaked > 0.1) {
            Stamina.spend(target, soaked * 0.8);
        }
        HitFlow.send(attacker, target, hit);
        Wounds.afterHit(target, hit);
        hitSound(target, hit);
        // flinch, everyone sees
        Swing.broadcast(target, SwingS2C.HIT, direction, 7,
                (hit.damage() > 0 ? 1 : 0) | (hit.damage() > 0.5 && hit.kind() != STRIKE ? 2 : 0));  // 1 hurt 2 bled
        event.setAmount((float) hit.damage());
        if (hit.damage() > 0) {
            Guard.afterHit(attacker, target, hit);
        }
        Skills.landed(attacker, weapon.style(), hit.damage());
        // layers replace vanilla armour points here
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0.0F);
    }

    private static void trainingBlow(LivingIncomingDamageEvent event, LivingEntity attacker) {
        LivingEntity target = event.getEntity();
        event.setAmount(0);
        AttackDirection direction = AttackDirection.of(attacker);
        Swing.broadcast(target, SwingS2C.HIT, direction, 7, 0);
        if (attacker.getRandom().nextDouble() >= CombatData.weapon(attacker.getMainHandItem()).training()) {
            return;
        }
        BodyPart part = attacker instanceof Player && Features.on(Features.Feature.BODY_AIM)
                ? direction.part(aimedPart(attacker, target)) : randomPart(attacker.getRandom());
        for (WornLayer layer : worn(target)) {
            if (layer.stats().coverOf(part) != null) {
                if (Wounds.wear(layer.stack(), 1)) {
                    Guide.did(target, "clothes_broken");
                }
                if (target instanceof Player player) {
                    PlayerEquipment.of(player).setChanged();
                }
                return;
            }
        }
    }

    // after the layers: damage and soaked impact
    public record Hit(double damage, BodyPart part, double impactMitigation, int[] layers, int kind,
                      List<LayerHit> worn) {
        public Hit(double damage, BodyPart part, double impactMitigation) {
            this(damage, part, impactMitigation, new int[]{NONE, NONE, NONE}, SLASH, List.of());
        }
    }

    // for wear
    public record LayerHit(ItemStack stack, int result) {
    }

    // 0 clothing 1 under 2 armour
    public static final int NONE = -1;
    public static final int BLOCKED = 0;
    public static final int WORN = 1;
    public static final int PIERCED = 2;
    public static final int SLASH = 0;
    public static final int THRUST = 1;
    public static final int STRIKE = 2;

    // place 0 clothing 1 under 2 armour
    public record WornLayer(ArmorStats stats, int column, ItemStack stack) {
        public WornLayer(ArmorStats stats, int column) {
            this(stats, column, ItemStack.EMPTY);
        }

        // 1 new .. 0 gone, worn armour holds worse
        public double condition() {
            return stack.isEmpty() || !stack.isDamageableItem() ? 1.0
                    : 1.0 - stack.getDamageValue() / (double) Math.max(1, stack.getMaxDamage());
        }

        public double holds() {
            return EquipmentItem.broken(stack) ? EquipmentItem.BROKEN_SHARE : 0.35 + 0.65 * condition();
        }
    }

    // damage through these layers on this part
    public static Hit resolve(double base, DamageProfile panel, BodyPart part, List<ArmorStats> layers) {
        return resolve(base, panel, part, layers, 1.0);
    }

    // same with defenseScale (tired defender)
    public static Hit resolve(double base, DamageProfile panel, BodyPart part, List<ArmorStats> layers, double defenseScale) {
        List<WornLayer> placed = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++) {
            placed.add(new WornLayer(layers.get(i), Math.max(0, 2 - i)));
        }
        return resolveLayers(base, panel, part, placed, defenseScale);
    }

    // same, knowing each layer place so the hit can say what each did
    public static Hit resolveLayers(double base, DamageProfile panel, BodyPart part, List<WornLayer> layers,
            double defenseScale) {
        return resolveLayers(base, panel, part, layers, defenseScale, false);
    }

    // same for a maybe winded defender. like kcd: mail and plate hold what doesn't pierce while you have breath,
    // let some through once your spent
    public static Hit resolveLayers(double base, DamageProfile panel, BodyPart part, List<WornLayer> layers,
            double defenseScale, boolean winded) {
        int[] results = {NONE, NONE, NONE};
        List<LayerHit> hits = new ArrayList<>();
        int kind = panel.thrust() >= panel.slash() && panel.thrust() >= panel.strike() ? THRUST
                : panel.strike() > panel.slash() ? STRIKE : SLASH;
        double thrust = base * panel.thrust() / panel.total();
        double strike = base * panel.strike() / panel.total();
        double slash = base * panel.slash() / panel.total();
        double penThrust = Math.ceil(base * panel.thrust() * PENETRATION_PER_DAMAGE);
        double penStrike = Math.ceil(base * panel.strike() * PENETRATION_PER_DAMAGE);
        double penSlash = Math.ceil(base * panel.slash() * PENETRATION_PER_DAMAGE);
        double impact = 0;
        for (WornLayer worn : layers) {
            ArmorStats layer = worn.stats();
            ArmorStats.Cover cover = layer.coverOf(part);
            if (cover == null) {
                continue;
            }
            double before = thrust + strike + slash;
            double protection = cover.protection() * defenseScale * worn.holds();
            // let through even unpierced: cloth/padding any shock, mail/plate blunt shock, cuts/thrusts only when winded
            double most = 1 - passThrough(worn, winded);
            double mostBlunt = 1 - bluntPassThrough(worn, winded);
            thrust *= 1 - Math.min(most, reduction(penThrust, layer.defense().thrust() * protection));
            strike *= 1 - Math.min(mostBlunt, reduction(penStrike, layer.defense().strike() * protection));
            // even what gets through is softened by padding and plate curve, a mace too, by the layers impact soak
            strike *= 1 - cover.impactMitigation() * BLUNT_SOAK * worn.holds() * defenseScale;
            slash *= 1 - Math.min(most, reduction(penSlash, layer.defense().slash() * protection));
            impact = Math.max(impact, cover.impactMitigation() * (EquipmentItem.broken(worn.stack()) ? EquipmentItem.BROKEN_SHARE : 1));
            double stopped = before <= 0 ? 1 : 1 - (thrust + strike + slash) / before;
            int result = stopped >= 0.9 ? BLOCKED : stopped >= 0.3 ? WORN : PIERCED;
            int column = Math.clamp(worn.column(), 0, 2);
            results[column] = results[column] == NONE ? result : Math.min(results[column], result);
            hits.add(new LayerHit(worn.stack(), result));
        }
        double damage = (thrust + strike + slash) * part.damageMultiplier;
        if (winded && !hits.isEmpty()) {
            // spent = a quarter always gets through no matter how many layers
            damage = Math.max(damage, base * part.damageMultiplier * WINDED_FLOOR);
        }
        return new Hit(damage, part, impact, results, kind, hits);
    }

    // defense per kind averaged over some body parts (all equal), by coverage and wear. inventory and condition screen use it
    public static DamageProfile defenseOf(List<WornLayer> layers, Collection<BodyPart> parts) {
        double thrust = 0;
        double strike = 0;
        double slash = 0;
        for (BodyPart part : parts) {
            for (WornLayer worn : layers) {
                ArmorStats.Cover cover = worn.stats().coverOf(part);
                if (cover != null) {
                    double protection = cover.protection() * worn.holds();
                    thrust += worn.stats().defense().thrust() * protection;
                    strike += worn.stats().defense().strike() * protection;
                    slash += worn.stats().defense().slash() * protection;
                }
            }
        }
        int count = Math.max(1, parts.size());
        return new DamageProfile(thrust / count, strike / count, slash / count);
    }

    // parts per condition screen zone
    public static List<BodyPart> partsOfZone(int zone) {
        return Arrays.stream(BodyPart.values()).filter(part -> Wounds.zoneOf(part) == zone).toList();
    }

    // sound of the outer thing hit: plate rings, mail rattles, cloth thuds
    static void hitSound(LivingEntity target, Hit hit) {
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        for (LayerHit layer : hit.worn()) {
            if (layer.stack().isEmpty()) {
                continue;
            }
            String id = BuiltInRegistries.ITEM.getKey(layer.stack().getItem()).getPath();
            SoundEvent sound;
            float pitch;
            if (id.contains("mail") || id.contains("chain") || id.contains("coif")) {
                sound = SoundEvents.CHAIN_HIT;
                pitch = 1.1F;
            } else if (id.contains("iron") || id.contains("steel") || id.contains("gold") || id.contains("copper")
                    || net.picklejar.ignemadferrum.smithing.MailWork.metalOf(layer.stack()) != null) {
                sound = SoundEvents.ANVIL_PLACE;
                pitch = 1.7F + target.getRandom().nextFloat() * 0.2F;
            } else {
                sound = SoundEvents.WOOL_HIT;
                pitch = 0.8F;
            }
            level.playSound(null, target.getX(), target.getEyeY() - 0.4, target.getZ(), sound,
                    SoundSource.PLAYERS, layer.result() == BLOCKED ? 0.55F : 0.4F, pitch);
            if (sound != SoundEvents.WOOL_HIT) {
                // steel on metal = sparks
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(),
                        target.getEyeY() - 0.45, target.getZ(), layer.result() == BLOCKED ? 10 : 5, 0.2, 0.2, 0.2, 0.25);
                level.sendParticles(ParticleTypes.CRIT, target.getX(),
                        target.getEyeY() - 0.45, target.getZ(), 4, 0.15, 0.15, 0.15, 0.3);
            }
            return;
        }
    }

    // min share a layer lets through (kcd): cloth leather padding always 0.35. mail and plate hold unpierced while you have breath,
    // winded: mail 0.3 plate 0.2. by the thing (felt hat in helmet slot is still cloth) or by place if no thing
    public static double passThrough(WornLayer worn, boolean winded) {
        if (worn.stack().isEmpty()) {
            return worn.column() <= 0 || worn.column() >= 3 ? 0.35 : winded ? (worn.column() == 1 ? 0.3 : 0.2) : 0;
        }
        String path = BuiltInRegistries.ITEM.getKey(worn.stack().getItem()).getPath();
        if (path.contains("mail")) {
            return winded ? 0.3 : 0;
        }
        boolean metal = net.picklejar.ignemadferrum.smithing.MailWork.metalOf(worn.stack()) != null || path.startsWith("iron_") || path.startsWith("golden_")
                || path.startsWith("diamond_") || path.startsWith("netherite_") || path.startsWith("copper_");
        return metal ? (winded ? 0.2 : 0) : 0.35;
    }

    // blunt: plate and mail don't stop a mace (1/4, 2/5 when winded). cloth as usual
    public static double bluntPassThrough(WornLayer worn, boolean winded) {
        double any = passThrough(worn, false);
        if (any > 0) {
            return any;  // soft, any shock
        }
        return winded ? 0.4 : 0.25;
    }

    public static double reduction(double penetration, double defense) {
        if (defense <= 0) {
            return 0;
        }
        double over = penetration - defense;
        if (over <= 0) {
            return 1;
        }
        if (over <= 10) {
            return 1 - 0.5 * over / 10;
        }
        return Math.max(0, 0.5 * (1 - (over - 10) / Math.max(10, defense)));
    }

    // armour vs plain damage 0..0.8 when the fight is off: defense (3 kinds avg) x how much body it covers
    // TODO грубо як сокирою. броня середнім по тілу потім підкрутити шоб не було імбою
    static double plainProtection(LivingEntity target) {
        double held = 0;
        int parts = BodyPart.values().length;
        for (WornLayer layer : worn(target)) {
            var d = layer.stats().defense();
            double defense = (d.thrust() + d.strike() + d.slash()) / 3 / 100;
            double cover = 0;
            for (BodyPart part : BodyPart.values()) {
                var c = layer.stats().coverOf(part);
                cover += c == null ? 0 : c.protection();
            }
            held += defense * cover / parts;
        }
        return Math.min(0.8, held);
    }

    // armour slots first then our layers outside in
    public static List<WornLayer> worn(LivingEntity target) {
        List<WornLayer> layers = new ArrayList<>();
        if (target instanceof Player player) {
            add(layers, PlayerEquipment.of(player).get(EquipmentSlotKind.TABARD), 3);  // surcoat over all
        } else if (target instanceof Bandit bandit) {
            add(layers, bandit.worn(EquipmentSlotKind.TABARD), 3);
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            add(layers, target.getItemBySlot(slot), 2);
        }
        if (target instanceof Player player) {
            PlayerEquipment kept = PlayerEquipment.of(player);
            for (int column = 2; column >= 0; column--) {
                for (EquipmentSlotKind kind : EquipmentSlotKind.KEPT) {
                    if (kind.layer == column) {
                        add(layers, kept.get(kind), column);
                    }
                }
            }
        } else if (target instanceof Bandit bandit) {
            // bandits wear the same layers
            for (int column = 2; column >= 0; column--) {
                for (EquipmentSlotKind kind : EquipmentSlotKind.KEPT) {
                    if (kind.layer == column) {
                        add(layers, bandit.worn(kind), column);
                    }
                }
            }
        }
        return layers;
    }

    // outer first
    public static List<ArmorStats> wornLayers(LivingEntity target) {
        return worn(target).stream().map(WornLayer::stats).toList();
    }

    private static void add(List<WornLayer> layers, ItemStack stack, int column) {
        ArmorStats stats = CombatData.armor(stack);
        if (!stats.parts().isEmpty()) {
            layers.add(new WornLayer(stats, column, stack));
        }
    }

    // part at a point (where an arrow hit), seen from where it came
    static BodyPart partAt(LivingEntity target, Vec3 point, Vec3 from) {
        AABB box = target.getBoundingBox().inflate(0.05);
        double height = Math.clamp((point.y - box.minY) / Math.max(0.01, box.getYsize()), 0, 1);
        double yaw = Math.toRadians(target.getYRot());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double dx = point.x - target.getX();
        double dz = point.z - target.getZ();
        double side = Math.abs(dx * forwardZ - dz * forwardX) / Math.max(0.01, box.getXsize() / 2);
        Vec3 toSource = from.subtract(target.position()).normalize();
        return BodyPart.at(height, side, toSource.x * forwardX + toSource.z * forwardZ > 0.5);
    }

    static BodyPart aimedPart(LivingEntity attacker, LivingEntity target) {
        AABB box = target.getBoundingBox().inflate(0.05);
        Vec3 eye = attacker.getEyePosition();
        Vec3 point = box.clip(eye, eye.add(attacker.getViewVector(1.0F).scale(REACH)))
                .orElse(new Vec3(box.getCenter().x, Math.clamp(eye.y, box.minY, box.maxY), box.getCenter().z));
        double height = (point.y - box.minY) / Math.max(0.01, box.getYsize());
        double yaw = Math.toRadians(target.getYRot());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double dx = point.x - target.getX();
        double dz = point.z - target.getZ();
        double side = Math.abs(dx * forwardZ - dz * forwardX) / Math.max(0.01, box.getXsize() / 2);
        Vec3 toAttacker = attacker.position().subtract(target.position()).normalize();
        boolean front = toAttacker.x * forwardX + toAttacker.z * forwardZ > 0.5;
        return BodyPart.at(height, side, front);
    }

    // mobs don't aim, random (mostly body)
    static BodyPart randomPart(RandomSource random) {
        int roll = random.nextInt(100);
        if (roll < 6) {
            return BodyPart.SIDE_HEAD;
        }
        if (roll < 10) {
            return BodyPart.CROWN;
        }
        if (roll < 13) {
            return BodyPart.FACE;
        }
        if (roll < 40) {
            return BodyPart.CHEST;
        }
        if (roll < 55) {
            return BodyPart.ABDOMEN;
        }
        if (roll < 63) {
            return BodyPart.SHOULDER;
        }
        if (roll < 73) {
            return BodyPart.ARM;
        }
        if (roll < 76) {
            return BodyPart.HAND;
        }
        if (roll < 88) {
            return BodyPart.THIGH;
        }
        if (roll < 92) {
            return BodyPart.KNEE;
        }
        return roll < 98 ? BodyPart.CALF : BodyPart.FOOT;
    }
}
