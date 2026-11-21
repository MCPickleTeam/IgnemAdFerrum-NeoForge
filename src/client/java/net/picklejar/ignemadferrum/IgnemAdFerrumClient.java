package net.picklejar.ignemadferrum;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import net.picklejar.ignemadferrum.client.InteractionProgressBarRenderer;
import net.picklejar.ignemadferrum.network.SwingArmS2C;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = IgnemAdFerrum.MODID, dist = Dist.CLIENT)
public class IgnemAdFerrumClient {
    public IgnemAdFerrumClient(IEventBus modEventBus, ModContainer container) {
        // Register client-side interaction timing handler on the game event bus
        // (RightClickBlock, ClientTick, PlayerLoggedOut — all game bus events)
        NeoForge.EVENT_BUS.register(InteractionProgressBarRenderer.class);

        // Register GUI layer on the mod event bus (lifecycle event)
        modEventBus.register(this);

        // Register SwingArmS2C client-side handler on mod event bus
        modEventBus.addListener((RegisterPayloadHandlersEvent event) -> {
            event.registrar("iaf-swing-arm")
                    .playToClient(SwingArmS2C.TYPE, SwingArmS2C.STREAM_CODEC, (packet, context) -> {
                        context.enqueueWork(() -> {
                            Minecraft mc = Minecraft.getInstance();
                            if (mc.player != null && mc.level != null) {
                                var entity = mc.level.getEntity(packet.entityId());
                                if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
                                    living.swing(InteractionHand.MAIN_HAND);
                                }
                            }
                        });
                    });
        });
    }

    @SubscribeEvent
    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        Identifier layerId = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "interaction_progress");
        event.registerAboveAll(layerId, (gui, deltaTracker) -> InteractionProgressBarRenderer.renderProgressBar(gui, deltaTracker));
    }
}
