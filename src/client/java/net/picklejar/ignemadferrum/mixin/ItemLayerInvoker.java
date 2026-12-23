package net.picklejar.ignemadferrum.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface ItemLayerInvoker {
    @Invoker("applyTransform")
    void iaf$applyTransform(PoseStack.Pose pose);

    @Accessor("localTransform")
    Matrix4f iaf$localTransform();
}
