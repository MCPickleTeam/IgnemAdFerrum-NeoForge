package net.picklejar.ignemadferrum.smithing;

import java.util.Map;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;
import net.picklejar.ignemadferrum.timing.api.TimerBindings;
import net.picklejar.ignemadferrum.timing.model.InteractionContext;
import net.picklejar.ignemadferrum.timing.model.TimerClass;

public final class SmithingTimers {
    private static final Map<String, Double> WORKS = Map.ofEntries(Map.entry("remove", 2.0), Map.entry("carve", 5.0),
            Map.entry("weave", 6.0), Map.entry("garment", 10.0), Map.entry("sew", 6.0), Map.entry("mend", 4.0), Map.entry("cut", 3.0),
            Map.entry("rivet", 5.0));

    private SmithingTimers() {
    }

    private static double pace(InteractionContext ctx) {
        int level = Skills.level(ctx.player(), Skill.SMITHING);
        return level < 5 ? 1.0 : level < 15 ? 0.75 : 0.55;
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
        for (double pace : new double[] {1.0, 0.75, 0.55}) {
            for (int i = 1; i <= 10; i++) {
                int work = i;
                TimerBindings.forBlock(TimerClass.SMITHING, work * pace, (state, ctx) -> {
                    AssemblyBenchBlockEntity bench = benchAt(state, ctx);
                    ToolSlots.Slot slot = bench == null || bench.planned() == null ? null : ToolSlots.of(bench.planned());
                    return slot != null && slot.work() == work && pace(ctx) == pace && AssemblyBenchBlock.works(ctx.player(), bench);
                });
            }
            for (var work : WORKS.entrySet()) {
                TimerBindings.forBlock(TimerClass.SMITHING, work.getValue() * pace, (state, ctx) -> {
                    AssemblyBenchBlockEntity bench = benchAt(state, ctx);
                    return bench != null && pace(ctx) == pace && AssemblyBenchBlock.works(ctx.player(), bench)
                            && work.getKey().equals(bench.planned());
                });
            }
        }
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
            return ctx.stack().isEmpty() ? !bench.piece().isEmpty() : bench.piece().isEmpty() && AssemblyBenchBlockEntity.workable(ctx.stack());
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
            return !stack.isEmpty() && (Metals.of(stack) != null || Crucibles.is(stack) || Salvage.burnable(stack)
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
