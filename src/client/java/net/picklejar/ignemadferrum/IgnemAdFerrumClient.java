package net.picklejar.ignemadferrum;

import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.common.NeoForge;

import net.picklejar.ignemadferrum.client.InteractionProgressBarRenderer;
import net.picklejar.ignemadferrum.client.FullMapScreen;
import net.picklejar.ignemadferrum.client.IafMenuScreen;
import net.picklejar.ignemadferrum.client.IafMenuScreens;
import net.picklejar.ignemadferrum.client.IafTitleScreen;
import net.picklejar.ignemadferrum.client.InteractionTimingClientHandler;
import net.picklejar.ignemadferrum.client.MapFog;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.lwjgl.glfw.GLFW;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = IgnemAdFerrum.MODID, dist = Dist.CLIENT)
public class IgnemAdFerrumClient {
    public static final KeyMapping OPEN_MENU_KEY = new KeyMapping(
            "key.iaf.open_menu", GLFW.GLFW_KEY_N, KeyMapping.Category.MISC);
    public static final KeyMapping OPEN_MAP_KEY = new KeyMapping(
            "key.iaf.open_map", GLFW.GLFW_KEY_M, KeyMapping.Category.MISC);
    public static final KeyMapping MAP_TELEPORT_KEY = new KeyMapping(
            "key.iaf.map_teleport", GLFW.GLFW_KEY_T, KeyMapping.Category.MISC);

    public IgnemAdFerrumClient(IEventBus modEventBus, ModContainer container) {
        // Register client-side interaction timing handler on the game event bus
        // (RightClickBlock, ClientTick, PlayerLoggedOut — all game bus events)
        NeoForge.EVENT_BUS.register(InteractionProgressBarRenderer.class);

        // Register S2C packet handlers on the mod event bus (client-side)
        modEventBus.register(InteractionTimingClientHandler.class);

        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterGuiLayers);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(IafMenuScreens::onScreenBackground);

        // fog of war of the world map: explored cells come from the server, forgotten on leaving it
        MapFog.install();
        net.picklejar.ignemadferrum.map.LoreBookItem.openOnClient = () -> Minecraft.getInstance()
                .setScreen(new net.picklejar.ignemadferrum.client.LoreBookScreen(null));
        // the mod's own settings, also from the mods list
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (mod, parent) -> new net.picklejar.ignemadferrum.client.IafSettingsScreen(parent));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> MapFog.clear());
    }

    public void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_MENU_KEY);
        event.register(OPEN_MAP_KEY);
        event.register(MAP_TELEPORT_KEY);
    }

    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean openMenu = OPEN_MENU_KEY.consumeClick();
        boolean openMap = OPEN_MAP_KEY.consumeClick();

        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }

        if (openMap) {
            minecraft.setScreen(new FullMapScreen(null));
        } else if (openMenu) {
            minecraft.setScreen(new IafMenuScreen(null));
        }
    }

    private void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof TitleScreen) {
            event.setNewScreen(new IafTitleScreen());
        }
    }

    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        Identifier layerId = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "interaction_progress");
        event.registerAboveAll(layerId, (gui, deltaTracker) -> InteractionProgressBarRenderer.renderProgressBar(gui, deltaTracker));
        // "new territory on the map" note at the side of the screen
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "territory_toast"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.TerritoryToast.render(gui));
    }
}
