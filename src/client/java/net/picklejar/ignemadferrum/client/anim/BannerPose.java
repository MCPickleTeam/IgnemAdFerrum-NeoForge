package net.picklejar.ignemadferrum.client.anim;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.picklejar.ignemadferrum.furniture.LongBannerItem;

public final class BannerPose {
    private static final float RAISE = -1.05F;
    private static final float INWARD = 0.3F;
    private static final float SUPPORT = -1.3F;
    private static final float REACH = 0.62F;
    private static final float STRIDE = 0.12F;

    private BannerPose() {
    }

    public static void apply(HumanoidModel<?> model, HumanoidRenderState state) {
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (!(state.getUseItemStackForArm(arm).getItem() instanceof LongBannerItem) || state.attackTime > 0) {
                continue;
            }
            boolean right = arm == HumanoidArm.RIGHT;
            ModelPart main = right ? model.rightArm : model.leftArm;
            ModelPart other = right ? model.leftArm : model.rightArm;
            int side = right ? -1 : 1;
            main.xRot = RAISE + main.xRot * STRIDE;
            main.yRot = side * INWARD;
            main.zRot = 0;
            if (state.getUseItemStackForArm(arm.getOpposite()).isEmpty()) {
                other.xRot = SUPPORT + other.xRot * STRIDE;
                other.yRot = -side * REACH;
                other.zRot = 0;
            }
            return;
        }
    }
}
