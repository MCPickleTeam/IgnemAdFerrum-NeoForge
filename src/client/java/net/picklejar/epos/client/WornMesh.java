package net.picklejar.epos.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.catalog.items.MetalCatalog;

final class WornMesh {
    private static final Map<String, Optional<WornMesh>> MESHES = new HashMap<>();

    private record Quad(List<String> when, boolean own, float[] at, float[] uv, float[] normal, float[] trim) {
        String metal(Map<String, String> metals) {
            for (String one : own ? List.<String>of() : when) {
                if (metals.containsKey(one)) {
                    return metals.get(one);
                }
            }
            return null;
        }

        boolean shows(Set<String> looks) {
            for (String one : when) {
                if (one.startsWith("!") == looks.contains(one.startsWith("!") ? one.substring(1) : one)) {
                    return false;
                }
            }
            return true;
        }
    }

    private static final float UNDER_X = 4.52F / 16;
    private static final float UNDER_Z = 2.52F / 16;

    private final List<Quad> quads;

    private WornMesh(List<Quad> quads) {
        this.quads = quads;
    }

    static void clear() {
        MESHES.clear();
    }

    static Optional<WornMesh> of(String itemId) {
        return MESHES.computeIfAbsent(itemId, WornMesh::read);
    }

    private static Optional<WornMesh> read(String itemId) {
        MetalCatalog metal = MetalCatalog.ofItem(itemId);
        String path = Identifier.parse(itemId).getPath();
        String piece = metal == null ? path : path.substring(metal.id.length() + 1);
        Identifier file = Identifier.fromNamespaceAndPath(Epos.MODID, "worn_mesh/" + piece + ".json");
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return Optional.empty();
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            float[] size = floats(json.getAsJsonArray("texture_size"), 2);
            String part = json.has("trim") ? json.get("trim").getAsString() : "";
            boolean limb = part.equals("arms") || part.equals("legs") || part.equals("feet");
            float[] span = json.has("trim_span") ? floats(json.getAsJsonArray("trim_span"), 2) : null;
            List<Quad> quads = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray("quads")) {
                JsonObject quad = element.getAsJsonObject();
                float[] at = floats(quad.getAsJsonArray("at"), 12);
                float[] uv = floats(quad.getAsJsonArray("uv"), 8);
                float[] normal = floats(quad.getAsJsonArray("normal"), 3);
                float[] heights = quad.has("trim_span") ? floats(quad.getAsJsonArray("trim_span"), 2) : span;
                float[] right = limb ? mirrored(at) : at;
                float[] out = limb ? mirrored(normal) : normal;
                float[] trim = quad.has("plain") || part.isEmpty() ? null
                        : heights == null ? TrimMap.of(right, out, part) : TrimMap.of(right, out, part, heights[0], heights[1]);
                for (int i = 0; i < at.length; i++) {
                    at[i] /= 16.0F;
                }
                for (int i = 0; i < uv.length; i++) {
                    uv[i] /= size[i % 2];
                }
                quads.add(new Quad(quad.has("when") ? List.of(quad.get("when").getAsString().split(",")) : List.of(),
                        quad.has("own"), at, uv, normal, trim));
            }
            return Optional.of(new WornMesh(List.copyOf(quads)));
        } catch (Exception exception) {
            Epos.LOGGER.warn("Bad worn mesh " + file + ": " + exception);
            return Optional.empty();
        }
    }

    private static float[] mirrored(float[] points) {
        float[] other = points.clone();
        for (int i = 0; i < other.length; i += 3) {
            other[i] = -other[i];
        }
        return other;
    }

    private static float[] floats(JsonArray array, int count) {
        if (array.size() != count) {
            throw new IllegalArgumentException(count + " numbers expected, found " + array.size());
        }
        float[] values = new float[count];
        for (int i = 0; i < count; i++) {
            values[i] = array.get(i).getAsFloat();
        }
        return values;
    }

    void draw(PoseStack.Pose pose, VertexConsumer buffer, Set<String> looks, Map<String, String> metals, String metal, boolean covered, boolean mirror, int color, int light) {
        for (Quad quad : quads) {
            if (quad.shows(looks) && Objects.equals(quad.metal(metals), metal)) {
                draw(pose, buffer, quad, quad.uv(), covered, mirror, color, light);
            }
        }
    }

    void drawTrim(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, Set<String> looks, boolean covered, boolean mirror, int color, int light) {
        for (Quad quad : quads) {
            if (quad.trim() != null && quad.shows(looks)) {
                float[] uv = new float[8];
                for (int i = 0; i < 8; i += 2) {
                    uv[i] = sprite.getU(quad.trim()[i]);
                    uv[i + 1] = sprite.getV(quad.trim()[i + 1]);
                }
                draw(pose, buffer, quad, uv, covered, mirror, color, light);
            }
        }
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, Quad quad, float[] uv, boolean covered, boolean mirror, int color, int light) {
        int side = mirror ? -1 : 1;
        for (int corner = 0; corner < 4; corner++) {
            int i = mirror ? 3 - corner : corner;
            float x = side * quad.at()[i * 3];
            float z = quad.at()[i * 3 + 2];
            if (covered) {
                x = Math.clamp(x, -UNDER_X, UNDER_X);
                z = Math.clamp(z, -UNDER_Z, UNDER_Z);
            }
            buffer.addVertex(pose, x, quad.at()[i * 3 + 1], z)
                    .setColor(color)
                    .setUv(uv[i * 2], uv[i * 2 + 1])
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(pose, side * quad.normal()[0], quad.normal()[1], quad.normal()[2]);
        }
    }
}
