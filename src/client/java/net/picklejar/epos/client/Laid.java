package net.picklejar.epos.client;

import java.util.regex.Pattern;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.picklejar.epos.client.smithing.PieceLayers;
import org.joml.Vector3f;

record Laid(float butt, float tip, float blade, float bladeEnd, float aside, float mouth) {
    static final Pattern HEAD = Pattern.compile("_blade|_head|_axe|_bit");
    private static final float NEAR = 1.2F / 16;
    private static final float GRIP = 0.3F;

    static Laid of(ItemStackRenderState shown) {
        float[] blade = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        float[] whole = blade.clone();
        float[] hilt = {-Float.MAX_VALUE};
        ((PieceLayers) shown).epos$quads((layer, quad) -> {
            if (quad.direction().getAxis() == Direction.Axis.Z) {
                return;
            }
            boolean head = HEAD.matcher(quad.materialInfo().sprite().contents().name().getPath()).find();
            for (int i = 0; i < 4; i++) {
                Vector3f corner = new Vector3f(quad.position(i)).mulPosition(layer.pose());
                float ahead = (corner.x + corner.y) / Mth.SQRT_OF_TWO;
                float aside = (corner.x - corner.y) / Mth.SQRT_OF_TWO;
                spread(whole, ahead, aside);
                if (head) {
                    spread(blade, ahead, aside);
                } else if (Math.abs(aside) < NEAR) {
                    hilt[0] = Math.max(hilt[0], ahead);
                }
            }
        });
        if (whole[0] > whole[1]) {
            return new Laid(0, 0, 0, 0, 0, 0);
        }
        float grip = Mth.lerp(GRIP, whole[0], whole[1]);
        return blade[0] <= blade[1] ? new Laid(whole[0], whole[1], blade[0], blade[1], (blade[2] + blade[3]) / 2, Math.max(blade[0], hilt[0]))
                : new Laid(whole[0], whole[1], grip, whole[1], (whole[2] + whole[3]) / 2, grip);
    }

    private static void spread(float[] box, float ahead, float aside) {
        box[0] = Math.min(box[0], ahead);
        box[1] = Math.max(box[1], ahead);
        box[2] = Math.min(box[2], aside);
        box[3] = Math.max(box[3], aside);
    }

    boolean headed() {
        return blade - butt > (tip - butt) / 2;
    }

    float middle() {
        return (butt + tip) / 2;
    }
}
