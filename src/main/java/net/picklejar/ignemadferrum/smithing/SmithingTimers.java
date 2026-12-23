package net.picklejar.ignemadferrum.smithing;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;
import net.picklejar.ignemadferrum.timing.api.TimerBindings;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerClass;
import net.picklejar.ignemadferrum.timing.model.TimerResolver;

public final class SmithingTimers {
    private SmithingTimers() {
    }

    private static double pace(InteractionContext ctx) {
        return pace(ctx.player());
    }

    private static double pace(Player player) {
        int level = Skills.level(player, Skill.SMITHING);
        return level < 5 ? 1.0 : level < 15 ? 0.75 : 0.55;
    }

    static int ticks(Player player, int own) {
        TimerResolver timers = TimerResolver.instance();
        return !ModConfigs.getTiming().isEnabled() ? 0 : (int) Math.round(own * pace(player) * timers.getGlobalMultiplier()
                * timers.getClassMultipliers().getOrDefault(TimerClass.SMITHING.getId().getPath(), 1.0));
    }

    private static AssemblyBenchBlockEntity benchAt(BlockState state, InteractionContext ctx) {
        if (!(state.getBlock() instanceof AssemblyBenchBlock) || ctx.hand() != InteractionHand.MAIN_HAND) {
            return null;
        }
        AssemblyBenchBlockEntity bench = AssemblyBenchBlock.bench(ctx.player().level(), ctx.targetPos(), state);
        return bench != null && Smithing.at(ctx.player(), bench.getBlockPos()) ? bench : null;
    }

    private static int place(AssemblyBenchBlockEntity bench, InteractionContext ctx) {
        if (AssemblyBenchBlock.shelfAt(bench.getBlockState(), bench.getBlockPos(), ctx.hitResult()) >= 0) {
            return -1;
        }
        return AssemblyBenchBlock.placeAt(bench.getBlockState(), bench.getBlockPos(), ctx.hitResult().getLocation());
    }

    public static void register() {
        TimerBindings.forBlock(TimerClass.SMITHING, 0.5, (state, ctx) -> {
            if (!(state.getBlock() instanceof AssemblyBenchBlock) || ctx.hand() != InteractionHand.MAIN_HAND) {
                return false;
            }
            AssemblyBenchBlockEntity bench = AssemblyBenchBlock.bench(ctx.player().level(), ctx.targetPos(), state);
            if (bench == null) {
                return false;
            }
            int shelf = AssemblyBenchBlock.shelfAt(bench.getBlockState(), bench.getBlockPos(), ctx.hitResult());
            return shelf >= 0 && (!ctx.stack().isEmpty() || !bench.shelf().get(shelf).isEmpty());
        });
        TimerBindings.forBlock(TimerClass.SMITHING, 0.8, (state, ctx) -> {
            AssemblyBenchBlockEntity bench = benchAt(state, ctx);
            if (bench == null) {
                return false;
            }
            if (place(bench, ctx) < 0) {
                return false;
            }
            return ctx.stack().isEmpty() && !bench.piece().isEmpty();
        });
        TimerBindings.forBlock(TimerClass.SMITHING, 0.7, (state, ctx) -> {
            if (!(state.getBlock() instanceof ForgeBlock)
                    || !(ctx.player().level().getBlockEntity(ctx.targetPos()) instanceof ForgeBlockEntity forge)) {
                return false;
            }
            ItemStack stack = ctx.stack();
            if (stack.is(ItemTags.SHOVELS)) {
                return !forge.burning() && forge.fuel() + forge.ash() > 0;
            }
            if (stack.is(ItemTags.COALS) || stack.is(Items.FLINT_AND_STEEL)
                    || stack.is(Items.FIRE_CHARGE)) {
                return true;
            }
            ItemStack tongs = TongsItem.in(ctx.player(), stack);
            if (tongs != null) {
                return !TongsItem.held(tongs).isEmpty() || !forge.at(forge.quarterAt(ctx.hitResult().getLocation())).isEmpty();
            }
            return !stack.isEmpty() && (Metals.of(stack) != null || Crucibles.is(stack) || Unmade.burnable(stack)
                    || Crucibles.is(forge.at(forge.quarterAt(ctx.hitResult().getLocation()))));
        });
        TimerBindings.forBlock(TimerClass.SMITHING, 0.8, (state, ctx) -> {
            if (!(state.getBlock() instanceof AnvilBlock) || Hammers.is(ctx.stack())
                    || !(ctx.player().level().getBlockEntity(ctx.targetPos()) instanceof AnvilBlockEntity anvil)) {
                return false;
            }
            ItemStack tongs = TongsItem.in(ctx.player(), ctx.stack());
            if (tongs != null) {
                return !TongsItem.held(tongs).isEmpty() || !anvil.piece().isEmpty();
            }
            long now = ctx.player().level().getGameTime();
            if (!ctx.stack().isEmpty()) {
                return anvil.piece().isEmpty() && (Metals.of(ctx.stack()) != null || AnvilWork.of(ctx.stack()) != null)
                        && !Heat.burns(ctx.stack(), now);
            }
            return Smithing.at(ctx.player(), ctx.targetPos()) && !anvil.piece().isEmpty();
        });
    }
}
