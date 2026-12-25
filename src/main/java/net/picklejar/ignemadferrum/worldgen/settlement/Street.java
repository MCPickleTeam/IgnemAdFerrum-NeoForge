package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

record Street(List<Router.Point> points, double[] arc, List<double[]> line, double away) {
    private static final int LOOK = 8;
    private static final double NODE = 6.0;
    private static final double SMOOTH = 14.0;
    private static final double LEAD = 1.0;

    record Spot(int street, int side, double arc, double distance) {
    }

    static Street of(List<Router.Point> points, double away) {
        double[] arc = new double[points.size()];
        for (int i = 1; i < arc.length; i++) {
            arc[i] = arc[i - 1] + Math.hypot(points.get(i).x() - points.get(i - 1).x(),
                    points.get(i).z() - points.get(i - 1).z());
        }
        return new Street(List.copyOf(points), arc, line(points, arc), away);
    }

    static Street none(double away) {
        return new Street(List.of(), new double[0], List.of(), away);
    }

    private static List<double[]> line(List<Router.Point> points, double[] arc) {
        if (points.isEmpty()) {
            return List.of();
        }
        double length = arc[arc.length - 1];
        int parts = Math.max(1, Mth.ceil(length / NODE));
        List<double[]> line = new ArrayList<>();
        for (int part = 0; part <= parts; part++) {
            double at = length * part / parts;
            double window = Math.min(SMOOTH, Math.min(at, length - at)) + 0.01;
            double x = 0.0;
            double z = 0.0;
            double sum = 0.0;
            for (int i = 0; i < arc.length; i++) {
                double weight = window + 1.0 - Math.abs(arc[i] - at);
                if (weight > 0.0) {
                    x += points.get(i).x() * weight;
                    z += points.get(i).z() * weight;
                    sum += weight;
                }
            }
            line.add(new double[]{x / sum, z / sum, at});
        }
        return List.copyOf(line);
    }

    static Spot nearest(List<Street> streets, double x, double z, double reach) {
        Spot best = null;
        for (int i = 0; i < streets.size(); i++) {
            Spot spot = streets.get(i).project(i, x, z, best == null ? reach : Math.max(0.0, best.distance() - LEAD));
            best = spot == null ? best : spot;
        }
        return best;
    }

    Spot project(int street, double x, double z, double reach) {
        double best = reach * reach;
        double at = -1.0;
        int side = 0;
        for (int i = 1; i < line.size(); i++) {
            double[] a = line.get(i - 1);
            double[] b = line.get(i);
            double lead = Math.hypot(x - b[0], z - b[1]) - Math.sqrt(best) - NODE;
            if (lead > NODE) {
                i += (int) (lead / NODE) - 1;
                continue;
            }
            double dx = b[0] - a[0];
            double dz = b[1] - a[1];
            double t = Math.clamp(((x - a[0]) * dx + (z - a[1]) * dz) / Math.max(1.0E-6, dx * dx + dz * dz), 0.0, 1.0);
            double d = Mth.square(a[0] + dx * t - x) + Mth.square(a[1] + dz * t - z);
            if (d < best) {
                best = d;
                at = Mth.lerp(t, a[2], b[2]);
                side = dx * (z - a[1]) - dz * (x - a[0]) > 0.0 ? 1 : -1;
            }
        }
        return at < 0.0 ? null : new Spot(street, side, at, Math.sqrt(best));
    }

    static boolean paved(List<Street> streets, int x, int z, double reach) {
        for (Street street : streets) {
            for (Router.Point point : street.points()) {
                if (Mth.square(point.x() - x) + Mth.square(point.z() - z) < reach * reach) {
                    return true;
                }
            }
        }
        return false;
    }

    double length() {
        return arc.length == 0 ? 0.0 : arc[arc.length - 1];
    }

    Street cut(double least) {
        return least <= 0.0 || points.isEmpty() ? none(away) : of(points.subList(0, at(least) + 1), away);
    }

    int at(double along) {
        int index = 0;
        while (index + 1 < arc.length && arc[index] < along) {
            index++;
        }
        return index;
    }

    double[] heading(int at) {
        Router.Point back = points.get(Math.max(0, at - LOOK));
        Router.Point ahead = points.get(Math.min(points.size() - 1, at + LOOK));
        double length = Math.max(1.0E-6, Math.hypot(ahead.x() - back.x(), ahead.z() - back.z()));
        return new double[]{(ahead.x() - back.x()) / length, (ahead.z() - back.z()) / length};
    }
}
