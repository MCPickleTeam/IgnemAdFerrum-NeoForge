package net.picklejar.ignemadferrum.combat;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.picklejar.ignemadferrum.entity.ThrownSpear;

/**
 * A spear, as in the Lord of the Rings mod: a polearm to fight with, and a thing to throw. In combat mode (locked on
 * or ready) the right button holds it on guard like any weapon; out of it the right button raises it over the
 * shoulder to throw (the vanilla trident throw, as Kingdom Come Combat has it), the longer
 * the harder (full in a second), and letting go throws it. It hits as hard as it flies: its blow times its speed,
 * times 0.7, and stays where it fell, to be picked up.
 */
public class SpearItem extends Item {
    // ticks to draw the throw full
    public static final int DRAW_TICKS = 20;
    // how fast a full throw flies (blocks a tick)
    static final float POWER = 2.2F;

    public SpearItem(Item.Properties properties) {
        super(properties);
    }

    static void register() {
        ItemFactories.register("iaf:spear", (entry, properties) -> new SpearItem(properties));
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return animation();
    }

    public static ItemUseAnimation animation() {
        return CombatMode.local ? ItemUseAnimation.BLOCK : ItemUseAnimation.TRIDENT;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        InteractionResult drawn = draw(player, hand);
        return drawn != null ? drawn : super.use(level, player, hand);
    }

    public static InteractionResult draw(Player player, InteractionHand hand) {
        if (CombatMode.in(player)) {
            return null;
        }
        if (player.getItemInHand(hand).nextDamageWillBreak()) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    // whether the player is drawing a spear back to throw it (not guarding with it)
    public static boolean drawing(LivingEntity entity) {
        return entity instanceof Player player && player.isUsingItem() && throwing(player.getUseItem())
                && !CombatMode.in(player);
    }

    public static boolean throwing(ItemStack stack) {
        return stack.getItem() instanceof SpearItem || net.picklejar.ignemadferrum.smithing.ModularTools.throwable(stack);
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        return release(stack, level, entity, remainingTime);
    }

    public static boolean release(ItemStack stack, Level level, LivingEntity entity, int remainingTime) {
        if (!(entity instanceof Player player) || CombatMode.in(player)) {
            return false;
        }
        float charge = (72000 - remainingTime) / (float) DRAW_TICKS;
        if (charge < 0.1F) {
            return false;
        }
        charge = Math.min((charge * charge + charge * 2.0F) / 3.0F, 1.0F);
        if (level instanceof ServerLevel server) {
            double blow = stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                    .compute(Attributes.ATTACK_DAMAGE, 1.0, EquipmentSlot.MAINHAND);
            stack.hurtWithoutBreaking(1, player);
            ItemStack thrown = stack.consumeAndReturn(1, player);
            ThrownSpear spear = Projectile.spawnProjectileFromRotation(ThrownSpear::new, server, thrown, player, 0.0F,
                    charge * POWER, 1.0F);
            spear.setBlow(blow * 0.7);
            spear.setCritArrow(charge >= 1.0F);
            if (player.hasInfiniteMaterials()) {
                spear.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            }
            level.playSound(null, spear, SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 1.0F,
                    1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + charge * 0.5F);
            Stamina.spend(player, 8.0 * charge);
        }
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        return true;
    }
}
