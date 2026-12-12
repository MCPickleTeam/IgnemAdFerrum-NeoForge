package net.picklejar.ignemadferrum.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * The raised parts of what is worn, beyond the shell laid round the body: a helmet's rim, comb and nasal, a cuirass's
 * ridge, collar, faulds and pauldrons, couters and poleyns, a hat's brim, a belt and its buckle. Each worn thing may
 * have them described in {@code assets/<namespace>/worn_extras/<id>.json}: boxes on a body part (head, body, right_arm,
 * left_arm, right_leg, left_leg) in the body's own units, each with its place in the texture
 * ({@code textures/entity/worn/<id>_extra.png}, and {@code _extra_dye} / {@code _extra_trim} for dyeable things).
 * They move with the body, as the shells do. An addon gives its armour relief the same way, with no code.
 */
public final class WornExtras {
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final Map<String, Optional<Models>> MODELS = new HashMap<>();

    // a thing's raised parts: all of them, and those left showing under a garment worn over it
    public record Models(HumanoidModel<HumanoidRenderState> all, HumanoidModel<HumanoidRenderState> uncovered) {
        public HumanoidModel<HumanoidRenderState> under(boolean covered) {
            return covered ? uncovered : all;
        }
    }

    private WornExtras() {
    }

    // forgets what was read (the resources were reloaded)
    public static void clear() {
        MODELS.clear();
    }

    // the raised parts of a worn thing, or none
    public static Optional<Models> model(String itemId) {
        return MODELS.computeIfAbsent(itemId, WornExtras::read);
    }

    private static Optional<Models> read(String itemId) {
        Identifier item = Identifier.parse(itemId);
        Identifier file = Identifier.fromNamespaceAndPath(item.getNamespace(), "worn_extras/" + item.getPath() + ".json");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return Optional.empty();
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray size = json.has("texture_size") ? json.getAsJsonArray("texture_size") : null;
            int texW = size != null ? size.get(0).getAsInt() : 64;
            int texH = size != null ? size.get(1).getAsInt() : 32;
            Map<String, CubeListBuilder> cubes = new HashMap<>();
            Map<String, CubeListBuilder> open = new HashMap<>();
            for (String part : PARTS) {
                cubes.put(part, CubeListBuilder.create());
                open.put(part, CubeListBuilder.create());
            }
            boolean anyCovered = false;
            for (JsonElement element : json.getAsJsonArray("cubes")) {
                JsonObject cube = element.getAsJsonObject();
                String part = cube.get("part").getAsString();
                if (!cubes.containsKey(part)) {
                    continue;
                }
                // "covered": hidden under a garment worn over it (a breastplate's ridge under a surcoat)
                boolean covered = cube.has("covered") && cube.get("covered").getAsBoolean();
                anyCovered |= covered;
                float[] from = floats(cube.getAsJsonArray("from"));
                float[] dims = floats(cube.getAsJsonArray("size"));
                float[] grow = cube.has("grow") ? floats(cube.getAsJsonArray("grow")) : new float[3];
                float[] uv = floats(cube.getAsJsonArray("uv"));
                boolean mirror = cube.has("mirror") && cube.get("mirror").getAsBoolean();
                CubeDeformation deformation = new CubeDeformation(grow[0], grow[1], grow[2]);
                cubes.get(part).texOffs((int) uv[0], (int) uv[1]).mirror(mirror)
                        .addBox(from[0], from[1], from[2], dims[0], dims[1], dims[2], deformation).mirror(false);
                if (!covered) {
                    open.get(part).texOffs((int) uv[0], (int) uv[1]).mirror(mirror)
                            .addBox(from[0], from[1], from[2], dims[0], dims[1], dims[2], deformation).mirror(false);
                }
            }
            HumanoidModel<HumanoidRenderState> all = build(cubes, texW, texH);
            return Optional.of(new Models(all, anyCovered ? build(open, texW, texH) : all));
        } catch (Exception exception) {
            IgnemAdFerrum.LOGGER.warn("Bad worn extras " + file + ": " + exception);
            return Optional.empty();
        }
    }

    // a model with the boxes on the parts where the body's are, so they move with the pose the body is given
    private static HumanoidModel<HumanoidRenderState> build(Map<String, CubeListBuilder> cubes, int texW, int texH) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", cubes.get("head"), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", cubes.get("body"), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", cubes.get("right_arm"), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", cubes.get("left_arm"), PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("right_leg", cubes.get("right_leg"), PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("left_leg", cubes.get("left_leg"), PartPose.offset(1.9F, 12.0F, 0.0F));
        return new HumanoidModel<>(LayerDefinition.create(mesh, texW, texH).bakeRoot());
    }

    private static float[] floats(JsonArray array) {
        float[] values = new float[array.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = array.get(i).getAsFloat();
        }
        return values;
    }
}
