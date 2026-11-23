package net.picklejar.ignemadferrum;

import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

import net.picklejar.ignemadferrum.client.InteractionProgressBarRenderer;
import net.picklejar.ignemadferrum.client.InteractionTimingClientHandler;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = IgnemAdFerrum.MODID, dist = Dist.CLIENT)
public class IgnemAdFerrumClient {
    public IgnemAdFerrumClient(IEventBus modEventBus, ModContainer container) {
        // Register client-side interaction timing handler on the game event bus
        // (RightClickBlock, ClientTick, PlayerLoggedOut — all game bus events)
        NeoForge.EVENT_BUS.register(InteractionProgressBarRenderer.class);

        // Register S2C packet handlers on the mod event bus (client-side)
        modEventBus.register(InteractionTimingClientHandler.class);

        // Register GUI layer on the mod event bus (lifecycle event)
        modEventBus.register(this);
    }

    @SubscribeEvent
    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        Identifier layerId = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "interaction_progress");
        event.registerAboveAll(layerId, (gui, deltaTracker) -> InteractionProgressBarRenderer.renderProgressBar(gui, deltaTracker));
    }
}
