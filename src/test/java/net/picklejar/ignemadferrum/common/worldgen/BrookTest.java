package net.picklejar.ignemadferrum.common.worldgen;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BrookTest {
    private static final int RIVER = 62;

    private static Brook.Land hill(double slope) {
        return new Brook.Land() {
            @Override
            public int top(int x, int z) {
                return (int) Math.floor(RIVER + Math.max(-4.0, x * slope + Math.sin(z / 7.0) * Math.clamp(x / 20.0, 0.0, 1.5)));
            }

            @Override
            public double shore(int x, int z) {
                return x;
            }
        };
    }

    @Test
    void waterNeverHangsInTheAirAndOnlyRunsDown() {
        int flowing = 0;
        for (double slope : new double[]{0.12, 0.3, 0.6, 1.2}) {
            Brook.Land land = hill(slope);
            for (long seed = 0; seed < 40; seed++) {
                Brook brook = Brook.flow(land, RIVER, seed, 65, (int) seed * 11);
                if (brook == null) {
                    continue;
                }
                flowing++;
                for (var entry : brook.water().entrySet()) {
                    Brook.Water water = entry.getValue();
                    assertTrue(water.from() >= water.level());
                    if (water.level() <= RIVER) {
                        continue;
                    }
                    for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        Brook.Cell near = new Brook.Cell(entry.getKey().x() + side[0], entry.getKey().z() + side[1]);
                        assertTrue(brook.water().containsKey(near) || land.top(near.x(), near.z()) >= water.level(),
                                "water at " + entry + " leaks to " + near);
                    }
                }
            }
        }
        assertTrue(flowing > 80, "only " + flowing + " brooks reached the river");
    }

    @Test
    void steepSlopesGiveWaterfalls() {
        Brook brook = null;
        for (long seed = 0; brook == null && seed < 20; seed++) {
            brook = Brook.flow(hill(1.2), RIVER, seed, 60, 0);
        }
        assertNotNull(brook);
        assertTrue(brook.water().values().stream().anyMatch(water -> water.from() > water.level()));
    }
}
