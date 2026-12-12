package net.picklejar.ignemadferrum.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.picklejar.ignemadferrum.client.anim.BoneAnimations;

/**
 * the bog cancer's body, from the artists cancer.bbmodel (geckolib format) turned into a vanilla mesh
 * (tools: blockbench x flipped, y down from 24). animations cancer_idle / cancer_walk from mob_animations/cancer.json,
 * played by our own BoneAnimations, no geckolib
 */
public class CancerModel extends EntityModel<CancerRenderer.State> {
    private static final float DEG = (float) (Math.PI / 180.0);
    private final Map<String, ModelPart> bones = new HashMap<>();

    public CancerModel(ModelPart root) {
        super(root);
        find(root);
    }

    // every named bone, down the tree (the cube_r wrappers are leaves and not animated)
    private void find(ModelPart part) {
        for (String name : BONES) {
            if (part.hasChild(name) && bones.putIfAbsent(name, part.getChild(name)) == null) {
                find(part.getChild(name));
            }
        }
    }

    private static final String[] BONES = {"bone", "bone2", "bone3", "head", "eye", "bone14", "bone15", "leg", "bone5", "bone6", "leg3", "bone18", "bone19", "leg2", "bone12", "bone13", "leg4", "bone20", "bone21", "arm", "bone11", "bone10", "arm2", "bone22", "bone23"};

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bone = root.addOrReplaceChild("bone", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, 18.7F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone2 = bone.addOrReplaceChild("bone2", CubeListBuilder.create()
                .texOffs(0, 9).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 2.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone3 = bone2.addOrReplaceChild("bone3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.0F));
        bone3.addOrReplaceChild("cube_r1", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.0F, -3.0F, -1.0F, 6.0F, 4.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, -0.25F, -0.5F, 0.2182F, 0.0F, 0.0F));
        PartDefinition head = bone2.addOrReplaceChild("head", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0F, -0.25F, -2.5F, 0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("cube_r2", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-1.0F, -2.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.2618F, 0.0F, 0.0F));
        PartDefinition eye = head.addOrReplaceChild("eye", CubeListBuilder.create()
                .texOffs(25, 29).addBox(-1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F)
                .texOffs(25, 29).addBox(1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(-0.5F, -1.5F, 0.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition bone14 = head.addOrReplaceChild("bone14", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-0.25F, -1.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone14.addOrReplaceChild("cube_r3", CubeListBuilder.create()
                .texOffs(22, 0).addBox(-1.0F, 0.0F, -1.0F, 1.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.1F, 0.0F, 0.0F, 0.0F, 0.0F, 0.2182F));
        PartDefinition bone15 = head.addOrReplaceChild("bone15", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.25F, -1.0F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone15.addOrReplaceChild("cube_r4", CubeListBuilder.create()
                .texOffs(22, 2).addBox(0.0F, 0.0F, -1.0F, 1.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(-0.1F, 0.0F, 0.0F, 0.0F, 0.0F, -0.2182F));
        PartDefinition leg = bone.addOrReplaceChild("leg", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.0F, 0.0F, 1.0F, 0.0F, -0.4363F, 0.0F));
        leg.addOrReplaceChild("cube_r5", CubeListBuilder.create()
                .texOffs(18, 9).addBox(-2.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, -0.6545F));
        PartDefinition bone5 = leg.addOrReplaceChild("bone5", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.75F, 0.75F, 0.0F, 0.0F, 0.0F, 1.3963F));
        bone5.addOrReplaceChild("cube_r6", CubeListBuilder.create()
                .texOffs(18, 11).addBox(-2.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.25F, -0.75F, 0.25F, -0.7854F, 0.0F, -0.6545F));
        PartDefinition bone6 = bone5.addOrReplaceChild("bone6", CubeListBuilder.create()
                .texOffs(8, 16).addBox(-0.5F, -0.25F, -1.0F, 1.0F, 2.0F, 2.0F)
                .texOffs(0, 20).addBox(0.0F, -0.35F, -0.5F, 1.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(-1.5F, 0.25F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone6.addOrReplaceChild("cube_r7", CubeListBuilder.create()
                .texOffs(20, 17).addBox(0.0F, 0.0F, -1.0F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 2.65F, 0.5F, 0.0349F, 0.0F, -0.5672F));
        PartDefinition leg3 = bone.addOrReplaceChild("leg3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.0F, 0.0F, 1.0F, 0.0F, 0.4363F, 0.0F));
        leg3.addOrReplaceChild("cube_r8", CubeListBuilder.create()
                .texOffs(18, 9).mirror().addBox(0.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.6545F));
        PartDefinition bone18 = leg3.addOrReplaceChild("bone18", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.75F, 0.75F, 0.0F, 0.0F, 0.0F, -1.3963F));
        bone18.addOrReplaceChild("cube_r9", CubeListBuilder.create()
                .texOffs(18, 11).mirror().addBox(0.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(-0.25F, -0.75F, 0.25F, -0.7854F, 0.0F, 0.6545F));
        PartDefinition bone19 = bone18.addOrReplaceChild("bone19", CubeListBuilder.create()
                .texOffs(8, 16).mirror().addBox(-0.5F, -0.25F, -1.0F, 1.0F, 2.0F, 2.0F).mirror(false)
                .texOffs(0, 20).mirror().addBox(-1.0F, -0.35F, -0.5F, 1.0F, 3.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(1.5F, 0.25F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone19.addOrReplaceChild("cube_r10", CubeListBuilder.create()
                .texOffs(20, 17).mirror().addBox(-1.0F, 0.0F, -1.0F, 1.0F, 2.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(0.0F, 2.65F, 0.5F, 0.0349F, 0.0F, 0.5672F));
        PartDefinition leg2 = bone.addOrReplaceChild("leg2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.0F, 0.0F, 3.0F, 0.0F, 0.4363F, 0.0F));
        leg2.addOrReplaceChild("cube_r11", CubeListBuilder.create()
                .texOffs(10, 20).addBox(-2.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, -0.6545F));
        PartDefinition bone12 = leg2.addOrReplaceChild("bone12", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.75F, 0.75F, 0.0F, 0.0F, 0.0F, 1.3963F));
        bone12.addOrReplaceChild("cube_r12", CubeListBuilder.create()
                .texOffs(20, 15).addBox(-2.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.25F, -0.75F, 0.25F, -0.7854F, 0.0F, -0.6545F));
        PartDefinition bone13 = bone12.addOrReplaceChild("bone13", CubeListBuilder.create()
                .texOffs(14, 16).addBox(-0.5F, -0.25F, -1.0F, 1.0F, 2.0F, 2.0F)
                .texOffs(16, 20).addBox(0.0F, -0.35F, -0.5F, 1.0F, 3.0F, 1.0F),
                PartPose.offsetAndRotation(-1.5F, 0.25F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone13.addOrReplaceChild("cube_r13", CubeListBuilder.create()
                .texOffs(20, 20).addBox(0.0F, 0.0F, -1.0F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 2.65F, 0.5F, 0.0349F, 0.0F, -0.5672F));
        PartDefinition leg4 = bone.addOrReplaceChild("leg4", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.0F, 0.0F, 3.0F, 0.0F, -0.4363F, 0.0F));
        leg4.addOrReplaceChild("cube_r14", CubeListBuilder.create()
                .texOffs(10, 20).mirror().addBox(0.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 0.6545F));
        PartDefinition bone20 = leg4.addOrReplaceChild("bone20", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.75F, 0.75F, 0.0F, 0.0F, 0.0F, -1.3963F));
        bone20.addOrReplaceChild("cube_r15", CubeListBuilder.create()
                .texOffs(20, 15).mirror().addBox(0.0F, 0.0F, -1.0F, 2.0F, 1.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(-0.25F, -0.75F, 0.25F, -0.7854F, 0.0F, 0.6545F));
        PartDefinition bone21 = bone20.addOrReplaceChild("bone21", CubeListBuilder.create()
                .texOffs(14, 16).mirror().addBox(-0.5F, -0.25F, -1.0F, 1.0F, 2.0F, 2.0F).mirror(false)
                .texOffs(16, 20).mirror().addBox(-1.0F, -0.35F, -0.5F, 1.0F, 3.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(1.5F, 0.25F, -0.5F, 0.0F, 0.0F, 0.0F));
        bone21.addOrReplaceChild("cube_r16", CubeListBuilder.create()
                .texOffs(20, 20).mirror().addBox(-1.0F, 0.0F, -1.0F, 1.0F, 2.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(0.0F, 2.65F, 0.5F, 0.0349F, 0.0F, 0.5672F));
        PartDefinition arm = bone.addOrReplaceChild("arm", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.8087F, 0.0F, -1.5381F, 0.0F, -1.1781F, 0.0F));
        arm.addOrReplaceChild("cube_r17", CubeListBuilder.create()
                .texOffs(18, 13).addBox(-1.5F, -0.5F, -1.0F, 2.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -0.5F, 0.5F, 0.0F, 0.0F, -0.6545F));
        PartDefinition bone11 = arm.addOrReplaceChild("bone11", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.0943F, 0.0978F, -0.0503F, 0.303F, 0.0393F, 1.4459F));
        bone11.addOrReplaceChild("cube_r18", CubeListBuilder.create()
                .texOffs(4, 20).addBox(-1.5F, -0.5F, -1.0F, 2.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(-0.0845F, 0.4315F, 0.5129F, 0.0F, 0.0F, -0.6545F));
        PartDefinition bone10 = bone11.addOrReplaceChild("bone10", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.1614F, 1.3419F, -0.2556F, 0.5159F, -0.536F, -1.4448F));
        bone10.addOrReplaceChild("cube_r19", CubeListBuilder.create()
                .texOffs(4, 22).addBox(-1.7906F, 1.0229F, 0.0857F, 1.0F, 2.0F, 0.0F),
                PartPose.offsetAndRotation(1.4687F, -1.0927F, -0.1541F, -0.2476F, 0.6052F, 0.2418F));
        PartDefinition arm2 = bone.addOrReplaceChild("arm2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.8087F, 0.0F, -1.5381F, 0.0F, 1.1781F, 0.0F));
        arm2.addOrReplaceChild("cube_r20", CubeListBuilder.create()
                .texOffs(18, 13).mirror().addBox(-0.5F, -0.5F, -1.0F, 2.0F, 1.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(0.0F, -0.5F, 0.5F, 0.0F, 0.0F, 0.6545F));
        PartDefinition bone22 = arm2.addOrReplaceChild("bone22", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.0943F, 0.0978F, -0.0503F, 0.303F, -0.0393F, -1.4459F));
        bone22.addOrReplaceChild("cube_r21", CubeListBuilder.create()
                .texOffs(4, 20).mirror().addBox(-0.5F, -0.5F, -1.0F, 2.0F, 1.0F, 1.0F).mirror(false),
                PartPose.offsetAndRotation(0.0845F, 0.4315F, 0.5129F, 0.0F, 0.0F, 0.6545F));
        PartDefinition bone23 = bone22.addOrReplaceChild("bone23", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.1614F, 1.3419F, -0.2556F, 0.5159F, 0.536F, 1.4448F));
        bone23.addOrReplaceChild("cube_r22", CubeListBuilder.create()
                .texOffs(4, 22).mirror().addBox(0.7906F, 1.0229F, 0.0857F, 1.0F, 2.0F, 0.0F).mirror(false),
                PartPose.offsetAndRotation(-1.4687F, -1.0927F, -0.1541F, -0.2476F, -0.6052F, -0.2418F));
        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(CancerRenderer.State state) {
        super.setupAnim(state);
        float seconds = state.ageInTicks / 20.0F;
        // idle always under it, walk on top as fast as it scuttles
        apply(BoneAnimations.get("cancer_idle"), seconds, 1.0F - Math.min(1.0F, state.walkAnimationSpeed * 2.5F));
        apply(BoneAnimations.get("cancer_walk"), state.walkAnimationPos * 0.6F, Math.min(1.0F, state.walkAnimationSpeed * 2.5F));
    }

    // adds a clip to the bones (rotations: x and y flipped like the mesh, positions: x flipped, y down)
    private void apply(BoneAnimations.Animation animation, float seconds, float weight) {
        if (animation == null || weight <= 0.001F) {
            return;
        }
        for (Map.Entry<String, ModelPart> bone : bones.entrySet()) {
            BoneAnimations.BonePose pose = animation.sample(bone.getKey(), seconds);
            if (pose == null) {
                continue;
            }
            ModelPart part = bone.getValue();
            if (pose.rotation() != null) {
                part.xRot -= pose.rotation()[0] * DEG * weight;
                part.yRot -= pose.rotation()[1] * DEG * weight;
                part.zRot += pose.rotation()[2] * DEG * weight;
            }
            if (pose.position() != null) {
                part.x -= pose.position()[0] * weight;
                part.y -= pose.position()[1] * weight;
                part.z += pose.position()[2] * weight;
            }
        }
    }
}
