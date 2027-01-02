package net.picklejar.epos.combat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.entity.ThrownSpear;
import net.picklejar.epos.skills.Perk;
import net.picklejar.epos.skills.Skills;

public final class Archery {
    private static final double DRAW_COST = 0.15;
    private static final double HOLD_COST = 0.45;
    private static final double GLANCE_BELOW = 0.25;

    private Archery() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Archery::onTick);
    }

    public static boolean drawingBow(LivingEntity entity) {
        return entity.isUsingItem() && entity.getUseItem().getItem() instanceof BowItem;
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) {
            return;
        }
        ItemStack using = player.getUseItem();
        boolean drawing = player.isUsingItem()
                && (using.getItem() instanceof BowItem || using.getItem() instanceof CrossbowItem);
        if (!drawing) {
            return;
        }
        if (player.getTicksUsingItem() == 5) {
            Guide.did(player, "bow_drawn");
        }
        boolean full = player.getTicksUsingItem() >= net.picklejar.epos.smithing.Bows.full(using) && using.getItem() instanceof BowItem;
        Stamina.spend(player, (full ? HOLD_COST : DRAW_COST) * (Skills.has(player, Perk.Kind.BOW_ENDURANCE) ? 0.7 : 1.0));
        if (Stamina.winded(player)) {
            player.stopUsingItem();
        }
    }

    static DamageProfile panel(Projectile projectile) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(projectile.getType()).getPath();
        return switch (id) {
            case "arrow", "spectral_arrow" -> new DamageProfile(1.1, 0.1, 0.0);
            case "trident" -> new DamageProfile(1.2, 0.5, 0.0);
            case "thrown_spear" -> new DamageProfile(1.3, 0.3, 0.0);
            default -> new DamageProfile(0.0, 0.5, 0.0);
        };
    }

    static void onProjectileHit(LivingIncomingDamageEvent event, Projectile projectile) {
        LivingEntity target = event.getEntity();
        if (!target.typeHolder().is(CombatDamage.HUMANOID)) {
            return;
        }
        Vec3 from = projectile.getOwner() != null ? projectile.getOwner().position()
                : projectile.position().subtract(projectile.getDeltaMovement());
        BodyPart part = CombatDamage.partAt(target, projectile.position(), from);
        LivingEntity owner = projectile.getOwner() instanceof LivingEntity living ? living : null;
        boolean spear = projectile instanceof ThrownSpear;
        double base = event.getAmount() * (owner != null && !spear && projectile instanceof AbstractArrow
                ? Skills.bowDamage(owner)
                        * (Skills.has(owner, Perk.Kind.LONG_SHOT) && owner.distanceTo(target) > 20 ? 1.15 : 1.0) : 1.0)
                * (projectile.getWeaponItem() == null ? 1.0 : WeaponWear.holds(projectile.getWeaponItem())
                        * net.picklejar.epos.smithing.Edge.bites(projectile.getWeaponItem(), panel(projectile)));
        CombatDamage.Hit hit = CombatDamage.resolveLayers(base, panel(projectile), part, CombatDamage.worn(target),
                1 - Stamina.armourReduction(target), Stamina.winded(target));
        LivingEntity shooter = projectile.getOwner() instanceof LivingEntity living ? living : null;
        if (hit.damage() < base * GLANCE_BELOW && hit.layers()[2] == CombatDamage.BLOCKED) {
            event.setCanceled(true);
            if (target.level() instanceof ServerLevel level) {
                level.playSound(null, target.getX(), target.getEyeY(), target.getZ(), SoundEvents.ANVIL_LAND,
                        SoundSource.PLAYERS, 0.25F, 1.9F);
            }
        } else {
            event.setAmount((float) hit.damage());
            event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> 0.0F);
        }
        HitFlow.send(shooter, target, hit);
        CombatDamage.hitSound(target, hit);
        if (!event.isCanceled()) {
            Wounds.afterHit(target, hit);
            if (shooter != null && spear) {
                Skills.thrown(shooter, shooter.distanceTo(target));
            } else if (shooter != null && projectile instanceof AbstractArrow) {
                Skills.shot(shooter, shooter.distanceTo(target));
            }
        }
    }
}
