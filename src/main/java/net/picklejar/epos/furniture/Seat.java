package net.picklejar.epos.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.picklejar.epos.combat.CombatMode;
import net.picklejar.epos.entity.ModEntities;

public class Seat extends Entity {
    private static final double UNDER = 0.1;
    private boolean ground;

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

    public static InteractionResult sit(Level level, BlockPos pos, Direction facing, Player player) {
        if (player.isSecondaryUseActive() || player.isPassenger() || !level.getEntitiesOfClass(Seat.class, new AABB(pos)).isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel) {
            rest(player, pos, facing.toYRot());
        }
        return InteractionResult.SUCCESS;
    }

    public static void rest(LivingEntity sitter, BlockPos pos, float facing) {
        Seat seat = new Seat(ModEntities.SEAT.get(), sitter.level());
        seat.snapTo(pos.getX() + 0.5, pos.getY() + Sittable.HEIGHT, pos.getZ() + 0.5, facing, 0.0F);
        sitter.level().addFreshEntity(seat);
        sitter.startRiding(seat);
    }

    public static void floor(LivingEntity sitter) {
        Seat seat = new Seat(ModEntities.SEAT.get(), sitter.level());
        seat.ground = true;
        seat.snapTo(sitter.getX(), sitter.getY(), sitter.getZ(), sitter.getYRot(), 0.0F);
        sitter.level().addFreshEntity(seat);
        sitter.startRiding(seat);
    }

    public static void toggle(ServerPlayer player) {
        if (player.getVehicle() instanceof Seat) {
            player.stopRiding();
        } else if (!player.isPassenger() && player.onGround() && !player.isSpectator() && !player.isSleeping() && !player.isInWater()
                && !player.isSecondaryUseActive() && !moving(player) && !CombatMode.in(player)) {
            floor(player);
        }
    }

    private static boolean moving(ServerPlayer player) {
        Input input = player.getLastClientInput();
        return input.forward() || input.backward() || input.left() || input.right() || input.jump();
    }

    private boolean holds() {
        return ground ? !level().noCollision(this, new AABB(getX(), getY() - UNDER, getZ(), getX(), getY(), getZ()).inflate(EntityType.PLAYER.getWidth() / 2.0, 0.0, EntityType.PLAYER.getWidth() / 2.0))
                && !(getFirstPassenger() instanceof ServerPlayer player && moving(player))
                : level().getBlockState(blockPosition()).getBlock() instanceof Sittable;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (getPassengers().isEmpty() || !holds())) {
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
