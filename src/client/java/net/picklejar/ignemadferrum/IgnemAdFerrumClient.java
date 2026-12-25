package net.picklejar.ignemadferrum;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.picklejar.ignemadferrum.client.PersonRenderer;
import net.picklejar.ignemadferrum.client.BreakingClient;
import net.picklejar.ignemadferrum.client.CraftingClient;
import net.picklejar.ignemadferrum.client.CancerRenderer;
import net.picklejar.ignemadferrum.client.BodyBlood;
import net.picklejar.ignemadferrum.client.BowAim;
import net.picklejar.ignemadferrum.client.CameraShake;
import net.picklejar.ignemadferrum.client.CombatFeedback;
import net.picklejar.ignemadferrum.client.CombatModeSync;
import net.picklejar.ignemadferrum.client.CombatRose;
import net.picklejar.ignemadferrum.client.CombatTooltips;
import net.picklejar.ignemadferrum.client.QuestScreen;
import net.picklejar.ignemadferrum.client.DodgeInput;
import net.picklejar.ignemadferrum.client.SitInput;
import net.picklejar.ignemadferrum.client.FistGuardInput;
import net.picklejar.ignemadferrum.client.FullMapScreen;
import net.picklejar.ignemadferrum.client.GuideHud;
import net.picklejar.ignemadferrum.client.InfoRecipes;
import net.picklejar.ignemadferrum.client.HandsHotbar;
import net.picklejar.ignemadferrum.client.HitFlowHud;
import net.picklejar.ignemadferrum.client.IafInventoryScreens;
import net.picklejar.ignemadferrum.client.IafMenuScreen;
import net.picklejar.ignemadferrum.client.IafMenuScreens;
import net.picklejar.ignemadferrum.client.IafSettingsScreen;
import net.picklejar.ignemadferrum.client.IafTitleScreen;
import net.picklejar.ignemadferrum.client.IncomingAttack;
import net.picklejar.ignemadferrum.client.InteractionProgressBarRenderer;
import net.picklejar.ignemadferrum.client.InteractionTimingClientHandler;
import net.picklejar.ignemadferrum.client.LockOn;
import net.picklejar.ignemadferrum.client.MapPlaces;
import net.picklejar.ignemadferrum.client.StrawBedRest;
import net.picklejar.ignemadferrum.client.LoreBookScreen;
import net.picklejar.ignemadferrum.client.CloudyClouds;
import net.picklejar.ignemadferrum.client.SkillsScreen;
import net.picklejar.ignemadferrum.client.SpearDraw;
import net.picklejar.ignemadferrum.client.StaminaHud;
import net.picklejar.ignemadferrum.client.StatusHud;
import net.picklejar.ignemadferrum.client.SwingTrail;
import net.picklejar.ignemadferrum.client.HintNote;
import net.picklejar.ignemadferrum.client.InfoChapters;
import net.picklejar.ignemadferrum.client.InfoScreen;
import net.picklejar.ignemadferrum.client.Notices;
import net.picklejar.ignemadferrum.client.TerritoryToast;
import net.picklejar.ignemadferrum.client.SeeYa;
import net.picklejar.ignemadferrum.client.ThrownSpearRenderer;
import net.picklejar.ignemadferrum.client.WornLayer;
import net.picklejar.ignemadferrum.client.anim.BoneAnimations;
import net.picklejar.ignemadferrum.client.anim.CombatAnimator;
import net.picklejar.ignemadferrum.client.anim.FirstPersonBody;
import net.picklejar.ignemadferrum.client.StillItems;
import net.picklejar.ignemadferrum.client.smithing.SmithingClient;
import net.picklejar.ignemadferrum.client.smithing.StationBook;
import net.picklejar.ignemadferrum.client.smithing.PartProperty;
import net.picklejar.ignemadferrum.client.smithing.StationTray;
import net.picklejar.ignemadferrum.client.smithing.StationView;
import net.picklejar.ignemadferrum.map.LoreBookItem;
import net.picklejar.ignemadferrum.network.GuideS2C;
import net.picklejar.ignemadferrum.network.StationS2C;
import net.picklejar.ignemadferrum.smithing.Smithing;
import org.lwjgl.glfw.GLFW;

