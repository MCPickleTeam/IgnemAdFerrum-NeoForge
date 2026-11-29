package net.picklejar.ignemadferrum.common.map;

public record MapDescriptor(String map, int blocksPerPixel, int originX, int originZ, SpawnPixel spawn) {
    public MapDescriptor {
        if (map == null || map.isBlank()) {
            throw new IllegalArgumentException("Map path must not be blank");
        }
        if (blocksPerPixel <= 0 || (blocksPerPixel & (blocksPerPixel - 1)) != 0) {
            throw new IllegalArgumentException("blocksPerPixel must be a positive power of 2");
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