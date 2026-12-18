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

public final class WornExtras {
    private static final String[] PARTS = {"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
    private static final Map<String, Optional<Models>> MODELS = new HashMap<>();

    public record Models(HumanoidModel<HumanoidRenderState> all, HumanoidModel<HumanoidRenderState> uncovered) {
        public HumanoidModel<HumanoidRenderState> under(boolean covered) {
            return covered ? uncovered : all;
        }
    }

    private WornExtras() {
    }

    public static void clear() {
        MODELS.clear();
    }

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
