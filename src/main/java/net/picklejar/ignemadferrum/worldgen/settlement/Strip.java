package net.picklejar.ignemadferrum.worldgen.settlement;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

record Strip(int street, int side, double start, double end, int bed, boolean turned) {
    private static final double NARROWEST = 12.0;
    static final double TAIL = 28.0;

    static List<Strip> between(SettlementType type, List<Street> streets, List<YardPlan> yards, RandomSource random) {
        List<Strip> strips = new ArrayList<>();
        for (int i = 0; i < streets.size(); i++) {
            int street = i;
            List<YardPlan> along = yards.stream().filter(yard -> yard.street() == street)
                    .sorted(Comparator.comparingDouble(YardPlan::start)).toList();
            if (along.isEmpty()) {
                continue;
            }
            double last = Math.min(streets.get(street).length(),
                    along.stream().mapToDouble(YardPlan::end).max().orElse(0.0) + TAIL);
            for (int side = -1; side <= 1; side += 2) {
                double from = 0.0;
                for (YardPlan yard : along) {
                    if (yard.side() == side) {
                        fill(type, strips, street, side, from, yard.start(), random);
                        from = yard.end();
                    }
                }
                fill(type, strips, street, side, from, last, random);
            }
        }
        return List.copyOf(strips);
    }

    private static void fill(SettlementType type, List<Strip> strips, int street, int side, double start, double stop,
                             RandomSource random) {
        int spacing = type.layout().spacing().sample(random);
        double from = start == 0.0 ? 0.0 : start + spacing;
        double to = stop - spacing;
        while (to - from >= NARROWEST) {
            double end = from + type.layout().frontage().sample(random);
            if (to - end - spacing < NARROWEST) {
                end = to;
            }
            strips.add(new Strip(street, side, from, end, random.nextInt(type.gardens().size()), random.nextBoolean()));
            from = end + spacing;
        }
    }

    boolean holds(Street.Spot spot, int depth) {
        return spot.street() == street && spot.side() == side && spot.arc() >= start && spot.arc() < end
                && spot.distance() <= depth;
    }
}
