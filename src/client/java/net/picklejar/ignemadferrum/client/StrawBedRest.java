package net.picklejar.ignemadferrum.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.picklejar.ignemadferrum.furniture.StrawBedBlock;

public final class StrawBedRest {
    private static final double BED = 0.6875;

    private StrawBedRest() {
    }

    public static void install() {
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Pre<?, ?, ?> event) ->
                event.getPoseStack().translate(0.0, -drop(event.getRenderState()), 0.0));
        NeoForge.EVENT_BUS.addListener((RenderLivingEvent.Post<?, ?, ?> event) ->
                event.getPoseStack().translate(0.0, drop(event.getRenderState()), 0.0));
    }

    private static double drop(LivingEntityRenderState state) {
        return state.hasPose(Pose.SLEEPING) && Minecraft.getInstance().level != null && Minecraft.getInstance().level
                .getBlockState(BlockPos.containing(state.x, state.y, state.z)).getBlock() instanceof StrawBedBlock ? BED - StrawBedBlock.THICK : 0.0;
    }
}
