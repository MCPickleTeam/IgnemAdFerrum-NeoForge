package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.picklejar.ignemadferrum.entity.ModEntities;

public class Seat extends Entity {
    public Seat(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity().getVehicle() instanceof Seat) {
                event.getEntity().stopRiding();
            }
        });
    }

    static InteractionResult sit(Level level, BlockPos pos, Direction facing, Player player) {
        if (player.isSecondaryUseActive() || player.isPassenger() || !level.getEntitiesOfClass(Seat.class, new AABB(pos)).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel) {
            Seat seat = new Seat(ModEntities.SEAT.get(), level);
            seat.snapTo(pos.getX() + 0.5, pos.getY() + Sittable.HEIGHT, pos.getZ() + 0.5, facing.toYRot(), 0.0F);
            level.addFreshEntity(seat);
            player.startRiding(seat);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (getPassengers().isEmpty() || !(level().getBlockState(blockPosition()).getBlock() instanceof Sittable))) {
            ejectPassengers();
            discard();
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity sitter && level().getBlockState(blockPosition()).getBlock() instanceof Sittable place
                && place.backed()) {
            sitter.setYBodyRot(getYRot());
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
