package net.picklejar.epos.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.BiConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;

public interface PieceLayers {
    int epos$count();

    float epos$size();

    void epos$resize(float size, float depth);

    void epos$place(int from, net.minecraft.client.resources.model.cuboid.ItemTransform transform, org.joml.Matrix4fc at);

    void epos$quads(BiConsumer<PoseStack.Pose, BakedQuad> into);

    void epos$only(java.util.function.Predicate<String> kept);
}
