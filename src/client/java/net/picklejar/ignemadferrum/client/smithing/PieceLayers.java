package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.BiConsumer;
import net.minecraft.client.resources.model.geometry.BakedQuad;

public interface PieceLayers {
    void iaf$quads(BiConsumer<PoseStack.Pose, BakedQuad> into);
}
