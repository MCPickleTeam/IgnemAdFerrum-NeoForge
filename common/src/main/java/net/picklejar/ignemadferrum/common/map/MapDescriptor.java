package net.picklejar.ignemadferrum.common.map;

import java.util.List;
import java.util.Optional;

public record MapDescriptor(String map, int blocksPerPixel, int originX, int originZ, SpawnPixel spawn,
                            Optional<Rivers> rivers, int size) {
    public MapDescriptor {
        if (map == null || map.isBlank()) {
            throw new IllegalArgumentException("Map path must not be blank");
        }
        if (blocksPerPixel < 4 || size < 1) {
            throw new IllegalArgumentException("blocksPerPixel must be at least 4 and size at least 1");
        }
    }

    public MapDescriptor enlarged(int times) {
        return new MapDescriptor(map, blocksPerPixel * times, originX * times, originZ * times, spawn,
                rivers.map(style -> style.enlarged(times)), size * times);
    }

    public record Rivers(int color, int level, double narrowest, double widening, double depth, double deepening, double valley, double winding,
                         List<String> bed, List<String> bank, List<String> marsh, List<String> cliff) {
        private static final double DEEPEST = 28.0;

        public Rivers {
            bed = List.copyOf(bed);
            bank = List.copyOf(bank);
            marsh = List.copyOf(marsh);
            if (narrowest <= 0.0 || widening < 0.0 || depth <= 0.0 || deepening < 0.0 || valley <= 0.0 || winding < 0.0) {
                throw new IllegalArgumentException("River sizes must be positive");
            }
        }

        Rivers enlarged(int times) {
            double deeper = Math.sqrt(times);
            return new Rivers(color, level, narrowest * times, widening * times, depth * deeper, deepening * deeper,
                    valley * deeper, winding * times, bed, bank, marsh, cliff);
        }

        public boolean drawn(int pixel) {
            return (pixel & 0xFFFFFF) == color;
        }

        public double width(double breadth) {
            return narrowest + widening * (breadth - 1.0);
        }

        public double depth(double breadth) {
            return Math.min(Math.min(DEEPEST, 1.5 + width(breadth) * 0.16), depth + deepening * Math.max(0.0, breadth - 1.0));
        }

        public double breadth(double width) {
            return widening == 0.0 ? 1.0 : 1.0 + (width - narrowest) / widening;
        }
    }

    public record SpawnPixel(int x, int z) {
        public SpawnPixel {
            if (x < 0 || z < 0) {
                throw new IllegalArgumentException("Spawn pixel coordinates must be non-negative");
            }
        }
    }
}