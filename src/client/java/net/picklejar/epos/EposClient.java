package net.picklejar.epos;

import net.picklejar.epos.client.ClientSettings;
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
import net.picklejar.epos.client.PersonRenderer;
import net.picklejar.epos.client.BreakingClient;
import net.picklejar.epos.client.CraftingClient;
import net.picklejar.epos.client.BlindlingRenderer;
import net.picklejar.epos.client.CancerRenderer;
import net.picklejar.epos.client.CreatureLook;
import net.picklejar.epos.client.CreatureRenderer;
import net.picklejar.epos.client.BodyBlood;
import net.picklejar.epos.client.BowAim;
import net.picklejar.epos.client.CameraShake;
import net.picklejar.epos.client.CombatFeedback;
import net.picklejar.epos.client.CombatModeSync;
import net.picklejar.epos.client.CombatRose;
import net.picklejar.epos.client.CombatTooltips;
import net.picklejar.epos.client.QuestScreen;
import net.picklejar.epos.client.DodgeInput;
import net.picklejar.epos.client.SitInput;
import net.picklejar.epos.client.SurrenderInput;
import net.picklejar.epos.client.FistGuardInput;
import net.picklejar.epos.client.FullMapScreen;
import net.picklejar.epos.client.GuideHud;
import net.picklejar.epos.client.InfoRecipes;
import net.picklejar.epos.client.HandsHotbar;
import net.picklejar.epos.client.HitFlowHud;
import net.picklejar.epos.client.EposInventoryScreens;
import net.picklejar.epos.client.EposMenuScreen;
import net.picklejar.epos.client.EposMenuScreens;
import net.picklejar.epos.client.EposSettingsScreen;
import net.picklejar.epos.client.EposTitleScreen;
import net.picklejar.epos.client.IncomingAttack;
import net.picklejar.epos.client.InteractionProgressBarRenderer;
import net.picklejar.epos.client.InteractionTimingClientHandler;
import net.picklejar.epos.client.LockOn;
import net.picklejar.epos.client.MapPlaces;
import net.picklejar.epos.client.StrawBedRest;
import net.picklejar.epos.client.LoreBookScreen;
import net.picklejar.epos.client.CloudyClouds;
import net.picklejar.epos.client.SkillsScreen;
import net.picklejar.epos.client.SpearDraw;
import net.picklejar.epos.client.StaminaHud;
import net.picklejar.epos.client.StatusHud;
import net.picklejar.epos.client.SwingTrail;
import net.picklejar.epos.client.HintNote;
import net.picklejar.epos.client.InfoChapters;
import net.picklejar.epos.client.InfoScreen;
import net.picklejar.epos.client.Notices;
import net.picklejar.epos.client.ReputationNumbers;
import net.picklejar.epos.client.SpeechBubbles;
import net.picklejar.epos.client.TalkView;
import net.picklejar.epos.client.TerritoryToast;
import net.picklejar.epos.client.SeeYa;
import net.picklejar.epos.client.ThrownSpearRenderer;
import net.picklejar.epos.client.CarriedLayer;
import net.picklejar.epos.client.WornLayer;
import net.picklejar.epos.client.anim.BoneAnimations;
import net.picklejar.epos.client.anim.CombatAnimator;
import net.picklejar.epos.client.anim.FirstPersonBody;
import net.picklejar.epos.client.StillItems;
import net.picklejar.epos.client.smithing.SmithingClient;
import net.picklejar.epos.client.smithing.StationBook;
import net.picklejar.epos.client.smithing.PartProperty;
import net.picklejar.epos.client.smithing.StationTray;
import net.picklejar.epos.client.smithing.StationView;
import net.picklejar.epos.map.LoreBookItem;
import net.picklejar.epos.network.GuideS2C;
import net.picklejar.epos.network.StationS2C;
import net.picklejar.epos.smithing.Smithing;
import org.lwjgl.glfw.GLFW;

