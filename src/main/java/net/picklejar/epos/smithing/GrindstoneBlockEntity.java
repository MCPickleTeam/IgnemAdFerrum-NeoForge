package net.picklejar.epos.smithing;

import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.combat.Stamina;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class GrindstoneBlockEntity extends BlockEntity {
    private static final float PUSH = 9;
    private static final float FASTEST = 30;
    private static final float SLOWS = 0.94F;
    private static final float STILL = 0.3F;
    private static final float PRESSED = 0.9F;
    private static final int LET_GO = 6;
    public static final float SLOW = 5;
    public static final float BEST = 12;
    public static final float HOT = 24;
    private static final float TOUCH = 0.1F;
    private static final double PUSH_COST = 1.2;
    private float along = 0.5F;
    private boolean pressed;
    private int quiet;
    private float speed;
    private float angle;
    private float before;

    public GrindstoneBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.GRINDSTONE_ENTITY.get(), pos, state);
    }

    public float angle(float partial) {
        return Mth.lerp(partial, before, angle);
    }

    public float speed() {
        return speed;
    }

    public boolean pressed() {
        return pressed;
    }

    public float along() {
        return along;
    }

    void work(ServerPlayer player, float place, boolean press, boolean push) {
        ServerLevel server = player.level();
        ItemStack blade = player.getMainHandItem();
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        if (push && Stamina.spend(player, PUSH_COST * (1 - 0.5 * skill))) {
            server.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
        }
        press &= Edge.has(blade) && !Edge.broken(blade);
        quiet = 0;
        show(server, press, place);
        float bite = Edge.bite(speed);
        if (!press || bite <= 0) {
            return;
        }
        boolean hot = speed > HOT;
        boolean keen = !Edge.grind(blade, place, TOUCH * bite);
        if ((hot || keen) && blade.isDamageableItem() && server.getRandom().nextFloat() > 0.5F * skill) {
            blade.setDamageValue(Math.min(blade.getMaxDamage() - 1, blade.getDamageValue() + 1));
        }
        Direction to = getBlockState().getValue(GrindstoneBlock.FACING);
        server.sendParticles(net.picklejar.epos.fire.Hearths.SPARK.get(), worldPosition.getX() + 0.5 + to.getStepX() * 0.28, worldPosition.getY() + 0.93, worldPosition.getZ() + 0.5 + to.getStepZ() * 0.28,
                hot ? 6 : keen ? 3 : 1 + Math.round(bite), 0.03, 0.02, 0.03, 0.08);
        if (server.getGameTime() % 4 < 2) {
            server.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25F, (hot ? 1.6F : keen ? 1.45F : 0.8F + 0.4F * bite) + server.getRandom().nextFloat() * 0.1F);
        }
    }

    private void show(Level level, boolean press, float place) {
        int now = press ? Math.round(place * 100) : 101;
        int shown = pressed ? Math.round(along * 100) : 101;
        if (now != shown) {
            level.blockEvent(worldPosition, getBlockState().getBlock(), 2, now);
        }
    }

    static void tick(Level level, BlockPos pos, BlockState state, GrindstoneBlockEntity wheel) {
        wheel.speed = wheel.speed < STILL ? 0 : wheel.speed * (wheel.pressed ? PRESSED : SLOWS);
        if (!level.isClientSide() && wheel.pressed && ++wheel.quiet > LET_GO) {
            wheel.show(level, false, 0);
        }
        wheel.before = wheel.angle % 360;
        wheel.angle = wheel.before + wheel.speed;
    }

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            speed = Math.min(FASTEST, speed + PUSH);
            return true;
        }
        if (id == 2) {
            pressed = data <= 100;
            along = pressed ? data / 100.0F : along;
            return true;
        }
        return super.triggerEvent(id, data);
    }
}
