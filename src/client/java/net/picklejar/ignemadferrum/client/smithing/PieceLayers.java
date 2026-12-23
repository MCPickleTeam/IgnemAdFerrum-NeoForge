package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.BiConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;

public interface PieceLayers {
    int iaf$count();

    void iaf$place(net.minecraft.client.resources.model.cuboid.ItemTransform transform, org.joml.Matrix4fc at);

    void iaf$quads(BiConsumer<PoseStack.Pose, BakedQuad> into);

    void iaf$only(java.util.function.Predicate<String> kept);
}
