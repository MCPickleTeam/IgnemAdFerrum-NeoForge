package net.picklejar.ignemadferrum.combat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Perk;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Guarding with a weapon, as in Kingdom Come: held right click raises the weapon (the vanilla "blocks attacks"
 * component gives it the guard, against blows from the front). A guard raised just as the blow comes (the first
 * {@link #PERFECT_WINDOW_TICKS} ticks) is perfect: it stops the whole blow, costs little and staggers the attacker.
 * Otherwise the weapon stops its share of the blow ({@code block_impact_mitigation}) for stamina in proportion to the
 * blow's impact; without the stamina, the guard breaks and the defender staggers. Heavy blows that land stagger too.
 */
public final class Guard {
    public static final int PERFECT_WINDOW_TICKS = 6;
    private static final double PERFECT_COST = 4.0;
    // impact through armour that staggers
    private static final double STAGGER_IMPACT = 15.0;
    // our weapons (DataCraft) and axes until the new sets
    private static final List<String> GUARDING_WEAPONS = List.of("iaf:iron_messer", "iaf:steel_zwiehander",
            "iaf:rusty_hunting_sword", "iaf:rusty_short_sword", "iaf:rusty_mace", "iaf:rusty_longsword", "iaf:rusty_halberd",
            "iaf:rusty_axe", "iaf:rusty_spear", "iaf:smith_hammer", "iaf:war_hammer",
            "minecraft:wooden_axe", "minecraft:stone_axe", "minecraft:copper_axe", "minecraft:iron_axe",
            "minecraft:golden_axe", "minecraft:diamond_axe", "minecraft:netherite_axe");

    private Guard() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(Guard::addGuard);
        NeoForge.EVENT_BUS.addListener(Guard::onBlock);
    }

    // guard: instant, front, damage to onBlock
    private static void addGuard(ModifyDefaultComponentsEvent event) {
        BlocksAttacks guard = new BlocksAttacks(0.0F, 1.0F,
                List.of(new BlocksAttacks.DamageReduction(100.0F, Optional.empty(), 0.0F, 1.0F)),
                BlocksAttacks.ItemDamageFunction.DEFAULT, Optional.empty(), Optional.empty(), Optional.empty());
        for (String id : GUARDING_WEAPONS) {
            Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
            if (BuiltInRegistries.ITEM.containsKey(Identifier.parse(id))) {
                event.modify(item, (builder, lookup, target) -> builder.set(DataComponents.BLOCKS_ATTACKS, guard));
            }
        }
    }

    private static void onBlock(LivingShieldBlockEvent event) {
        LivingEntity defender = event.getEntity();
        ItemStack guard = defender.getItemBlockingWith();
        if (SpearItem.drawing(defender)) {
            event.setBlocked(false);  // spear drawn to throw, no guard
            return;
        }
        boolean isShield = guard != null && CombatData.isShield(guard);
        if (!Features.on(Features.Feature.COMBAT) && guard != null && event.getBlocked()) {
            event.setBlockedDamage(event.getOriginalBlockedDamage() * (isShield ? 0.8F : 0.5F));  // fight off, guard just softens
            return;
        }
        if (guard == null || !event.getBlocked() || !(isShield || CombatData.isWeapon(guard))) {
            return;  // vanilla shield vanilla rules
        }
        ShieldStats shield = isShield ? CombatData.shield(guard) : ShieldStats.NONE;
        if (Swing.isMasterStrike()) {
            // master strike goes round the guard
            event.setBlocked(false);
            tell(defender, "combat.iaf.master_struck");
            return;
        }
        double damage = event.getOriginalBlockedDamage();
        LivingEntity attacker = event.getDamageSource().getEntity() instanceof LivingEntity living ? living : null;
        double impact = attacker == null ? 10 : CombatData.weapon(attacker.getMainHandItem()).baseImpact();
        WeaponStats weapon = CombatData.weapon(guard);
        // weapon guards the rose side and parries only from there. shield covers its cone in front from any side
        boolean rightSide;
        if (isShield) {
            if (attacker != null && !withinShield(defender, attacker, shield)) {
                event.setBlocked(false);  // round the edge
                return;
            }
            rightSide = true;
        } else {
            rightSide = attacker == null || guardsSide(defender, attacker);
        }
        int window = (int) Math.round(Skills.perfectWindow(defender) * (isShield ? shield.perfectWindow() : 1.0));
        double guardMitigation = isShield ? shield.blockImpactMitigation() : weapon.blockImpactMitigation();
        if (rightSide && defender.getTicksUsingItem() <= window) {
            Skills.guarded(defender, isShield ? WeaponStats.SHIELD : weapon.style(), true);
            event.setBlockedDamage((float) damage);
            Stamina.spend(defender, Skills.has(defender, Perk.Kind.BATTLE_READY) ? 0 : PERFECT_COST);
            Swing.openMasterStrike(defender);
            NeoForge.EVENT_BUS.post(new IafEvents.Guarded(defender, attacker, true, isShield));
            if (attacker != null) {
                Stamina.spend(attacker, 15.0);  // thrown back, costs the striker
            }
            if (attacker != null) {
                stagger(attacker, 20);
            }
            sound(defender, true);
            tell(defender, "combat.iaf.perfect_block");
            if (attacker != null) {
                tell(attacker, "combat.iaf.parried");
            }
            return;
        }
        double cost = impact * (1.0 - guardMitigation * 0.5) * (1 + Stamina.armourCostIncrease(defender))
                * Skills.blockCost(defender, weapon.style())
                * (attacker != null && Skills.has(attacker, Perk.Kind.BRUTE) ? 1.25 : 1.0); // brute hits the guard harder
        if (!Stamina.spend(defender, cost)) {
            // out of stamina, guard beaten down
            event.setBlockedDamage(0.0F);
            if (defender instanceof Player player) {
                // big shield beaten down stays down a bit
                player.getCooldowns().addCooldown(guard, Math.max(30, shield.exhaustedDisableTicks()));
                player.stopUsingItem();
            }
            stagger(defender, 25);
            sound(defender, false);
            tell(defender, "combat.iaf.guard_broken");
            return;
        }
        // wrong side still catches it, badly: half
        double mitigation = guardMitigation * (rightSide ? 1.0 : 0.5);
        event.setBlockedDamage((float) (damage * mitigation));
        Skills.guarded(defender, isShield ? WeaponStats.SHIELD : weapon.style(), false);
        if (attacker != null) {
            // hitting a guard tires the striker too
            Stamina.spend(attacker, 6.0 + impact * 0.15);
        }
        if (!rightSide) {
            tell(defender, "combat.iaf.wrong_side");
        }
        sound(defender, false);
        NeoForge.EVENT_BUS.post(new IafEvents.Guarded(defender, attacker, false, isShield));
    }

    // attacker in the shield cone (90 each way for a full one)?
    static boolean withinShield(LivingEntity defender, LivingEntity attacker, ShieldStats shield) {
        Vec3 look = defender.getViewVector(1.0F).multiply(1, 0, 1).normalize();
        Vec3 to = attacker.position().subtract(defender.position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 0.01) {
            return true;
        }
        double half = Math.toRadians(90.0 * Math.clamp(shield.blockingAngle(), 0.1, 1.0));
        return to.normalize().dot(look) >= Math.cos(half);
    }

    // guard on the side the blow comes from?
    public static boolean guardsSide(LivingEntity defender, LivingEntity attacker) {
        if (!Features.on(Features.Feature.DIRECTIONAL_COMBAT)) {
            return true;  // no sides, front guard holds
        }
        return AttackDirection.of(defender) == AttackDirection.of(attacker).asSeenByDefender();
    }

    // stagger if enough impact gets through
    public static void afterHit(LivingEntity attacker, LivingEntity target, CombatDamage.Hit hit) {
        double impact = CombatData.weapon(attacker.getMainHandItem()).baseImpact() * (1 - hit.impactMitigation());
        Stamina.spend(target, impact * 0.2);
        if (impact >= STAGGER_IMPACT) {
            stagger(target, (int) Math.min(30, 6 + impact * 0.4));
            tell(target, "combat.iaf.staggered");
        }
    }

    // off balance: slowed and next swing restarts
    private static final Map<UUID, Long> STAGGERED_UNTIL = new HashMap<>();

    public static boolean staggered(LivingEntity entity) {
        return entity.level().getGameTime() < STAGGERED_UNTIL.getOrDefault(entity.getUUID(), Long.MIN_VALUE);
    }

    public static void stagger(LivingEntity entity, int ticks) {
        STAGGERED_UNTIL.put(entity.getUUID(), entity.level().getGameTime() + ticks);
        STAGGERED_UNTIL.values().removeIf(until -> until < entity.level().getGameTime() - 200);
        entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 2, false, false, false));
        Swing.broadcast(entity, SwingS2C.STAGGER, AttackDirection.of(entity), ticks, 0);
        if (entity instanceof Mob mob) {
            MobGuard.staggered(mob, ticks);
        }
        if (entity instanceof Player player) {
            player.resetAttackStrengthTicker();
        }
    }

    // short line over the hotbar
    static void tell(LivingEntity entity, String key, Object... args) {
        if (entity instanceof Player player) {
            player.sendOverlayMessage(Component.translatable(key, args));
        }
    }

    private static void sound(LivingEntity defender, boolean perfect) {
        sparks(defender, perfect);
        Swing.broadcast(defender, SwingS2C.BLOCK, AttackDirection.of(defender), 10,
                Swing.style(defender.getMainHandItem()));
        if (defender.level() instanceof ServerLevel level) {
            level.playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                    perfect ? SoundEvents.ANVIL_PLACE : SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS,
                    perfect ? 0.5F : 0.9F, perfect ? 1.6F : 1.1F);
        }
    }

    // blade on blade, sparks in front of the guard (more on perfect)
    static void sparks(LivingEntity defender, boolean perfect) {
        if (defender.level() instanceof ServerLevel level) {
            Vec3 at = defender.getEyePosition().add(defender.getViewVector(1.0F).scale(0.7)).add(0, -0.35, 0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z,
                    perfect ? 22 : 12, 0.12, 0.12, 0.12, perfect ? 0.6 : 0.35);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, perfect ? 10 : 5,
                    0.1, 0.1, 0.1, 0.4);
            if (perfect) {
                level.sendParticles(ColorParticleOption.create(
                        ParticleTypes.FLASH, 0xFFFFF0C8), at.x, at.y, at.z, 1, 0, 0, 0, 0);
            }
        }
    }
}
