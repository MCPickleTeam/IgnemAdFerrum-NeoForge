package net.picklejar.ignemadferrum.worldgen.settlement;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouterTest {
    private static final Router.Land HILLS = land(-1, -1);

    private static Router.Land land(int riverFrom, int riverTo) {
        return new Router.Land() {
            @Override
            public int top(int x, int z) {
                return wet(x, z) ? 55 : 72 + (int) Math.round(5 * Math.sin(x / 40.0) * Math.cos(z / 30.0));
            }

            @Override
            public boolean wet(int x, int z) {
                return x >= riverFrom && x < riverTo;
            }
        };
    }

    private static List<Router.Point> route(Router.Land land, int maxBridge) {
        return Router.route(land, 42L, 0, 0, 400, 130, 8, 1.0, maxBridge, 63);
    }

    @Test
    void walksWithoutGapsFromEndToEnd() {
        List<Router.Point> points = route(HILLS, 0);
        assertNotNull(points);
        assertEquals(0, points.getFirst().x());
        assertEquals(400, points.getLast().x());
        assertEquals(130, points.getLast().z());
        for (int i = 1; i < points.size(); i++) {
            Router.Point a = points.get(i - 1);
            Router.Point b = points.get(i);
            assertTrue(Math.abs(a.x() - b.x()) <= 1 && Math.abs(a.z() - b.z()) <= 1 && Math.abs(a.y() - b.y()) <= 1);
        }
    }

    @Test
    void sameSeedGivesSameRoad() {
        assertEquals(route(HILLS, 0), route(HILLS, 0));
    }

    @Test
    void bridgesNarrowWaterOnly() {
        List<Router.Point> points = route(land(200, 212), 24);
        assertNotNull(points);
        assertTrue(points.stream().filter(point -> point.x() >= 200 && point.x() < 212).allMatch(point -> point.y() >= 63));
        assertNull(route(land(150, 250), 24));
    }

    @Test
    void bridgesRunStraightFromBankToBank() {
        List<Router.Point> deck = route(land(200, 230), 96).stream().filter(point -> point.x() >= 198 && point.x() < 232).toList();
        assertEquals(1, deck.stream().map(Router.Point::z).distinct().count());
    }

    private static Router.Land shaped(IntBinaryOperator height) {
        return new Router.Land() {
            @Override
            public int top(int x, int z) {
                return height.applyAsInt(x, z);
            }

            @Override
            public boolean wet(int x, int z) {
                return false;
            }
        };
    }

    private static int steepest(List<Router.Point> points) {
        int steepest = 0;
        for (int i = 6; i < points.size(); i++) {
            steepest = Math.max(steepest, Math.abs(points.get(i).y() - points.get(i - 6).y()));
        }
        return steepest;
    }

    @Test
    void goesRoundAWallWhenASlopeIsNear() {
        for (int step : new int[]{8, 16, 48}) {
            List<Router.Point> points = Router.route(shaped((x, z) -> {
                double run = Math.clamp((z - 60) / 60.0, 0.0, 1.0) * 120.0 + 6.0;
                return 70 + (int) Math.round(20.0 * Math.clamp((x - 200) / run, 0.0, 1.0));
            }), 42L, 0, 0, 480, 0, step, 1.0, 96, 63);
            assertNotNull(points);
            assertTrue(steepest(points) <= 4, "step " + step + " climbs " + steepest(points));
        }
    }

    @Test
    void crossesAGorgeFromRimToRim() {
        for (int step : new int[]{8, 16, 48}) {
            for (int width : new int[]{6, 20, 60}) {
                List<Router.Point> points = Router.route(shaped((x, z) -> x >= 200 && x < 200 + width ? 66 : 90),
                        42L, 0, 0, 480, 100, step, 1.0, 96, 63);
                assertNotNull(points);
                assertTrue(points.stream().allMatch(point -> point.y() >= 88), "step " + step + " width " + width);
            }
        }
    }

    @Test
    void walksThroughAGentleValley() {
        List<Router.Point> points = Router.route(shaped((x, z) -> 70 + (int) Math.min(20, Math.abs(x - 200) / 4)),
                42L, 0, 0, 400, 0, 16, 1.0, 96, 63);
        assertTrue(points.stream().anyMatch(point -> point.y() <= 72));
    }
}
