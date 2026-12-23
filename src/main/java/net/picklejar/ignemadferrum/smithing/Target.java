package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class Target {
    public static final int MOST_POINTS = 8;

    public record Point(float x, float z) {
    }

    public record Spec(int points, float radius, float slack) {
        public static final Spec DEFAULT = new Spec(1, 0.05F, 0.15F);

        public static Spec read(JsonObject json) {
            return json == null ? DEFAULT : new Spec(
                    json.has("points") ? Math.clamp(json.get("points").getAsInt(), 1, MOST_POINTS) : DEFAULT.points,
                    json.has("radius") ? Math.max(0.01F, json.get("radius").getAsFloat()) : DEFAULT.radius,
                    json.has("slack") ? Math.max(0.01F, json.get("slack").getAsFloat()) : DEFAULT.slack);
        }
    }

    private static final Point CENTRE = new Point(0, 0);
    private final List<Point> points = new ArrayList<>();
    private Spec spec = Spec.DEFAULT;

    public Spec spec() {
        return spec;
    }

    public Point current() {
        return points.isEmpty() ? CENTRE : points.getFirst();
    }

    public List<Point> later() {
        return points.size() < 2 ? List.of() : List.copyOf(points.subList(1, points.size()));
    }

    public void roll(Spec spec, Supplier<Point> pick) {
        this.spec = spec;
        points.clear();
        for (int i = 0; i < spec.points(); i++) {
            points.add(pick.get());
        }
    }

    public void clear() {
        points.clear();
    }

    public boolean empty() {
        return points.isEmpty();
    }

    public int left() {
        return points.size();
    }

    public boolean next() {
        if (points.size() < 2) {
            return false;
        }
        points.removeFirst();
        return true;
    }

    public void seen(Point point) {
        if (points.isEmpty()) {
            points.add(point);
        } else {
            points.set(0, point);
        }
    }

    public float accuracy(double x, double z) {
        double distance = Math.hypot(x - current().x(), z - current().z());
        return (float) Math.clamp(1 - (distance - spec.radius() * 0.5) / spec.slack(), 0, 1);
    }

    void load(ValueInput input) {
        points.clear();
        List<Float> flat = input.read("Target", Codec.FLOAT.listOf()).orElse(List.of());
        for (int i = 0; i + 1 < flat.size() && points.size() < MOST_POINTS; i += 2) {
            points.add(new Point(flat.get(i), flat.get(i + 1)));
        }
        spec = new Spec(Math.clamp(input.getIntOr("TargetPoints", Spec.DEFAULT.points()), 1, MOST_POINTS),
                input.getFloatOr("TargetRadius", Spec.DEFAULT.radius()), input.getFloatOr("TargetSlack", Spec.DEFAULT.slack()));
    }

    void save(ValueOutput output) {
        List<Float> flat = new ArrayList<>();
        for (Point point : points) {
            flat.add(point.x());
            flat.add(point.z());
        }
        output.store("Target", Codec.FLOAT.listOf(), flat);
        output.putInt("TargetPoints", spec.points());
        output.putFloat("TargetRadius", spec.radius());
        output.putFloat("TargetSlack", spec.slack());
    }
}
