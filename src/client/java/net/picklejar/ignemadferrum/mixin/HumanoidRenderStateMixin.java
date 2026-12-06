package net.picklejar.ignemadferrum.mixin;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.picklejar.ignemadferrum.client.anim.EntityIdHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Lets every humanoid render state carry its entity's id, so foes can play combat animations too. */
@Mixin(HumanoidRenderState.class)
public abstract class HumanoidRenderStateMixin implements EntityIdHolder {
    @Unique
    private int iaf$entityId = -1;

    @Override
    public int iaf$entityId() {
        return iaf$entityId;
    }

    @Override
    public void iaf$setEntityId(int id) {
        iaf$entityId = id;
    }
}
