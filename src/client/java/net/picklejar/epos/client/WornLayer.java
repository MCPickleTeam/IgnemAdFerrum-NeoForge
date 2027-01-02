package net.picklejar.epos.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.client.anim.EntityIdHolder;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.network.WornS2C;

public final class WornLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    private static final Map<Integer, List<String>> WORN = new HashMap<>();

    private enum Place { HEAD, BODY, BODY_ONLY, ARMS, LEGS, SHINS }

    private static Place placeOf(EquipmentSlotKind kind) {
        return switch (kind) {
            case HAT, COIF, HELMET -> Place.HEAD;
            case SHIRT, CHAINMAIL, TABARD -> Place.BODY;
            case CUIRASS -> Place.BODY_ONLY;
            case GLOVES, SLEEVE, VAMBRACE -> Place.ARMS;
            case TROUSERS, CHAUSSES -> Place.LEGS;
            case GREAVES, SHOES, SOCKS, BOOTS -> Place.SHINS;
            default -> null;
        };
    }

    private static boolean layers;
    private static final Map<String, HumanoidModel<HumanoidRenderState>> MODELS = new HashMap<>();

    public WornLayer(RenderLayerParent<S, M> parent) {
        super(parent);
        layers = true;
    }

    public static void install() {
        WornS2C.clientHandler = packet -> WORN.put(packet.entityId(), packet.items());
    }

    public static void clear() {
        WORN.clear();
        WornExtras.clear();
        WornMesh.clear();
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            AvatarRenderer<?> renderer = event.getPlayerRenderer(skin);
            if (renderer != null) {
                addTo(renderer);
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTo(AvatarRenderer<?> renderer) {
        ((LivingEntityRenderer) renderer).addLayer(new WornLayer(
                (RenderLayerParent) (Object) renderer));
    }

    private record Worn(String id, float dirt, float blood, float wet, int dye, Set<String> looks, Map<String, String> metals, Identifier trim) {
        private static final Map<String, Worn> PARSED = new HashMap<>();

        static Worn parse(String entry) {
            return PARSED.computeIfAbsent(entry, Worn::read);
        }

        private static Worn read(String whole) {
            String[] entryAndTrim = whole.split("%", 2);
            Identifier trim = entryAndTrim.length > 1 ? Identifier.tryParse(entryAndTrim[1]) : null;
            String[] parts = entryAndTrim[0].split("#");
            String[] idAndVariant = parts[0].split("@", 2);
            String id = idAndVariant[0];
            Set<String> looks = new java.util.HashSet<>();
            Map<String, String> metals = new HashMap<>();
            for (String look : idAndVariant.length > 1 ? idAndVariant[1].split(",") : new String[0]) {
                String[] lookAndMetal = look.split("=", 2);
                looks.add(lookAndMetal[0]);
                if (lookAndMetal.length > 1) {
                    metals.put(lookAndMetal[0], lookAndMetal[1]);
                }
            }
            if (parts.length < 2 || parts[1].length() < 3) {
                return new Worn(id, 0, 0, 0, -1, looks, metals, trim);
            }
            int dye = parts.length > 2 ? Integer.parseInt(parts[2], 16) : -1;
            return new Worn(id, digit(parts[1], 0), digit(parts[1], 1), digit(parts[1], 2), dye, looks, metals, trim);
        }

        Worn of(String metal) {
            if (metal == null) {
                return this;
            }
            var own = net.picklejar.epos.common.catalog.items.MetalCatalog.ofItem(id);
            String path = id.substring(id.indexOf(':') + 1);
            Worn other = new Worn("epos:" + metal + "_" + (own == null ? path : path.substring(own.id.length() + 1)), dirt, blood, wet, dye, looks, metals, trim);
            return exists(other.texture("")) ? other : this;
        }

        TextureAtlasSprite sprite() {
            return trim == null ? null : Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ARMOR_TRIMS).getSprite(trim);
        }

        private static float digit(String digits, int at) {
            return Character.digit(digits.charAt(at), 10) / 9.0F;
        }

        Identifier texture(String suffix) {
            Identifier item = Identifier.parse(id);
            return Identifier.fromNamespaceAndPath(Epos.MODID,
                    "textures/entity/worn/" + item.getPath() + suffix + ".png");
        }

        private static final Map<Identifier, Boolean> EXISTS = new HashMap<>();

        static boolean exists(Identifier texture) {
            return EXISTS.computeIfAbsent(texture, t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
        }
    }

    private static final Map<Worn, List<Object[]>> PASSES = new HashMap<>();

    private static List<Object[]> passes(Worn thing) {
        return PASSES.computeIfAbsent(thing, WornLayer::makePasses);
    }

    private static List<Object[]> makePasses(Worn thing) {
        List<Object[]> passes = new ArrayList<>();
        int wet = wetTint(thing.wet());
        if (thing.dye() >= 0) {
            passes.add(new Object[]{thing.texture("_dye"), multiply(wet, 0xFF000000 | thing.dye()), false});
            passes.add(new Object[]{thing.texture("_trim"), wet, false});
        } else {
            passes.add(new Object[]{thing.texture(""), wet, false});
        }
        boolean plain = WornMesh.of(thing.id()).isEmpty();
        if (plain && thing.looks().contains("chained") && Worn.exists(thing.texture("_chained"))) {
            passes.add(new Object[]{thing.texture("_chained"), wet, false});
        }
        if (plain && thing.looks().contains("lined") && Worn.exists(thing.texture("_lined"))) {
            passes.add(new Object[]{thing.texture("_lined"), wet, false});
        }
        if (thing.dirt() > 0 && ClientSettings.wornSoiling) {
            passes.add(new Object[]{thing.texture("_dirt"), alpha(thing.dirt()), true});
        }
        if (thing.blood() > 0 && ClientSettings.wornSoiling) {
            passes.add(new Object[]{thing.texture("_blood"), alpha(thing.blood()), true});
        }
        return passes;
    }

    private static final Map<Worn, List<Object[]>> EXTRA_PASSES = new HashMap<>();

    private static List<Object[]> extraPasses(Worn thing) {
        return EXTRA_PASSES.computeIfAbsent(thing, t -> {
            int wet = wetTint(t.wet());
            if (t.dye() >= 0) {
                return List.of(new Object[]{t.texture("_extra_dye"), multiply(wet, 0xFF000000 | t.dye())},
                        new Object[]{t.texture("_extra_trim"), wet});
            }
            return List.<Object[]>of(new Object[]{t.texture("_extra"), wet});
        });
    }

    private static int multiply(int a, int b) {
        int r = ((a >> 16) & 0xFF) * ((b >> 16) & 0xFF) / 255;
        int g = ((a >> 8) & 0xFF) * ((b >> 8) & 0xFF) / 255;
        int bl = (a & 0xFF) * (b & 0xFF) / 255;
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        if (!(state instanceof EntityIdHolder holder)) {
            return;
        }
        List<String> worn = WORN.get(holder.epos$entityId());
        if (worn == null || state.isInvisible || !layers) {
            return;
        }
        draw(poseStack, collector, light, state, getParentModel(), worn);
    }

    static void draw(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidRenderState state, HumanoidModel<?> figure, List<String> worn) {
        EquipmentSlotKind[] kinds = EquipmentSlotKind.values();
        int order = 0;
        int outer = EquipmentSlotKind.TABARD.ordinal();
        boolean overGarment = outer < worn.size() && !worn.get(outer).isEmpty();
        for (int column = 0; column <= 3; column++) {
            for (int i = 0; i < Math.min(kinds.length, worn.size()); i++) {
                if (kinds[i].layer != column || worn.get(i).isEmpty()) {
                    continue;
                }
                Worn thing = Worn.parse(worn.get(i));
                Place place = placeOf(kinds[i]);
                if (place == null) {
                    continue;
                }
                var mesh = place == Place.BODY || place == Place.LEGS ? Optional.<WornMesh>empty() : WornMesh.of(thing.id());
                if (mesh.isPresent()) {
                    poseStack.pushPose();
                    figure.root().translateAndRotate(poseStack);
                    boolean covered = place == Place.BODY_ONLY && overGarment;
                    for (ModelPart part : carriers(place, figure)) {
                        boolean mirror = part == figure.rightArm || part == figure.rightLeg;
                        poseStack.pushPose();
                        part.translateAndRotate(poseStack);
                        order = submitMesh(mesh.get(), thing, poseStack, collector, order, covered, mirror, light);
                        poseStack.popPose();
                    }
                    poseStack.popPose();
                    continue;
                }
                HumanoidModel<HumanoidRenderState> model = modelFor(kinds[i], place);
                for (Object[] pass : passes(thing)) {
                    Identifier texture = (Identifier) pass[0];
                    collector.order(order++).submitModel(model, state, poseStack, (boolean) pass[2]
                                    ? RenderTypes.armorTranslucent(texture) : RenderTypes.armorCutoutNoCull(texture),
                            light, OverlayTexture.NO_OVERLAY, (int) pass[1], null, state.outlineColor, null);
                }
                var extras = WornExtras.model(thing.id());
                if (extras.isPresent()) {
                    for (Object[] pass : extraPasses(thing)) {
                        Identifier texture = (Identifier) pass[0];
                        collector.order(order++).submitModel(extras.get().under(overGarment && kinds[i] != EquipmentSlotKind.TABARD),
                                state, poseStack, RenderTypes.armorCutoutNoCull(texture),
                                light, OverlayTexture.NO_OVERLAY, (int) pass[1], null, state.outlineColor, null);
                    }
                }
            }
        }
    }

    private static List<ModelPart> carriers(Place place, HumanoidModel<?> model) {
        return switch (place) {
            case HEAD -> List.of(model.head);
            case ARMS -> List.of(model.rightArm, model.leftArm);
            case SHINS -> List.of(model.rightLeg, model.leftLeg);
            default -> List.of(model.body);
        };
    }

    private static int submitMesh(WornMesh mesh, Worn thing, PoseStack poseStack, SubmitNodeCollector collector, int order, boolean covered, boolean mirror, int light) {
        List<String> metals = new ArrayList<>();
        metals.add(null);
        metals.addAll(new java.util.TreeSet<>(thing.metals().values()));
        TextureAtlasSprite trim = thing.sprite();
        for (boolean stain : new boolean[] {false, true}) {
            for (String metal : metals) {
                for (Object[] pass : passes(thing.of(metal))) {
                    if ((boolean) pass[2] != stain) {
                        continue;
                    }
                    Identifier texture = (Identifier) pass[0];
                    collector.order(order++).submitCustomGeometry(poseStack,
                            stain ? RenderTypes.armorTranslucent(texture) : RenderTypes.armorCutoutNoCull(texture),
                            (pose, buffer) -> mesh.draw(pose, buffer, thing.looks(), thing.metals(), metal, covered, mirror, (int) pass[1], light));
                }
            }
            if (!stain && trim != null) {
                collector.order(order++).submitCustomGeometry(poseStack, Sheets.armorTrimsSheet(true),
                        (pose, buffer) -> mesh.drawTrim(pose, buffer, trim, thing.looks(), covered, mirror, wetTint(thing.wet()), light));
            }
        }
        return order;
    }

    public static void submitFirstPersonArms(int entityId, PlayerModel player, PoseStack poseStack,
            SubmitNodeCollector collector, int light) {
        List<String> worn = WORN.get(entityId);
        if (worn == null || !layers) {
            return;
        }
        EquipmentSlotKind[] kinds = EquipmentSlotKind.values();
        for (int column = 0; column <= 3; column++) {
            for (int i = 0; i < Math.min(kinds.length, worn.size()); i++) {
                if (kinds[i].layer != column || worn.get(i).isEmpty()) {
                    continue;
                }
                Worn thing = Worn.parse(worn.get(i));
                Place place = placeOf(kinds[i]);
                if (place != Place.BODY && place != Place.ARMS) {
                    continue;
                }
                var mesh = place == Place.ARMS ? WornMesh.of(thing.id()) : Optional.<WornMesh>empty();
                if (mesh.isPresent()) {
                    for (ModelPart arm : List.of(player.rightArm, player.leftArm)) {
                        poseStack.pushPose();
                        arm.translateAndRotate(poseStack);
                        submitMesh(mesh.get(), thing, poseStack, collector, 0, false, arm == player.rightArm, light);
                        poseStack.popPose();
                    }
                    continue;
                }
                HumanoidModel<HumanoidRenderState> model = modelFor(kinds[i], place);
                for (ModelPart[] pair : new ModelPart[][]{{model.rightArm, player.rightArm}, {model.leftArm, player.leftArm}}) {
                    pair[0].loadPose(pair[1].storePose());
                    pair[0].visible = true;
                    for (Object[] pass : passes(thing)) {
                        Identifier texture = (Identifier) pass[0];
                        collector.submitModelPart(pair[0], poseStack, (boolean) pass[2]
                                        ? RenderTypes.armorTranslucent(texture) : RenderTypes.armorCutoutNoCull(texture),
                                light, OverlayTexture.NO_OVERLAY, null, (int) pass[1], null);
                    }
                }
            }
        }
    }

    static boolean visorDown(int entityId) {
        List<String> worn = WORN.get(entityId);
        int helmet = EquipmentSlotKind.HELMET.ordinal();
        if (worn == null || helmet >= worn.size() || worn.get(helmet).isEmpty()) {
            return false;
        }
        Set<String> looks = Worn.parse(worn.get(helmet)).looks();
        return looks.contains("visor") && !looks.contains("up");
    }

    private static int wetTint(float wet) {
        int shade = (int) (255 - 80 * wet);
        return 0xFF000000 | shade << 16 | shade << 8 | Math.min(255, shade + 12);
    }

    private static int alpha(float amount) {
        return ((int) (Math.min(1.0F, 0.25F + amount) * 255) << 24) | 0xFFFFFF;
    }

    private static float inflate(EquipmentSlotKind kind) {
        return switch (kind) {
            case SHIRT, TROUSERS -> 0.06F;
            case SOCKS -> 0.08F;
            case HAT -> 0.10F;
            case GLOVES -> 0.12F;
            case SLEEVE -> 0.09F;
            case CHAUSSES, COIF -> 0.25F;
            case CHAINMAIL -> 0.28F;
            case SHOES -> 0.32F;
            case BOOTS -> 0.54F;
            case HELMET, CUIRASS -> 0.45F;
            case GREAVES, VAMBRACE -> 0.50F;
            case TABARD -> 0.58F;
            default -> 0.2F;
        };
    }

    private static HumanoidModel<HumanoidRenderState> modelFor(EquipmentSlotKind kind, Place place) {
        return MODELS.computeIfAbsent(kind.name() + "/" + place.name(), key -> {
            HumanoidModel<HumanoidRenderState> model = new HumanoidModel<>(LayerDefinition.create(
                    HumanoidModel.createMesh(new CubeDeformation(inflate(kind)), 0.0F), 64, 32).bakeRoot());
            show(model, place);
            return model;
        });
    }

    private static void show(HumanoidModel<HumanoidRenderState> model, Place place) {
        model.head.visible = place == Place.HEAD;
        model.hat.visible = false;
        model.body.visible = place == Place.BODY || place == Place.BODY_ONLY;
        model.rightArm.visible = place == Place.BODY || place == Place.ARMS;
        model.leftArm.visible = model.rightArm.visible;
        model.rightLeg.visible = place == Place.LEGS || place == Place.SHINS;
        model.leftLeg.visible = model.rightLeg.visible;
    }

    public static void hideCoveredSkin(PlayerModel model, int entityId) {
        List<String> worn = WORN.get(entityId);
        if (worn == null) {
            return;
        }
        EquipmentSlotKind[] all = EquipmentSlotKind.values();
        for (int i = 0; i < Math.min(worn.size(), all.length); i++) {
            if (worn.get(i).isEmpty()) {
                continue;
            }
            Place place = placeOf(all[i]);
            if (place == null) {
                continue;
            }
            switch (place) {
                case HEAD -> model.hat.visible = false;
                case BODY -> {
                    model.jacket.visible = false;
                    model.rightSleeve.visible = false;
                    model.leftSleeve.visible = false;
                }
                case BODY_ONLY -> model.jacket.visible = false;
                case ARMS -> {
                    model.rightSleeve.visible = false;
                    model.leftSleeve.visible = false;
                }
                case LEGS, SHINS -> {
                    model.rightPants.visible = false;
                    model.leftPants.visible = false;
                }
            }
        }
    }
}