@Mod(value = Epos.MODID, dist = Dist.CLIENT)
public class EposClient {
    private static final int SCORCHED = 0xFF2A2622;
    public static final KeyMapping.Category KEYS =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath("epos", "epos"));
    public static final KeyMapping OPEN_MENU_KEY = new KeyMapping(
            "key.epos.open_menu", GLFW.GLFW_KEY_N, EposClient.KEYS);
    public static final KeyMapping OPEN_MAP_KEY = new KeyMapping(
            "key.epos.open_map", GLFW.GLFW_KEY_M, EposClient.KEYS);
    public static final KeyMapping MAP_TELEPORT_KEY = new KeyMapping("key.epos.map_teleport",
            net.neoforged.neoforge.client.settings.KeyConflictContext.GUI, com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_T, EposClient.KEYS);
    public static final KeyMapping SKILLS_KEY = new KeyMapping(
            "key.epos.skills_page", GLFW.GLFW_KEY_K, EposClient.KEYS);
    public static final KeyMapping QUESTS_KEY = new KeyMapping(
            "key.epos.quests", GLFW.GLFW_KEY_J, EposClient.KEYS);
    public static final KeyMapping SHOW_QUEST_KEY = new KeyMapping(
            "key.epos.show_quest", GLFW.GLFW_KEY_H, EposClient.KEYS);

    public EposClient(IEventBus modEventBus, ModContainer container) {
        NeoForge.EVENT_BUS.register(InteractionProgressBarRenderer.class);

        InteractionTimingClientHandler.install();
        LockOn.installFoeStamina();
        SeeYa.install();
        HintNote.install();
        net.picklejar.epos.smithing.ModularTools.viewer = () -> net.minecraft.client.Minecraft.getInstance().player;
        InfoRecipes.init();

        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterGuiLayers);
        modEventBus.addListener(PartProperty::register);
        modEventBus.addListener(net.picklejar.epos.client.smithing.DrawProperty::register);
        modEventBus.addListener(net.picklejar.epos.client.smithing.FillProperty::register);
        modEventBus.addListener(net.picklejar.epos.client.smithing.UpgradeProperty::register);
        modEventBus.addListener(net.picklejar.epos.client.StandFigure::register);
        modEventBus.addListener(net.picklejar.epos.client.BowAim::holdsCrossbow);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.ItemTintSources event) -> event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(Epos.MODID, "trim"), net.picklejar.epos.client.smithing.TrimTint.MAP_CODEC));
        modEventBus.addListener(net.picklejar.epos.client.smithing.FittedProperty::register);
        modEventBus.addListener(net.picklejar.epos.client.smithing.FinishProperty::register);
        net.picklejar.epos.client.banner.EposBannerRenderer.register(modEventBus);
        modEventBus.addListener(net.picklejar.epos.client.BoundModel::register);
        modEventBus.addListener(net.picklejar.epos.client.CrownModel::wrap);
        modEventBus.addListener(net.picklejar.epos.client.CharredModel::register);
        modEventBus.addListener(net.picklejar.epos.client.SparkParticle::register);
        modEventBus.addListener(net.picklejar.epos.client.CinderParticle::register);
        modEventBus.addListener(net.picklejar.epos.client.SootParticle::register);
        modEventBus.addListener(net.picklejar.epos.client.FramedModel::register);
        modEventBus.addListener(net.picklejar.epos.client.GlazedModel::register);
        modEventBus.addListener(net.picklejar.epos.client.MasonryModel::register);
        net.picklejar.epos.client.LushLook.register(modEventBus);
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterSpriteSourcesEvent event) -> event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(Epos.MODID, "cut"), net.picklejar.epos.client.CutTexture.MAP_CODEC));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) -> event.register(java.util.List.of(new net.picklejar.epos.client.AshenTint(net.minecraft.client.color.block.BlockTintSources.grass())),
                java.util.stream.Stream.concat(net.picklejar.epos.common.catalog.blocks.BuildingBlocks.Entry.grassyIds().stream(),
                        net.picklejar.epos.common.catalog.blocks.LitterBlocks.Entry.grassyIds().stream()).map(id -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(Epos.MODID, id))).toArray(net.minecraft.world.level.block.Block[]::new)));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) -> event.register(java.util.List.of(new net.picklejar.epos.client.AshenTint(net.minecraft.client.color.block.BlockTintSources.grassBlock())),
                net.minecraft.world.level.block.Blocks.GRASS_BLOCK));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.ItemTintSources event) -> event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(Epos.MODID, "texture_average"), net.picklejar.epos.client.TextureAverageTint.MAP_CODEC));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) -> event.register(net.picklejar.epos.client.WitheredTint.bands(),
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(Epos.MODID, "withered_grass"))));
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(EposMenuScreens::onScreenBackground);

        CloudyClouds.install();
        MapPlaces.install();
        StrawBedRest.install();
        modEventBus.addListener(EposInventoryScreens::registerScreens);
        modEventBus.addListener(net.picklejar.epos.client.WorldSizeScreen::register);
        NeoForge.EVENT_BUS.addListener(EposInventoryScreens::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(EposInventoryScreens::onForeground);
        NeoForge.EVENT_BUS.addListener(EposInventoryScreens::onBackground);
        NeoForge.EVENT_BUS.addListener(HandsHotbar::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(HandsHotbar::onScroll);
        NeoForge.EVENT_BUS.addListener(FistGuardInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(CombatModeSync::onClientTick);
        NeoForge.EVENT_BUS.addListener(SmithingClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(SmithingClient::onTooltip);
        NeoForge.EVENT_BUS.addListener(StationView::onTick);
        NeoForge.EVENT_BUS.addListener(StationView::onFrame);
        NeoForge.EVENT_BUS.addListener(StationView::onMovement);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.WadingInput::onMovement);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.WadingInput::onTick);
        NeoForge.EVENT_BUS.addListener(StationView::onFov);
        NeoForge.EVENT_BUS.addListener(StationView::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(StationView::onMouseButton);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, net.picklejar.epos.client.CaptiveHud::onInteraction);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, StationView::onInteraction);
        NeoForge.EVENT_BUS.addListener(StationView::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, StationView::onScroll);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onTick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientTickEvent.Post event) -> ReputationNumbers.tick());
        NeoForge.EVENT_BUS.addListener(TalkView::onMovement);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.Voices::onFrame);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onScroll);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onMouseButton);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onInteraction);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onScreenOpening);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, TalkView::onRenderHand);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TalkView::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TalkView::onFov);
        net.picklejar.epos.network.TalkS2C.clientHandler = TalkView::receive;
        net.picklejar.epos.network.TradeS2C.clientHandler = net.picklejar.epos.client.TradeScreen::receive;
        net.picklejar.epos.network.SpeechS2C.clientHandler = SpeechBubbles::receive;
        modEventBus.addListener(SpeechBubbles::registerModifiers);
        NeoForge.EVENT_BUS.addListener(SpeechBubbles::onRender);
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
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, net.picklejar.epos.client.GroundItems::onInteraction);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, BreakingClient::onInteraction);
        NeoForge.EVENT_BUS.addListener(BreakingClient::onClientTick);
        BreakingClient.install();
        net.picklejar.epos.network.KnowledgeS2C.clientHandler = packet -> {
            CloudyClouds.learned();
            if (packet.fresh().stream().anyMatch(id -> net.picklejar.epos.faction.FactionLore.region(id).isPresent())) {
                ClientSettings.load();
                ClientSettings.showSpheres = true;
                ClientSettings.save();
            }
            packet.fresh().stream().filter(id -> !net.picklejar.epos.map.RegionLore.isRegion(id)).forEach(id -> TerritoryToast.show(
                    Notices.KNOWLEDGE, net.picklejar.epos.knowledge.Knowledge.name(id).getString()));
        };
        net.picklejar.epos.network.NoticeS2C.clientHandler = packet -> {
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
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.GrindView::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.GrindView::onInteraction);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.StringView::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.StringView::onTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.StringView::onInteraction);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.StringView::onMovement);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, net.picklejar.epos.client.GrindView::onRenderHand);
        NeoForge.EVENT_BUS.addListener(SurrenderInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.VisorInput::onClientTick);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.SheatheInput::onClientTick);
        HitFlowHud.install();
        StatusHud.install();
        WornLayer.install();
        CarriedLayer.install();
        modEventBus.addListener(BodyBlood::addLayers);
        modEventBus.addListener(PersonRenderer::registerLayers);
        modEventBus.addListener(PersonRenderer::registerRenderers);
        modEventBus.addListener(CancerRenderer::registerLayers);
        modEventBus.addListener(CancerRenderer::registerRenderers);
        modEventBus.addListener(BlindlingRenderer::registerLayers);
        modEventBus.addListener(BlindlingRenderer::registerRenderers);
        modEventBus.addListener(CreatureRenderer::registerRenderers);
        modEventBus.addListener(ThrownSpearRenderer::registerRenderers);
        modEventBus.addListener(SpearDraw::registerProperties);
        modEventBus.addListener(SmithingClient::registerProperties);
        modEventBus.addListener(net.picklejar.epos.client.smithing.HeldPiece::register);
        modEventBus.addListener(SmithingClient::registerRenderers);
        modEventBus.addListener(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent.class, net.picklejar.epos.client.LiquidRenderer::models);
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> {
            event.registerBlockEntityRenderer(net.picklejar.epos.vat.Vats.VAT_ENTITY.get(), net.picklejar.epos.client.LiquidRenderer::vat);
            event.registerBlockEntityRenderer(net.picklejar.epos.vat.Vats.KETTLE_ENTITY.get(), net.picklejar.epos.client.LiquidRenderer::kettle);
            event.registerBlockEntityRenderer(net.picklejar.epos.smithing.Smithing.MILLSTONE_ENTITY.get(), net.picklejar.epos.client.MillstoneRenderer::new);
            event.registerBlockEntityRenderer(net.picklejar.epos.smithing.Smithing.GRINDSTONE_ENTITY.get(), net.picklejar.epos.client.GrindstoneRenderer::new);
            event.registerBlockEntityRenderer(net.picklejar.epos.craft.FrameWork.ENTITY.get(), net.picklejar.epos.client.HideRenderer::new);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RecipesReceivedEvent event) -> net.picklejar.epos.vat.Vats.receive(event.getRecipeMap()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> net.picklejar.epos.vat.Vats.receive(net.minecraft.world.item.crafting.RecipeMap.EMPTY));
        modEventBus.addListener(StillItems::registerPipelines);
        NeoForge.EVENT_BUS.addListener(StillItems::onLeave);
        modEventBus.addListener(net.picklejar.epos.client.StolenMark::register);
        modEventBus.addListener(net.picklejar.epos.client.EdgeMark::register);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.EdgeMark::tooltip);
        NeoForge.EVENT_BUS.addListener(net.picklejar.epos.client.StolenMark::tooltip);
        NeoForge.EVENT_BUS.addListener(StillItems::beforeFeatures);
        NeoForge.EVENT_BUS.addListener(StillItems::afterFeatures);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) -> {
            int doneness = event.getItemStack().getOrDefault(net.picklejar.epos.fire.Hearths.DONENESS.get(), 0);
            if (doneness > 0) {
                event.getToolTip().add(1, net.minecraft.network.chat.Component.translatable(doneness >= 2 ? "tooltip.epos.burnt" : "tooltip.epos.cooked")
                        .withStyle(doneness >= 2 ? net.minecraft.ChatFormatting.DARK_GRAY : net.minecraft.ChatFormatting.GOLD));
            }
        });
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(net.picklejar.epos.fire.Hearths.HEARTH_ENTITY.get(), net.picklejar.epos.client.HearthRenderer::new));
        modEventBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            WornLayer.addLayers(event);
            CarriedLayer.addLayers(event);
        });
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(net.picklejar.epos.fire.Hearths.EMBER_ENTITY.get(), net.picklejar.epos.client.EmberRenderer::new));
        modEventBus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.BlockTintSources event) -> {
            event.register(net.picklejar.epos.client.EmberTint.all(), net.picklejar.epos.fire.Hearths.block("ember"));
            event.register(java.util.List.of(net.minecraft.client.color.block.BlockTintSources.constant(SCORCHED)), net.picklejar.epos.fire.Hearths.block("scorched_grass"));
        });
        modEventBus.addListener((net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) -> event.registerEntityModifier(net.minecraft.client.renderer.entity.FallingBlockRenderer.class,
                (net.minecraft.world.entity.item.FallingBlockEntity falling, net.minecraft.client.renderer.entity.state.FallingBlockRenderState state) -> {
                    if (falling.getBlockState().getBlock() instanceof net.picklejar.epos.fire.EmberBlock) {
                        state.movingBlockRenderState.modelData = net.neoforged.neoforge.model.data.ModelData.of(
                                net.picklejar.epos.fire.EmberBlockEntity.BURNING, falling.getData(net.picklejar.epos.fire.Hearths.FALLING_WOOD.get()));
                    }
                }));
        modEventBus.addListener(net.picklejar.epos.client.anim.CaptivePose::registerModifiers);
        modEventBus.addListener(net.picklejar.epos.client.GroundItems::registerModifiers);
        LockOn.install();
        net.picklejar.epos.network.GatherS2C.clientHandler = net.picklejar.epos.client.anim.GatherPose::receive;
        modEventBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(net.picklejar.epos.wood.Woodwork.CHOPPING_ENTITY.get(), net.picklejar.epos.client.ChoppingBlockRenderer::new));
        NeoForge.EVENT_BUS.addListener(LockOn::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(BowAim::onRenderLayer);
        NeoForge.EVENT_BUS.addListener(BowAim::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(CameraShake::onCameraAngles);
        CombatAnimator.install();
        LoreBookItem.openOnClient = () -> Minecraft.getInstance()
                .setScreen(new LoreBookScreen(null));
        net.picklejar.epos.guide.InfoBookItem.openOnClient = book -> Minecraft.getInstance()
                .setScreen(new net.picklejar.epos.client.InfoScreen(null, book, null));
        modEventBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
                event.addListener(net.picklejar.epos.client.InfoChapters.ID, new net.picklejar.epos.client.InfoChapters.Loader()));
        modEventBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
                event.addListener(net.picklejar.epos.client.MenuNotes.ID, new net.picklejar.epos.client.MenuNotes.Loader()));
        modEventBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
                event.addListener(CreatureLook.RELOAD, new CreatureLook.Loader()));
        modEventBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
                event.addListener(net.picklejar.epos.client.Actions.ID, new net.picklejar.epos.client.Actions.Loader()));
        modEventBus.addListener((net.neoforged.neoforge.client.event.AddClientReloadListenersEvent event) ->
                event.addListener(net.picklejar.epos.client.Voices.ID, new net.picklejar.epos.client.Voices.Loader()));
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> new EposSettingsScreen(parent));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) ->
                net.picklejar.epos.client.FullMapScreen.preload(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            StationView.clear();
            TalkView.clear();
            SpeechBubbles.clear();
            net.picklejar.epos.client.Voices.clear();
            CloudyClouds.clear();
            MapPlaces.clear();
            StatusHud.clear();
            WornLayer.clear();
            CarriedLayer.clear();
            net.picklejar.epos.smithing.Stringing.clear();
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
                Epos.showDefaults();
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
        event.register(SurrenderInput.SURRENDER_KEY);
        event.register(net.picklejar.epos.client.VisorInput.VISOR_KEY);
        event.register(net.picklejar.epos.client.SheatheInput.SHEATHE_KEY);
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
            EposMenuScreen menu = new EposMenuScreen(null);
            minecraft.setScreen(chapter == null ? menu : new InfoScreen(menu, InfoChapters.get(chapter) == null ? InfoChapters.DEFAULT_BOOK : InfoChapters.get(chapter).book(), chapter));
        } else if (showQuest && !HintNote.dismiss()) {
            GuideHud.toggle();
        }
    }

    private void onScreenOpening(ScreenEvent.Opening event) {
        ClientSettings.load();
        if (ClientSettings.mainMenu && event.getNewScreen() != null && event.getNewScreen().getClass() == TitleScreen.class) {
            event.setNewScreen(new EposTitleScreen());
        }
    }

    public void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerBelowAll(Identifier.fromNamespaceAndPath(Epos.MODID, "visor"),
                (gui, deltaTracker) -> net.picklejar.epos.client.VisorInput.render(gui));
        Identifier layerId = Identifier.fromNamespaceAndPath(Epos.MODID, "interaction_progress");
        event.registerAboveAll(layerId, (gui, deltaTracker) -> InteractionProgressBarRenderer.renderProgressBar(gui, deltaTracker));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "captive"),
                (gui, deltaTracker) -> net.picklejar.epos.client.CaptiveHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "aim_actions"),
                (gui, deltaTracker) -> net.picklejar.epos.client.AimActions.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "territory_toast"),
                (gui, deltaTracker) -> TerritoryToast.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "breaking"), BreakingClient::render);
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "hint"),
                (gui, deltaTracker) -> HintNote.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "grinding"),
                (gui, deltaTracker) -> net.picklejar.epos.client.GrindView.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "stringing"),
                (gui, deltaTracker) -> net.picklejar.epos.client.StringView.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "stamina"),
                (gui, deltaTracker) -> StaminaHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "combat_rose"),
                (gui, deltaTracker) -> CombatRose.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "lock_on"),
                (gui, deltaTracker) -> LockOn.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "hit_flow"),
                (gui, deltaTracker) -> HitFlowHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "threat"),
                (gui, deltaTracker) -> SeeYa.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "wound_flash"),
                (gui, deltaTracker) -> CombatFeedback.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "incoming_attack"),
                (gui, deltaTracker) -> IncomingAttack.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "status"),
                (gui, deltaTracker) -> StatusHud.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "station_book"),
                (gui, deltaTracker) -> {
                    StationBook.render(gui);
                    StationTray.render(gui);
                });
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "reputation"), (gui, deltaTracker) -> ReputationNumbers.render(gui));
        event.registerAboveAll(TalkView.LAYER, (gui, deltaTracker) -> TalkView.render(gui));
        event.registerAboveAll(Identifier.fromNamespaceAndPath(Epos.MODID, "guide"),
                (gui, deltaTracker) -> GuideHud.render(gui));
    }
}
