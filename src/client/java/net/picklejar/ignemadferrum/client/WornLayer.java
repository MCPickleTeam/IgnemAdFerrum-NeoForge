package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.client.anim.EntityIdHolder;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;
import net.picklejar.ignemadferrum.network.WornS2C;

/**
 * Shows what players (and bandits) wear on them. Each worn thing is drawn as its own shell over the body, in its own
 * volume from the skin out, in its own look ({@code textures/entity/worn/<id>.png}). A dyed thing is drawn from its
 * grey base tinted with its dye, its trim (buckles, soles, gold edging) over it in its own colours. Dirt and blood on
 * a thing show over it as they build up, and a wet thing is darker. The arms' shells are drawn in first person too.
 */
public final class WornLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    // per wearer: worn stuff by slot, "id#DBW" (dirt blood wet 0..9) + "#rrggbb" if dyed
    private static final Map<Integer, List<String>> WORN = new HashMap<>();

    private enum Place { HEAD, BODY, BODY_ONLY, ARMS, LEGS, SHINS }

    // where a slot gets drawn, by slot only so new stuff (addons too) just works: head on head, torso on body and arms
    // (cuirass body only), arms on arms, legs on legs, shoes and greaves on shins. small stuff not drawn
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

    // shells made on first use
    private static boolean layers;
    // one model per slot and look (drawing is deferred so each keeps its parts)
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
        WornExtras.clear();  // reread next time, packs may change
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

    // one worn thing: id, dirt blood wet 0..1, dye or -1
    private record Worn(String id, float dirt, float blood, float wet, int dye, String construction, boolean chained, boolean lined) {
        // cache, same strings every frame for everyone around
        private static final Map<String, Worn> PARSED = new HashMap<>();

        static Worn parse(String entry) {
            return PARSED.computeIfAbsent(entry, Worn::read);
        }

        private static Worn read(String entry) {
            String[] parts = entry.split("#");
            // after "@" how it was made and what's fitted (WornSync.variant)
            String[] idAndVariant = parts[0].split("@", 2);
            String id = idAndVariant[0];
            String construction = "";
            boolean chained = false;
            boolean lined = false;
            if (idAndVariant.length > 1) {
                String[] variant = idAndVariant[1].split(",", -1);
                construction = variant[0];
                for (int i = 1; i < variant.length; i++) {
                    chained |= variant[i].equals("c");
                    lined |= variant[i].equals("l");
                }
            }
            if (parts.length < 2 || parts[1].length() < 3) {
                return new Worn(id, 0, 0, 0, -1, construction, chained, lined);
            }
            int dye = parts.length > 2 ? Integer.parseInt(parts[2], 16) : -1;
            return new Worn(id, digit(parts[1], 0), digit(parts[1], 1), digit(parts[1], 2), dye, construction, chained, lined);
        }

        private static float digit(String digits, int at) {
            return Character.digit(digits.charAt(at), 10) / 9.0F;
        }

        Identifier texture(String suffix) {
            Identifier item = Identifier.parse(id);
            if (!construction.isEmpty() && (suffix.isEmpty() || suffix.startsWith("_extra"))) {
                // coat of plates, own covered look if any
                Identifier own = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID,
                        "textures/entity/worn/" + item.getPath() + "_" + construction + suffix + ".png");
                if (exists(own)) {
                    return own;
                }
            }
            return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID,
                    "textures/entity/worn/" + item.getPath() + suffix + ".png");
        }

        private static final Map<Identifier, Boolean> EXISTS = new HashMap<>();

        static boolean exists(Identifier texture) {
            return EXISTS.computeIfAbsent(texture, t -> Minecraft.getInstance().getResourceManager().getResource(t).isPresent());
        }
    }

    // passes per thing, cached
    private static final Map<Worn, List<Object[]>> PASSES = new HashMap<>();

    // (texture, tint, translucent)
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
        // mail at joints where plate leaves gaps, lining edge under plate
        if (thing.chained() && Worn.exists(thing.texture("_chained"))) {
            passes.add(new Object[]{thing.texture("_chained"), wet, false});
        }
        if (thing.lined() && Worn.exists(thing.texture("_lined"))) {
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

    // raised parts: dyed + trim or as painted, darker wet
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
        List<String> worn = WORN.get(holder.iaf$entityId());
        if (worn == null || state.isInvisible || !layers) {
            return;
        }
        EquipmentSlotKind[] kinds = EquipmentSlotKind.values();
        int order = 0;
        // surcoat/tabard/mantle hides raised parts marked as under it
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
                HumanoidModel<HumanoidRenderState> model = modelFor(kinds[i], place);
                for (Object[] pass : passes(thing)) {
                    Identifier texture = (Identifier) pass[0];
                    collector.order(order++).submitModel(model, state, poseStack, (boolean) pass[2]
                                    ? RenderTypes.armorTranslucent(texture) : RenderTypes.armorCutoutNoCull(texture),
                            light, OverlayTexture.NO_OVERLAY, (int) pass[1], null, state.outlineColor, null);
                }
                // rims ridges cops brim belt if any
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

    // arm shells over 1st person arms: arm poses copied on each, drawn in the same pose stack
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

    // wet = darker
    private static int wetTint(float wet) {
        int shade = (int) (255 - 80 * wet);
        return 0xFF000000 | shade << 16 | shade << 8 | Math.min(255, shade + 12);
    }

    // soil fades in as it builds
    private static int alpha(float amount) {
        return ((int) (Math.min(1.0F, 0.25F + amount) * 255) << 24) | 0xFFFFFF;
    }

    // offset from body: clothing tight, mail above, plate above mail, and overlapping stuff in a layer apart too
    // (gloves over sleeves, wraps and shoes over trousers, boots under greaves) so no two shells z-fight
    private static float inflate(EquipmentSlotKind kind) {
        return switch (kind) {
            case SHIRT, TROUSERS -> 0.06F;
            case SOCKS -> 0.08F;
            case HAT -> 0.10F;
            case GLOVES -> 0.12F;
            case SLEEVE -> 0.09F;  // padding under vambraces, over shirt under gloves
            case CHAUSSES, COIF -> 0.25F;
            case CHAINMAIL -> 0.28F;
            case SHOES -> 0.32F;  // over the mail chausses
            case BOOTS -> 0.54F;  // sabatons over everything
            case HELMET, CUIRASS -> 0.45F;
            case GREAVES, VAMBRACE -> 0.50F;
            case TABARD -> 0.58F;
            default -> 0.2F;
        };
    }

    // model per slot and look, made once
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

    // skin overlay (hat jacket sleeves) hidden under worn stuff so clothes can sit tight without it poking through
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
