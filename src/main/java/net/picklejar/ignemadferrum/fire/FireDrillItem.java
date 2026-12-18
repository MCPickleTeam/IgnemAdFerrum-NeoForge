package net.picklejar.ignemadferrum.fire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.picklejar.ignemadferrum.combat.Stamina;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public class FireDrillItem extends Item {
    private static final int RUB = 10;
    private static final int WARM_UP = 20;

    public FireDrillItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && aimed(player) != null) {
            player.startUsingItem(context.getHand());
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BRUSH;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000;
    }

    private static BlockHitResult aimed(Player player) {
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(player, EntitySelector.CAN_BE_PICKED, player.blockInteractionRange());
        return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block : null;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
        if (!(entity instanceof Player player)) {
            entity.releaseUsingItem();
            return;
        }
        BlockHitResult hit = aimed(player);
        if (hit == null) {
            entity.releaseUsingItem();
            return;
        }
        int elapsed = getUseDuration(stack, entity) - ticksRemaining;
        if (elapsed % RUB != 0) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        level.playSound(player, pos, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.6F, 0.7F);
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        var config = ModConfigs.getGameplay();
        if (!Stamina.spend(player, config.getFireDrillStamina())) {
            entity.releaseUsingItem();
            return;
        }
        server.sendParticles(ParticleTypes.SMOKE, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z, 2, 0.03, 0.02, 0.03, 0.005);
        if (elapsed < WARM_UP || level.getRandom().nextDouble() >= config.getFireDrillChance()) {
            return;
        }
        UseOnContext context = new UseOnContext(player, player.getUsedItemHand(), hit);
        BlockState state = level.getBlockState(pos);
        boolean lit = state.getToolModifiedState(context, ItemAbilities.FIRESTARTER_LIGHT, false) != null;
        if (!lit) {
            BlockPos above = pos.relative(hit.getDirection());
            if (BaseFireBlock.canBePlacedAt(level, above, player.getDirection())) {
                level.setBlock(above, BaseFireBlock.getState(level, above), 11);
                lit = true;
            }
        }
        if (lit) {
            level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
            stack.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
            entity.releaseUsingItem();
        }
    }
}
