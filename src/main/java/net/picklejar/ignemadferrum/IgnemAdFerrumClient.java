package net.picklejar.ignemadferrum;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = IgnemAdFerrum.MODID, dist = Dist.CLIENT)
public class IgnemAdFerrumClient {
    public IgnemAdFerrumClient(ModContainer container) {
        // Client-side setup
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        IgnemAdFerrum.LOGGER.info("Ignem Ad Ferrum client setup complete");
    }
}