@Mod(value = IgnemAdFerrum.MODID, dist = Dist.CLIENT)
public class IgnemAdFerrumClient {
    public static final KeyMapping.Category KEYS =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath("iaf", "iaf"));
    public static final KeyMapping OPEN_MENU_KEY = new KeyMapping(
            "key.iaf.open_menu", GLFW.GLFW_KEY_N, IgnemAdFerrumClient.KEYS);
    public static final KeyMapping OPEN_MAP_KEY = new KeyMapping(
            "key.iaf.open_map", GLFW.GLFW_KEY_M, IgnemAdFerrumClient.KEYS);
    public static final KeyMapping MAP_TELEPORT_KEY = new KeyMapping("key.iaf.map_teleport",
            net.neoforged.neoforge.client.settings.KeyConflictContext.GUI, com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_T, IgnemAdFerrumClient.KEYS);
    public static final KeyMapping SKILLS_KEY = new KeyMapping(
            "key.iaf.skills_page", GLFW.GLFW_KEY_K, IgnemAdFerrumClient.KEYS);
    public static final KeyMapping QUESTS_KEY = new KeyMapping(
            "key.iaf.quests", GLFW.GLFW_KEY_J, IgnemAdFerrumClient.KEYS);
    public static final KeyMapping SHOW_QUEST_KEY = new KeyMapping(
            "key.iaf.show_quest", GLFW.GLFW_KEY_H, IgnemAdFerrumClient.KEYS);

    public IgnemAdFerrumClient(IEventBus modEventBus, ModContainer container) {
        NeoForge.EVENT_BUS.register(InteractionProgressBarRenderer.class);

        InteractionTimingClientHandler.install();
        LockOn.installFoeStamina();
        SeeYa.install();
        HintNote.install();
        net.picklejar.ignemadferrum.smithing.ModularTools.viewer = () -> net.minecraft.client.Minecraft.getInstance().player;
        InfoRecipes.init();

        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterGuiLayers);
        modEventBus.addListener(PartProperty::register);
        net.picklejar.ignemadferrum.client.banner.IafBannerRenderer.register(modEventBus);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.BoundModel::register);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.FramedModel::register);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.GlazedModel::register);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.MasonryModel::register);
        net.picklejar.ignemadferrum.client.LushLook.register(modEventBus);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent event) -> event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "cut"), net.picklejar.ignemadferrum.client.CutTexture.MAP_CODEC));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) -> event.register(java.util.List.of(net.minecraft.client.color.block.BlockTintSources.grass()),
                java.util.stream.Stream.concat(net.picklejar.ignemadferrum.common.catalog.blocks.BuildingBlocks.Entry.grassyIds().stream(),
                        net.picklejar.ignemadferrum.common.catalog.blocks.LitterBlocks.Entry.grassyIds().stream()).map(id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id))).toArray(net.minecraft.world.level.block.Block[]::new)));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.ItemTintSources event) -> event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "texture_average"), net.picklejar.ignemadferrum.client.TextureAverageTint.MAP_CODEC));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) -> event.register(java.util.List.of(new net.picklejar.ignemadferrum.client.WitheredTint()),
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "withered_grass"))));
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(IafMenuScreens::onScreenBackground);

        CloudyClouds.install();
        MapPlaces.install();
        StrawBedRest.install();
        modEventBus.addListener(IafInventoryScreens::registerScreens);
        NeoForge.EVENT_BUS.addListener(IafInventoryScreens::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(IafInventoryScreens::onForeground);
        NeoForge.EVENT_BUS.addListener(IafInventoryScreens::onBackground);
        NeoForge.EVENT_BUS.addListener(HandsHotbar::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(HandsHotbar::onScroll);
        NeoForge.EVENT_BUS.addListener(FistGuardInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(CombatModeSync::onClientTick);
        NeoForge.EVENT_BUS.addListener(SmithingClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SmithingClient::onTooltip);
        NeoForge.EVENT_BUS.addListener(StationView::onTick);
        NeoForge.EVENT_BUS.addListener(StationView::onFrame);
        NeoForge.EVENT_BUS.addListener(StationView::onMovement);
        NeoForge.EVENT_BUS.addListener(StationView::onFov);
        NeoForge.EVENT_BUS.addListener(StationView::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(StationView::onMouseButton);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, StationView::onInteraction);
        NeoForge.EVENT_BUS.addListener(StationView::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, StationView::onScroll);
        Smithing.openStation = StationView::enter;
        StationS2C.clientHandler = StationView::receive;
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true,
                SmithingClient::onLeftClick);
        NeoForge.EVENT_BUS.addListener(CombatFeedback::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(SwingTrail::onRenderLevel);
        NeoForge.EVENT_BUS.addListener(LockOn::onRenderLevel);
        NeoForge.EVENT_BUS.addListener(CombatTooltips::onTooltip);
        StaminaHud.install();
        NeoForge.EVENT_BUS.addListener(StaminaHud::onClientTick);
        NeoForge.EVENT_BUS.addListener(StaminaHud::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(CombatRose::onClientTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, BreakingClient::onInteraction);
        NeoForge.EVENT_BUS.addListener(BreakingClient::onClientTick);
        BreakingClient.install();
        net.picklejar.ignemadferrum.network.KnowledgeS2C.clientHandler = packet -> packet.fresh().forEach(id -> TerritoryToast.show(Notices.KNOWLEDGE,
                net.picklejar.ignemadferrum.knowledge.Knowledge.name(id).getString()));
        net.picklejar.ignemadferrum.network.NoticeS2C.clientHandler = packet -> {
            var icon = packet.item().isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY
                    : new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(packet.item())));
            TerritoryToast.show(Notices.SMITHING, net.minecraft.network.chat.Component.translatable(packet.heading(), packet.args().toArray()).getString(),
                    net.minecraft.network.chat.Component.translatable(packet.text(), packet.args().size() > 2
                    ? net.minecraft.network.chat.Component.translatableWithFallback(packet.args().get(2), icon.getHoverName().getString()) : "").getString(), icon);
        };
        CraftingClient.install();
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CraftingClient::onClick);
        NeoForge.EVENT_BUS.addListener(CraftingClient::onKey);
        NeoForge.EVENT_BUS.addListener(CraftingClient::onClose);
        NeoForge.EVENT_BUS.addListener(CraftingClient::onRender);
        NeoForge.EVENT_BUS.addListener(CombatRose::onInteraction);
        NeoForge.EVENT_BUS.addListener(FirstPersonBody::onRenderHand);
        NeoForge.EVENT_BUS.addListener(LockOn::onClientTick);
        NeoForge.EVENT_BUS.addListener(DodgeInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(SitInput::onClientTick);
        HitFlowHud.install();
        StatusHud.install();
        WornLayer.install();
        modEventBus.addListener(BodyBlood::addLayers);
        modEventBus.addListener(PersonRenderer::registerLayers);
        modEventBus.addListener(PersonRenderer::registerRenderers);
        modEventBus.addListener(CancerRenderer::registerLayers);
        modEventBus.addListener(CancerRenderer::registerRenderers);
        modEventBus.addListener(ThrownSpearRenderer::registerRenderers);
        modEventBus.addListener(SpearDraw::registerProperties);
        modEventBus.addListener(SmithingClient::registerProperties);
        modEventBus.addListener(net.picklejar.ignemadferrum.client.smithing.HeldPiece::register);
        modEventBus.addListener(SmithingClient::registerRenderers);
        modEventBus.addListener(StillItems::registerPipelines);
        NeoForge.EVENT_BUS.addListener(StillItems::onLeave);
        NeoForge.EVENT_BUS.addListener(StillItems::beforeFeatures);
        NeoForge.EVENT_BUS.addListener(StillItems::afterFeatures);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) -> {
            int doneness = event.getItemStack().getOrDefault(net.picklejar.ignemadferrum.fire.Hearths.DONENESS.get(), 0);
            if (doneness > 0) {
                event.getToolTip().add(1, net.minecraft.network.chat.Component.translatable(doneness >= 2 ? "tooltip.iaf.burnt" : "tooltip.iaf.cooked")
                        .withStyle(doneness >= 2 ? net.minecraft.ChatFormatting.DARK_GRAY : net.minecraft.ChatFormatting.GOLD));
            }
        });
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(net.picklejar.ignemadferrum.fire.Hearths.HEARTH_ENTITY.get(), net.picklejar.ignemadferrum.client.HearthRenderer::new));
        modEventBus.addListener((EntityRenderersEvent.AddLayers event) -> WornLayer.addLayers(event));
        LockOn.install();
        net.picklejar.ignemadferrum.network.GatherS2C.clientHandler = net.picklejar.ignemadferrum.client.anim.GatherPose::receive;
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(net.picklejar.ignemadferrum.wood.Woodwork.CHOPPING_ENTITY.get(), net.picklejar.ignemadferrum.client.ChoppingBlockRenderer::new));
        NeoForge.EVENT_BUS.addListener(LockOn::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(BowAim::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(BowAim::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(CameraShake::onCameraAngles);
        CombatAnimator.install();
        LoreBookItem.openOnClient = () -> Minecraft.getInstance()
                .setScreen(new LoreBookScreen(null));
        net.picklejar.ignemadferrum.guide.InfoBookItem.openOnClient = book -> Minecraft.getInstance()
                .setScreen(new net.picklejar.ignemadferrum.client.InfoScreen(null, book, null));
        modEventBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
                event.addListener(net.picklejar.ignemadferrum.client.InfoChapters.ID, new net.picklejar.ignemadferrum.client.InfoChapters.Loader()));
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> new IafSettingsScreen(parent));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) ->
                net.picklejar.ignemadferrum.client.FullMapScreen.preload(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            StationView.clear();
            CloudyClouds.clear();
            MapPlaces.clear();
            StatusHud.clear();
            WornLayer.clear();
            CombatAnimator.clear();
            SwingTrail.clear();
            BodyBlood.clear();
            SeeYa.clear();
            BoneAnimations.clear();
            CombatRose.clear();
            GuideS2C.shown = GuideS2C.NOTHING;
            GuideHud.clear();
            HintNote.clear();
            InfoRecipes.forget();
            Smithing.forgetClicks();
            if (ServerLifecycleHooks.getCurrentServer() == null) {
                IgnemAdFerrum.showDefaults();
            }
        });
    }

    public void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(KEYS);
        event.register(OPEN_MENU_KEY);
        event.register(OPEN_MAP_KEY);
        event.register(MAP_TELEPORT_KEY);
        event.register(SKILLS_KEY);
        event.register(QUESTS_KEY);
        event.register(SHOW_QUEST_KEY);
        event.register(CombatRose.READY_KEY);
        event.register(LockOn.LOCK_KEY);
        event.register(DodgeInput.DODGE_KEY);
        event.register(SitInput.SIT_KEY);
        event.register(StationView.MODE_KEY);
    }

    public void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean openMenu = OPEN_MENU_KEY.consumeClick();
        boolean openMap = OPEN_MAP_KEY.consumeClick();
        boolean openQuests = QUESTS_KEY.consumeClick();
        boolean openSkills = SKILLS_KEY.consumeClick();
        boolean showQuest = SHOW_QUEST_KEY.consumeClick();
        SwingTrail.tick();
        CombatFeedback.tick();
        BodyBlood.tick();
        HandsHotbar.clampSelection();

        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }

        if (openMap) {
            minecraft.setScreen(new FullMapScreen(null));
        } else if (openQuests) {
            minecraft.setScreen(new QuestScreen());
        } else if (openSkills) {
            minecraft.setScreen(new SkillsScreen());
        } else if (openMenu) {
            String chapter = HintNote.takeChapter();
            IafMenuScreen menu = new IafMenuScreen(null);
            minecraft.setScreen(chapter == null ? menu : new InfoScreen(menu, InfoChapters.get(chapter) == null ? InfoChapters.DEFAULT_BOOK : InfoChapters.get(chapter).book(), chapter));
        } else if (showQuest && !HintNote.dismiss()) {
            GuideHud.toggle();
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
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "territory_toast"),
                (gui, deltaTracker) -> TerritoryToast.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "breaking"), BreakingClient::render);
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hint"),
                (gui, deltaTracker) -> HintNote.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "stamina"),
                (gui, deltaTracker) -> StaminaHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "combat_rose"),
                (gui, deltaTracker) -> CombatRose.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "lock_on"),
                (gui, deltaTracker) -> LockOn.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hit_flow"),
                (gui, deltaTracker) -> HitFlowHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "threat"),
                (gui, deltaTracker) -> SeeYa.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "wound_flash"),
                (gui, deltaTracker) -> CombatFeedback.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "incoming_attack"),
                (gui, deltaTracker) -> IncomingAttack.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "status"),
                (gui, deltaTracker) -> StatusHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "station_book"),
                (gui, deltaTracker) -> {
                    StationBook.render(gui);
                    StationTray.render(gui);
                });
        event.registerAboveAll(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "guide"),
                (gui, deltaTracker) -> GuideHud.render(gui));
    }
}
