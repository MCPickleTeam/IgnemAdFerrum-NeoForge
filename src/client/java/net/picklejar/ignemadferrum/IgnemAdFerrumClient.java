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
    public static final KeyMapping CONDITION_KEY = new KeyMapping(
            "key.iaf.condition", GLFW.GLFW_KEY_K, KeyMapping.Category.MISC);
    public static final KeyMapping SKILLS_KEY = new KeyMapping(
            "key.iaf.skills", GLFW.GLFW_KEY_J, KeyMapping.Category.MISC);

    public IgnemAdFerrumClient(IEventBus modEventBus, ModContainer container) {
        // Register client-side interaction timing handler on the game event bus
        // (RightClickBlock, ClientTick, PlayerLoggedOut — all game bus events)
        NeoForge.EVENT_BUS.register(InteractionProgressBarRenderer.class);

        // Register S2C packet handlers on the mod event bus (client-side)
        InteractionTimingClientHandler.install();
        net.picklejar.ignemadferrum.client.LockOn.installFoeStamina();
        net.picklejar.ignemadferrum.client.ThreatHud.install();

        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterGuiLayers);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(IafMenuScreens::onScreenBackground);

        // fog of war of the world map: explored cells come from the server, forgotten on leaving it
        MapFog.install();
        // the inventory with the layered equipment replaces the vanilla one
        modEventBus.addListener(net.picklejar.ignemadferrum.client.IafInventoryScreens::registerScreens);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.IafInventoryScreens::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.IafInventoryScreens::onForeground);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.IafInventoryScreens::onBackground);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.HandsHotbar::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.HandsHotbar::onScroll);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.FistGuardInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.CombatModeSync::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.smithing.SmithingClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.smithing.SmithingClient::onTooltip);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.smithing.StationView::onTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.smithing.StationView::onFov);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.smithing.StationView::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.smithing.StationView::onMouseButton);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, net.picklejar.ignemadferrum.client.smithing.StationView::onScroll);
        net.picklejar.ignemadferrum.smithing.Smithing.openStation = net.picklejar.ignemadferrum.client.smithing.StationView::enter;
        // a hammer blow at a block: told even though the click is stopped (a hammer does not mine)
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true,
                net.picklejar.ignemadferrum.client.smithing.SmithingClient::onLeftClick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.CombatFeedback::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.SwingTrail::onRenderLevel);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.LockOn::onRenderLevel);
        // combat values (damage kinds, defense, cover) in item tooltips
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.CombatTooltips::onTooltip);
        // health, stamina and hunger hud in place of hearts and the hunger bar
        net.picklejar.ignemadferrum.client.StaminaHud.install();
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.StaminaHud::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.StaminaHud::onRenderLayer);
        // combat rose: the mouse picks the direction of the next blow
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.CombatRose::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.CombatRose::onInteraction);
        // arms holding the weapon in first person; locking onto a foe
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.anim.FirstPersonBody::onRenderHand);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.LockOn::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.DodgeInput::onClientTick);
        net.picklejar.ignemadferrum.client.HitFlowHud.install();
        // status icons, the paper doll and the condition screen
        net.picklejar.ignemadferrum.client.StatusHud.install();
        // clothing and armour drawn on players
        net.picklejar.ignemadferrum.client.WornLayer.install();
        modEventBus.addListener(net.picklejar.ignemadferrum.client.BodyBlood::addLayers);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.BanditRenderer::registerLayers);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.BanditRenderer::registerRenderers);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.ThrownSpearRenderer::registerRenderers);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.SpearDraw::registerProperties);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.smithing.SmithingClient::registerProperties);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.smithing.SmithingClient::registerRenderers);
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) -> net.picklejar.ignemadferrum.client.WornLayer.addLayers(event));
        net.picklejar.ignemadferrum.client.LockOn.install();
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.LockOn::onCameraAngles);
        // bows: no crosshair while drawing, a swaying aim
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.BowAim::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.BowAim::onCameraAngles);
        // the view jolts with blows; incoming blows are marked by the crosshair
        NeoForge.EVENT_BUS.addListener(net.picklejar.ignemadferrum.client.CameraShake::onCameraAngles);
        // combat animations on players' bodies and of the weapon in first person
        net.picklejar.ignemadferrum.client.anim.CombatAnimator.install();
        net.picklejar.ignemadferrum.map.LoreBookItem.openOnClient = () -> Minecraft.getInstance()
                .setScreen(new net.picklejar.ignemadferrum.client.LoreBookScreen(null));
        // the mod's own settings, also from the mods list
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (mod, parent) -> new net.picklejar.ignemadferrum.client.IafSettingsScreen(parent));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            MapFog.clear();
            net.picklejar.ignemadferrum.client.StatusHud.clear();
            net.picklejar.ignemadferrum.client.WornLayer.clear();
            net.picklejar.ignemadferrum.client.anim.CombatAnimator.clear();
            net.picklejar.ignemadferrum.client.SwingTrail.clear();
            net.picklejar.ignemadferrum.client.BodyBlood.clear();
            net.picklejar.ignemadferrum.client.ThreatHud.clear();
            net.picklejar.ignemadferrum.client.anim.BoneAnimations.clear();
        });
    }

    public void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_MENU_KEY);
        event.register(OPEN_MAP_KEY);
        event.register(MAP_TELEPORT_KEY);
        event.register(CONDITION_KEY);
        event.register(SKILLS_KEY);
        event.register(net.picklejar.ignemadferrum.client.CombatRose.READY_KEY);
        event.register(net.picklejar.ignemadferrum.client.LockOn.LOCK_KEY);
        event.register(net.picklejar.ignemadferrum.client.DodgeInput.DODGE_KEY);
        event.register(net.picklejar.ignemadferrum.client.smithing.StationView.MODE_KEY);
    }

    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean openMenu = OPEN_MENU_KEY.consumeClick();
        boolean openMap = OPEN_MAP_KEY.consumeClick();
        boolean openCondition = CONDITION_KEY.consumeClick();
        boolean openSkills = SKILLS_KEY.consumeClick();
        net.picklejar.ignemadferrum.client.SwingTrail.tick();
        net.picklejar.ignemadferrum.client.CombatFeedback.tick();
        net.picklejar.ignemadferrum.client.BodyBlood.tick();
        net.picklejar.ignemadferrum.client.HandsHotbar.clampSelection();

        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }

        if (openMap) {
            minecraft.setScreen(new FullMapScreen(null));
        } else if (openCondition) {
            minecraft.setScreen(new net.picklejar.ignemadferrum.client.ConditionScreen());
        } else if (openSkills) {
            minecraft.setScreen(new net.picklejar.ignemadferrum.client.SkillsScreen());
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
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "stamina"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.StaminaHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "combat_rose"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.CombatRose.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "lock_on"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.LockOn.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hit_flow"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.HitFlowHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "threat"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.ThreatHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "wound_flash"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.CombatFeedback.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "incoming_attack"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.IncomingAttack.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "status"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.StatusHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "station_book"),
                (gui, deltaTracker) -> net.picklejar.ignemadferrum.client.smithing.StationBook.render(gui));
    }
}
