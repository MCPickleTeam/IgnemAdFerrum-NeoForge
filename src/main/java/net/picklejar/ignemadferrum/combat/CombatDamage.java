package net.picklejar.ignemadferrum.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.equipment.PlayerEquipment;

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
    /** Entities with a humanoid body (parts, worn armour); data-pack tag {@code iaf:humanoid}. */
    public static final TagKey<EntityType<?>> HUMANOID =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "humanoid"));
    private static final double REACH = 6.0;
    private static final double PENETRATION_PER_DAMAGE = 6.0;
    /** How much of a layer's impact mitigation it takes off the blunt share of a blow that gets through it. */
    private static final double BLUNT_SOAK = 0.7;
    /** The least share of a blow on armour that tells on a winded body, however many layers it meets. */
    private static final double WINDED_FLOOR = 0.25;
    private static final EquipmentSlot[] ARMOR_SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private CombatDamage() {
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        DamageSource source = event.getSource();
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile) {
            Archery.onProjectileHit(event, projectile);
            return;
        }
        if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() != attacker
                || !(source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK)
                        || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO))) {
            return;
        }
        if (event.getEntity() instanceof Player dodger && Dodge.evading(dodger)) {
            event.setCanceled(true);                           // thrown aside: the blow misses
            net.picklejar.ignemadferrum.skills.Skills.dodged(dodger);
            Guard.tell(dodger, "combat.iaf.dodged");
            return;
        }
        LivingEntity target = event.getEntity();
        if (!target.getType().builtInRegistryHolder().is(HUMANOID)) {
            return;
        }
        WeaponStats weapon = CombatData.weapon(attacker.getMainHandItem());
        if (weapon.panel().total() <= 0) {
            return;
        }
        // the direction picked on the combat rose: what kind of damage, how hard, and where
        AttackDirection direction = AttackDirection.of(attacker);
        DamageProfile panel = direction.panel(weapon.panel());
        // a tired attacker hits weaker; a tired defender's armour holds worse
        double base = event.getAmount() * Stamina.attackMultiplier(attacker) * Wounds.attackMultiplier(attacker)
                * Swing.masterDamage()
                * direction.effectiveness(weapon.panel())
                * net.picklejar.ignemadferrum.skills.Skills.meleeDamage(attacker, weapon.style());   // the hand that throws it
        BodyPart part = attacker instanceof Player && net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.BODY_AIM)
                ? direction.part(aimedPart(attacker, target)) : randomPart(attacker.getRandom());
        // perks that pick a kind of foe: is the struck part under mail or plate?
        boolean armoured = worn(target).stream().anyMatch(layer -> layer.column() == 2 && layer.stats().coverOf(part) != null);
        base *= net.picklejar.ignemadferrum.skills.Skills.againstArmour(attacker, weapon.style(), armoured);
        Hit hit = resolveLayers(base, panel, part, worn(target), 1 - Stamina.armourReduction(target), Stamina.winded(target));
        // what the armour held still shakes the body: the defender loses breath for the blow it soaked
        double soaked = base * part.damageMultiplier - hit.damage();
        if (soaked > 0.1) {
            Stamina.spend(target, soaked * 0.8);
        }
        HitFlow.send(attacker, target, hit);
        Wounds.afterHit(target, hit);
        hitSound(target, hit);
        // the struck body flinches from the blow, as everyone sees
        Swing.broadcast(target, net.picklejar.ignemadferrum.network.SwingS2C.HIT, direction, 7,
                (hit.damage() > 0 ? 1 : 0) | (hit.damage() > 0.5 && hit.kind() != STRIKE ? 2 : 0));   // 1 hurt, 2 bled
        event.setAmount((float) hit.damage());
        if (hit.damage() > 0) {
            Guard.afterHit(attacker, target, hit);
        }
        net.picklejar.ignemadferrum.skills.Skills.landed(attacker, weapon.style(), hit.damage());
        // the layers above took the place of vanilla armour points against this blow
        event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0.0F);
    }

    /** What a blow does once it is through: damage after the layers and the part, and the impact the layers soaked. */
    public record Hit(double damage, BodyPart part, double impactMitigation, int[] layers, int kind,
                      List<LayerHit> worn) {
        public Hit(double damage, BodyPart part, double impactMitigation) {
            this(damage, part, impactMitigation, new int[]{NONE, NONE, NONE}, SLASH, List.of());
        }
    }

    /** What a blow did to one worn thing (for its wear). */
    public record LayerHit(ItemStack stack, int result) {
    }

    /** What a layer did to a blow (by place: 0 clothing, 1 under-armour, 2 armour). */
    public static final int NONE = -1;
    public static final int BLOCKED = 0;
    public static final int WORN = 1;
    public static final int PIERCED = 2;
    /** The kind of damage that leads a blow. */
    public static final int SLASH = 0;
    public static final int THRUST = 1;
    public static final int STRIKE = 2;

    /** A worn thing and its place in the layers (0 clothing, 1 under-armour, 2 armour). */
    public record WornLayer(ArmorStats stats, int column, ItemStack stack) {
        public WornLayer(ArmorStats stats, int column) {
            this(stats, column, ItemStack.EMPTY);
        }

        /** How whole the thing is (1 new .. 0 worn through); worn armour holds worse. */
        public double condition() {
            return stack.isEmpty() || !stack.isDamageableItem() ? 1.0
                    : 1.0 - stack.getDamageValue() / (double) Math.max(1, stack.getMaxDamage());
        }
    }

    /** Damage of a blow of {@code base} damage with this panel on this part, through these layers. */
    public static Hit resolve(double base, DamageProfile panel, BodyPart part, List<ArmorStats> layers) {
        return resolve(base, panel, part, layers, 1.0);
    }

    /** As above, with every layer's defense scaled by {@code defenseScale} (a tired defender). */
    public static Hit resolve(double base, DamageProfile panel, BodyPart part, List<ArmorStats> layers, double defenseScale) {
        List<WornLayer> placed = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++) {
            placed.add(new WornLayer(layers.get(i), Math.max(0, 2 - i)));
        }
        return resolveLayers(base, panel, part, placed, defenseScale);
    }

    /** As above, knowing where each layer is worn, so the hit can tell what each place did (a defender with breath). */
    public static Hit resolveLayers(double base, DamageProfile panel, BodyPart part, List<WornLayer> layers,
            double defenseScale) {
        return resolveLayers(base, panel, part, layers, defenseScale, false);
    }

    /**
     * As above, for a defender who may be winded: as in Kingdom Come, mail and plate hold a blow they are not pierced
     * by while the wearer has breath left, and let some of it through once the wearer is spent.
     */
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
            double protection = cover.protection() * defenseScale * (0.35 + 0.65 * worn.condition());
            // what a layer lets through even unpierced: cloth and padding the shock of any blow; mail and plate the shock
            // of a blunt one, and of cuts and thrusts only once the wearer is winded
            double most = 1 - passThrough(worn, winded);
            double mostBlunt = 1 - bluntPassThrough(worn, winded);
            thrust *= 1 - Math.min(most, reduction(penThrust, layer.defense().thrust() * protection));
            strike *= 1 - Math.min(mostBlunt, reduction(penStrike, layer.defense().strike() * protection));
            // a blow that gets through is still softened by what spreads its force (padding, the curve of a plate):
            // even a mace that beats the armour loses part of its shock to it, by how well the layer soaks impacts
            strike *= 1 - cover.impactMitigation() * BLUNT_SOAK * (0.35 + 0.65 * worn.condition()) * defenseScale;
            slash *= 1 - Math.min(most, reduction(penSlash, layer.defense().slash() * protection));
            impact = Math.max(impact, cover.impactMitigation());
            double stopped = before <= 0 ? 1 : 1 - (thrust + strike + slash) / before;
            int result = stopped >= 0.9 ? BLOCKED : stopped >= 0.3 ? WORN : PIERCED;
            int column = Math.clamp(worn.column(), 0, 2);
            results[column] = results[column] == NONE ? result : Math.min(results[column], result);
            hits.add(new LayerHit(worn.stack(), result));
        }
        double damage = (thrust + strike + slash) * part.damageMultiplier;
        if (winded && !hits.isEmpty()) {
            // spent, a body can no longer take a blow on its armour: however many layers, a quarter of it tells
            damage = Math.max(damage, base * part.damageMultiplier * WINDED_FLOOR);
        }
        return new Hit(damage, part, impact, results, kind, hits);
    }

    /**
     * The defense these layers give against each kind of damage, averaged over some parts of the body (every part
     * counts the same), as the combat rule sees it: each layer's defense by how well it covers the part and how worn
     * it is. What the inventory and the condition screen show.
     */
    public static DamageProfile defenseOf(List<WornLayer> layers, java.util.Collection<BodyPart> parts) {
        double thrust = 0;
        double strike = 0;
        double slash = 0;
        for (BodyPart part : parts) {
            for (WornLayer worn : layers) {
                ArmorStats.Cover cover = worn.stats().coverOf(part);
                if (cover != null) {
                    double protection = cover.protection() * (0.35 + 0.65 * worn.condition());
                    thrust += worn.stats().defense().thrust() * protection;
                    strike += worn.stats().defense().strike() * protection;
                    slash += worn.stats().defense().slash() * protection;
                }
            }
        }
        int count = Math.max(1, parts.size());
        return new DamageProfile(thrust / count, strike / count, slash / count);
    }

    /** The parts of the body in a zone of the condition screen (head, torso, arms, legs, feet). */
    public static List<BodyPart> partsOfZone(int zone) {
        return java.util.Arrays.stream(BodyPart.values()).filter(part -> Wounds.zoneOf(part) == zone).toList();
    }

    /** The sound of the outermost thing the blow met: plate rings, mail rattles, cloth thuds. */
    static void hitSound(LivingEntity target, Hit hit) {
        if (!(target.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        for (LayerHit layer : hit.worn()) {
            if (layer.stack().isEmpty()) {
                continue;
            }
            String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(layer.stack().getItem()).getPath();
            net.minecraft.sounds.SoundEvent sound;
            float pitch;
            if (id.contains("mail") || id.contains("chain") || id.contains("coif")) {
                sound = net.minecraft.sounds.SoundEvents.CHAIN_HIT;
                pitch = 1.1F;
            } else if (id.contains("iron") || id.contains("steel") || id.contains("gold") || id.contains("copper")
                    || id.startsWith("rusty_")) {
                sound = net.minecraft.sounds.SoundEvents.ANVIL_PLACE;
                pitch = 1.7F + target.getRandom().nextFloat() * 0.2F;
            } else {
                sound = net.minecraft.sounds.SoundEvents.WOOL_HIT;
                pitch = 0.8F;
            }
            level.playSound(null, target.getX(), target.getEyeY() - 0.4, target.getZ(), sound,
                    net.minecraft.sounds.SoundSource.PLAYERS, layer.result() == BLOCKED ? 0.55F : 0.4F, pitch);
            if (sound != net.minecraft.sounds.SoundEvents.WOOL_HIT) {
                // steel on mail or plate throws sparks
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, target.getX(),
                        target.getEyeY() - 0.45, target.getZ(), layer.result() == BLOCKED ? 10 : 5, 0.2, 0.2, 0.2, 0.25);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, target.getX(),
                        target.getEyeY() - 0.45, target.getZ(), 4, 0.15, 0.15, 0.15, 0.3);
            }
            return;
        }
    }

    /**
     * The least share of a blow a layer lets through, as in Kingdom Come: cloth, leather and padding always pass its
     * shock (0.35); mail and plate hold what does not pierce them while the wearer has breath, and once the wearer is
     * winded let some through (mail 0.3, plate 0.2). Told by the thing itself (a felt hat sits in the helmet's place but
     * is cloth), or by its place when there is no thing (0 clothing, 1 mail, 2 plate).
     */
    public static double passThrough(WornLayer worn, boolean winded) {
        if (worn.stack().isEmpty()) {
            return worn.column() <= 0 || worn.column() >= 3 ? 0.35 : winded ? (worn.column() == 1 ? 0.3 : 0.2) : 0;
        }
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(worn.stack().getItem()).getPath();
        if (path.contains("mail")) {
            return winded ? 0.3 : 0;
        }
        boolean metal = path.startsWith("rusty_") || path.startsWith("iron_") || path.startsWith("golden_")
                || path.startsWith("diamond_") || path.startsWith("netherite_") || path.startsWith("copper_");
        return metal ? (winded ? 0.2 : 0) : 0.35;
    }

    /**
     * The least share of a blunt blow a layer lets through: plate and mail do not stop the shock of a mace (a quarter
     * of it, two fifths once the wearer is winded); cloth and padding as for any blow.
     */
    public static double bluntPassThrough(WornLayer worn, boolean winded) {
        double any = passThrough(worn, false);
        if (any > 0) {
            return any;                                         // soft: the shock of any blow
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

    /** What the target wears: armour (vanilla slots) first, then the mod's layers from the outside in. */
    public static List<WornLayer> worn(LivingEntity target) {
        List<WornLayer> layers = new ArrayList<>();
        if (target instanceof Player player) {
            add(layers, PlayerEquipment.of(player).get(EquipmentSlotKind.TABARD), 3);   // the surcoat over it all
        } else if (target instanceof net.picklejar.ignemadferrum.entity.Bandit bandit) {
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
        } else if (target instanceof net.picklejar.ignemadferrum.entity.Bandit bandit) {
            // a bandit wears the same layers a player does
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

    /** The worn things alone, outermost first. */
    public static List<ArmorStats> wornLayers(LivingEntity target) {
        return worn(target).stream().map(WornLayer::stats).toList();
    }

    private static void add(List<WornLayer> layers, ItemStack stack, int column) {
        ArmorStats stats = CombatData.armor(stack);
        if (!stats.parts().isEmpty()) {
            layers.add(new WornLayer(stats, column, stack));
        }
    }

    /** The part the attacker's aim meets on the target's body. */
    /** The part of the target's body at a point (where an arrow struck), seen from where the blow came. */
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

    /** Mobs do not aim: where their blows land, by chance (mostly the body). */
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
