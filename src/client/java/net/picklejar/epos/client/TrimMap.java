package net.picklejar.epos.client;

public final class TrimMap {
    private static final Box HEAD = new Box(5.2F, -9.8F, 0.2F, 5.4F, 0, 0, 0, 8, 8, 8);
    private static final Box CHEST = new Box(4.8F, 0, 10.8F, 3.1F, 0, 16, 16, 8, 12, 4);
    private static final Box ARM = new Box(2.5F, -2, 10, 2.5F, -1, 40, 16, 4, 12, 4);
    private static final Box LEG = new Box(2.4F, 0, 12, 2.5F, 0, 0, 16, 4, 12, 4);
    private static final float SPILL = 0.7F;

    private TrimMap() {
    }

    private record Box(float x, float top, float bottom, float z, float middle, int u, int v, int wide, int high, int deep) {
    }

    public static float[] of(float[] at, float[] normal, boolean head) {
        return of(at, normal, head ? "head" : "body");
    }

    public static float[] of(float[] at, float[] normal, String part) {
        Box box = box(part);
        return of(at, normal, part, box.top, box.bottom);
    }

    public static float[] of(float[] at, float[] normal, boolean head, float from, float to) {
        return of(at, normal, head ? "head" : "body", from, to);
    }

    private static Box box(String part) {
        return switch (part) {
            case "head" -> HEAD;
            case "arms" -> ARM;
            case "legs", "feet" -> LEG;
            default -> CHEST;
        };
    }

    public static float[] of(float[] at, float[] normal, String part, float from, float to) {
        Box box = box(part);
        float side = Math.abs(normal[0]);
        float front = Math.abs(normal[2]);
        boolean top = -normal[1] > 0.8F * Math.sqrt(side * side + front * front + normal[1] * normal[1]);
        if (!top && side < 0.01F && front < 0.01F) {
            return null;
        }
        boolean flank = side > front;
        float middle = 0;
        for (int i = 0; i < 4; i++) {
            middle += (at[i * 3 + (flank ? 0 : 2)] - (flank ? box.middle : 0)) / 4;
            if (!flank && Math.abs(at[i * 3] - box.middle) > box.x + SPILL || (flank || top) && Math.abs(at[i * 3 + 2]) > box.z + SPILL) {
                return null;
            }
        }
        if (!top && middle * normal[flank ? 0 : 2] < 0) {
            return null;
        }
        float[] uv = new float[8];
        for (int i = 0; i < 4; i++) {
            float x = part(at[i * 3] - box.middle, -box.x, box.x) * box.wide;
            float y = part(at[i * 3 + 1], from, to) * box.high;
            float z = part(at[i * 3 + 2], -box.z, box.z) * box.deep;
            float u;
            float v = box.v + box.deep + y;
            if (top) {
                u = box.deep + x;
                v = box.v + box.deep - z;
            } else if (flank) {
                u = normal[0] < 0 ? box.deep - z : box.deep + box.wide + z;
            } else {
                u = normal[2] < 0 ? box.deep + x : 2 * box.deep + 2 * box.wide - x;
            }
            uv[i * 2] = (box.u + u) / 64;
            uv[i * 2 + 1] = v / 32;
        }
        return uv;
    }

    private static float part(float value, float from, float to) {
        return Math.clamp((value - from) / (to - from), 0.002F, 0.998F);
    }
}
