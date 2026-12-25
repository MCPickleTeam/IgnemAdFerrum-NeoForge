package net.picklejar.ignemadferrum.worldgen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.picklejar.ignemadferrum.common.map.MapDescriptor;
import net.picklejar.ignemadferrum.common.map.MapProjection;
import net.picklejar.ignemadferrum.common.map.MapZoom;
import net.picklejar.ignemadferrum.common.map.RiverNetwork;
import net.picklejar.ignemadferrum.common.map.Tributaries;
import net.picklejar.ignemadferrum.common.worldgen.ParamField;
import net.picklejar.ignemadferrum.common.worldgen.RegionCells;

public final class TerrumbraMapData {
    private static final Identifier DESCRIPTOR_ID = Identifier.fromNamespaceAndPath("iaf", "maps/terral_map");
    private static final Identifier BIOME_INDEX_ID = Identifier.fromNamespaceAndPath("iaf", "maps/terrumbra_biome_index");
    private static final int ZOOM_CACHE_LIMIT = 65_536;
    private static final int TERRAIN_PROFILE_CACHE_LIMIT = 65_536;
    private static final double VARIANT_LARGE_SCALE_BLOCKS = 512.0;
    private static final double VARIANT_SMALL_SCALE_BLOCKS = 160.0;
    public static final double NO_RIVER = 1024.0;
    private static final double RIVER_REACH_BLOCKS = 512.0;
    private static final double RIVER_BANK_BLOCKS = 96.0;
    private static final double BEACH = 6.0;
    private static final int RIVER_STRETCH = 80;
    private static final double SHELF_DEPTH = 1.4;
    private static final double EDGE_DEPTH = 0.7;
    private static final double MARSH_FROM = 0.72;
    private static final double MARSH_WIDTH = 28.0;
    private static final double FLOODPLAIN = 44.0;
    private static final int MARSH_LENGTH = 200;
    private static final int MARSH_STRETCH = 5;
    private static final int CLIFF_ROCK = 7;
    private static final double CLIFF_RISE = 2.3;
    private static final double CLIFF_FACE = 40.0;
    private static final double VALLEY_RISE = 10.0;
    private static final double STREAM_VALLEY = 0.4;
    private static final double STREAM_HIGHEST = 110.0;
    private static final int RIVER_BEND = 320;
    private static final int RIVER_RIPPLE = 64;
    private static final long RIVER_SALT = 0x2545F4914F6CDD1DL;
    private static final long VARIANT_LARGE_SALT = 0x3C6EF372FE94F82BL;
    private static final long VARIANT_SMALL_SALT = 0xA54FF53A5F1D36F1L;

    private final MapDescriptor descriptor;
    private final MapProjection projection;
    private final RiverNetwork rivers;
    private final RiverNetwork streams;
    private final List<Identifier> riverBed;
    private final List<Identifier> riverBank;
    private final List<Identifier> riverMarsh;
    private final List<Identifier> riverCliff;
    private final int width;
    private final int height;
    private final byte[] pixelPalette;
    private final int[] colors;
    private final int[] waterDistance;
    private static final long SHORE_SALT = 0x6C44198C4A475817L;
    private final Map<Integer, String> colorNames;
    private final Map<Integer, BiomePack> biomePacks;
    private final Map<Identifier, TerrainProfile> biomeTerrainProfiles;
    private final SurfaceMaterialProfile defaultSurfaceMaterials;
    private final Map<Identifier, SurfaceMaterialProfile> biomeSurfaceMaterials;
    private final TerrainDefaults terrainDefaults;
    private final int maxTransitionRadiusBlocks;
    private final Map<Identifier, VariantSet> variantSets;
    private final SlotCache<ParamField.Sample> terrainProfileCache = new SlotCache<>(TERRAIN_PROFILE_CACHE_LIMIT);
    private final SlotCache<ParamField.Sample> latticeProfileCache = new SlotCache<>(TERRAIN_PROFILE_CACHE_LIMIT);
    private final SlotCache<Channel> riverCache = new SlotCache<>(TERRAIN_PROFILE_CACHE_LIMIT);
    private final SlotCache<Integer> zoomCache = new SlotCache<>(ZOOM_CACHE_LIMIT);

    private TerrumbraMapData(MapDescriptor descriptor, RiverNetwork rivers, RiverNetwork streams, int width, int height, byte[] pixelPalette,
                             int[] colors, Map<Integer, String> colorNames,
                             Map<Integer, BiomePack> biomePacks, Map<Identifier, TerrainProfile> biomeTerrainProfiles,
                             TerrainDefaults terrainDefaults, SurfaceMaterialProfile defaultSurfaceMaterials,
                             Map<Identifier, SurfaceMaterialProfile> biomeSurfaceMaterials,
                             Map<String, VariantSpec> variantSpecs, Map<Identifier, VariantSet> variantSets) {
        this.variantSets = Map.copyOf(variantSets);
        this.descriptor = descriptor;
        this.projection = new MapProjection(descriptor.blocksPerPixel(), descriptor.originX(), descriptor.originZ(), width, height);
        this.rivers = rivers;
        this.streams = streams;
        this.riverBed = descriptor.rivers().map(style -> style.bed().stream().map(Identifier::parse).toList()).orElse(List.of());
        this.riverMarsh = descriptor.rivers().map(style -> style.marsh().stream().map(Identifier::parse).toList()).orElse(List.of());
        this.riverCliff = descriptor.rivers().map(style -> style.cliff().stream().map(Identifier::parse).toList()).orElse(List.of());
        this.riverBank = descriptor.rivers().map(style -> style.bank().stream().map(Identifier::parse).toList()).orElse(List.of());
        this.width = width;
        this.height = height;
        this.pixelPalette = pixelPalette;
        this.colors = colors;
        this.waterDistance = waterDistanceField(width, height, pixelPalette, colors, biomePacks);
        this.colorNames = Map.copyOf(colorNames);
        this.biomePacks = Map.copyOf(biomePacks);
        this.biomeTerrainProfiles = Map.copyOf(biomeTerrainProfiles);
        this.defaultSurfaceMaterials = defaultSurfaceMaterials;
        this.biomeSurfaceMaterials = Map.copyOf(biomeSurfaceMaterials);
        this.terrainDefaults = terrainDefaults;
        this.maxTransitionRadiusBlocks = Math.max(terrainDefaults.transition().maxRadiusBlocks(),
                biomeTerrainProfiles.values().stream().mapToInt(profile -> profile.transition().maxRadiusBlocks())
                        .max().orElse(0));
    }

    public static TerrumbraMapData load(ResourceManager manager, MapDescriptor descriptor, long seed) throws IOException {
        JsonObject root = readJson(manager, DESCRIPTOR_ID);
        JsonObject colorNamesJson = root.getAsJsonObject("color_names");
        if (colorNamesJson == null || colorNamesJson.isEmpty()) {
            throw new IOException("Terrumbra map descriptor has no color_names");
        }

        Map<Integer, String> colorNames = new LinkedHashMap<>();
        Map<Integer, Integer> colorIndexes = new LinkedHashMap<>();
        int[] colors = new int[colorNamesJson.size()];
        int colorIndex = 0;
        for (Map.Entry<String, JsonElement> entry : colorNamesJson.entrySet()) {
            int rgb = parseColor(entry.getKey());
            if (colorIndexes.put(rgb, colorIndex) != null) {
                throw new IOException("Duplicate Terrumbra map color: " + entry.getKey());
            }
            colors[colorIndex++] = rgb;
            colorNames.put(rgb, entry.getValue().getAsString());
        }

        TerrainDefaults defaults = readTerrainDefaults(root);
        JsonObject biomeIndex = readJson(manager, BIOME_INDEX_ID);
        Map<Integer, BiomePack> biomePacks = readBiomePacks(biomeIndex, colorNames, defaults);
        Map<Identifier, TerrainProfile> biomeTerrainProfiles = readBiomeTerrainProfiles(biomeIndex, defaults, biomePacks);
        SurfaceMaterials surfaceMaterials = readSurfaceMaterials(biomeIndex, biomePacks);
        Map<String, VariantSpec> variantSpecs = readVariantSpecs(biomeIndex);
        Map<Identifier, VariantSet> variantSets = readVariantSets(biomeIndex, variantSpecs);
        Identifier mapId = Identifier.tryParse(descriptor.map());
        if (mapId == null) {
            throw new IOException("Invalid Terrumbra map image identifier: " + descriptor.map());
        }
        var imageResource = manager.getResource(mapId)
                .orElseThrow(() -> new IOException("Terrumbra map image not found: " + mapId));
        BufferedImage image;
        try (InputStream input = imageResource.open()) {
            image = ImageIO.read(input);
        }
        if (image == null) {
            throw new IOException("Unable to decode Terrumbra map image: " + mapId);
        }
        if (image.getWidth() <= 0 || image.getHeight() <= 0) {
            throw new IOException("Terrumbra map image has invalid dimensions: " + mapId);
        }

        int width = image.getWidth();
        int height = image.getHeight();
        byte[] palette = new byte[Math.multiplyExact(width, height)];
        int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
        boolean[] river = new boolean[palette.length];
        if (descriptor.rivers().isPresent()) {
            for (int i = 0; i < pixels.length; i++) {
                river[i] = descriptor.rivers().get().drawn(pixels[i]);
            }
            pixels = RiverNetwork.fill(pixels, width, height, descriptor.rivers().get()::drawn);
        }
        boolean[] water = new boolean[palette.length];
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                int rgb = pixels[z * width + x] & 0xFFFFFF;
                Integer index = colorIndexes.get(rgb);
                if (index == null) {
                    throw new IOException("Unmapped Terrumbra map color " + formatColor(rgb)
                            + " at pixel (" + x + ", " + z + ")");
                }
                palette[z * width + x] = index.byteValue();
                BiomePack pack = biomePacks.get(rgb);
                water[z * width + x] = pack != null && pack.terrain() == Terrain.WATER;
            }
        }

        RiverNetwork rivers = RiverNetwork.trace(river, water, width, height,
                RIVER_REACH_BLOCKS * descriptor.size() / descriptor.blocksPerPixel());
        RiverNetwork streams = Tributaries.grow(rivers, descriptor, width, seed ^ RIVER_SALT, (x, z) -> {
            if (x < 0 || z < 0 || x >= width || z >= height) {
                return false;
            }
            BiomePack pack = biomePacks.get(colors[Byte.toUnsignedInt(palette[z * width + x])]);
            return pack != null && pack.terrain() == Terrain.LAND && pack.baseHeight() <= STREAM_HIGHEST;
        });
        return new TerrumbraMapData(descriptor, rivers, streams, width, height, palette, colors, colorNames, biomePacks,
                biomeTerrainProfiles, defaults, surfaceMaterials.defaults(), surfaceMaterials.biomeOverrides(),
                variantSpecs, variantSets);
    }

    public int sampleBiomeColor(int quartX, int quartZ, long seed) {
        long key = packXZ(quartX, quartZ);
        Integer cached = zoomCache.get(key, seed);
        if (cached != null) {
            return cached;
        }

        int side = riverSide(quartX * 4 + 2, quartZ * 4 + 2, seed);
        if (side >= 0) {
            int bank = colors[side];
            zoomCache.put(key, seed, bank);
            return bank;
        }

        int localQuartX = Math.floorDiv(quartX * 4 - descriptor.originX(), 4);
        int localQuartZ = Math.floorDiv(quartZ * 4 - descriptor.originZ(), 4);
        int index = MapZoom.sample(this::paletteIndexAtClampedPixel, localQuartX, localQuartZ,
                descriptor.blocksPerPixel(), seed);
        int rgb = colors[index];
        zoomCache.put(key, seed, rgb);
        return rgb;
    }

    private RiverNetwork.Near river(RiverNetwork network, int blockX, int blockZ, long seed) {
        if (descriptor.rivers().isEmpty()) {
            return null;
        }
        double winding = descriptor.rivers().get().winding();
        int bend = RIVER_BEND * descriptor.size();
        double scale = descriptor.blocksPerPixel();
        if (!network.around((blockX - descriptor.originX()) / scale, (blockZ - descriptor.originZ()) / scale)) {
            return null;
        }
        double x = blockX + sway(seed ^ RIVER_SALT, blockX, blockZ, bend) * winding
                + sway(seed ^ RIVER_SALT * 3, blockX, blockZ, RIVER_RIPPLE) * winding * 0.25;
        double z = blockZ + sway(seed ^ RIVER_SALT * 5, blockX, blockZ, bend) * winding
                + sway(seed ^ RIVER_SALT * 7, blockX, blockZ, RIVER_RIPPLE) * winding * 0.25;
        return network.nearest((x - descriptor.originX()) / scale, (z - descriptor.originZ()) / scale);
    }

    private static double sway(long seed, int blockX, int blockZ, int scale) {
        return SpatialBiomeVariantSelector.sample(seed, blockX, blockZ, scale) * 2.0 - 1.0;
    }

    private int riverSide(int blockX, int blockZ, long seed) {
        RiverNetwork.Near near = river(rivers, blockX, blockZ, seed);
        if (near == null || near.distance() * descriptor.blocksPerPixel()
                > descriptor.rivers().orElseThrow().width(near.breadth()) * 0.5 + RIVER_BANK_BLOCKS || near.distance() < 1.0E-6) {
            return -1;
        }
        double out = (near.breadth() * 0.5 + 1.0) / near.distance();
        return paletteIndexAtClampedPixel((int) Math.floor(near.x() + near.awayX() * out),
                (int) Math.floor(near.z() + near.awayZ() * out));
    }

    public double riverCeilingAt(int blockX, int blockZ, long seed) {
        return channelAt(blockX, blockZ, seed).ceiling();
    }

    public double riverShoreAt(int blockX, int blockZ, long seed) {
        return channelAt(blockX, blockZ, seed).shore();
    }

    public double riverStretchAt(int blockX, int blockZ, int kind, long seed) {
        return SpatialBiomeVariantSelector.sample(seed ^ RIVER_SALT * (19 + 2L * kind), blockX, blockZ, kind == MARSH_STRETCH ? MARSH_LENGTH : RIVER_STRETCH);
    }

    public Identifier riverGroundAt(int blockX, int blockZ, long seed) {
        Channel channel = channelAt(blockX, blockZ, seed);
        double shore = channel.shore();
        if (shore > FLOODPLAIN) {
            return null;
        }
        double marsh = marsh(blockX, blockZ, seed);
        double grain = SpatialBiomeVariantSelector.sample(seed ^ RIVER_SALT * 13, blockX, blockZ, 1) - 0.5;
        if (marsh > 0.5 && shore > -MARSH_WIDTH && !riverMarsh.isEmpty()) {
            double dry = channel.ceiling() - descriptor.rivers().orElseThrow().level() + 0.5;
            return dry > grain * 0.8 ? null : pick(riverMarsh, blockX, blockZ, seed, grain);
        }
        if (shore > BEACH) {
            return null;
        }
        if (shore > 0.0 && cliff(blockX, blockZ, seed) > 0.3) {
            return null;
        }
        if (shore > 0.0 && shore > (riverStretchAt(blockX, blockZ, 0, seed) - 0.5) * BEACH * 2.0 + grain * 3.0) {
            return null;
        }
        List<Identifier> ground = shore > 0.0 ? riverBank : riverBed;
        if (ground.isEmpty()) {
            return null;
        }
        return pick(ground, blockX, blockZ, seed, grain);
    }

    private static Identifier pick(List<Identifier> ground, int blockX, int blockZ, long seed, double grain) {
        double value = SpatialBiomeVariantSelector.sample(seed ^ RIVER_SALT * 17, blockX, blockZ, RIVER_RIPPLE) + grain * 0.2;
        return ground.get(Math.clamp((int) (value * ground.size()), 0, ground.size() - 1));
    }

    public Identifier riverCliffAt(int blockX, int blockZ, long seed) {
        double shore = riverShoreAt(blockX, blockZ, seed);
        if (riverCliff.isEmpty() || shore <= 0.0 || shore >= CLIFF_FACE || cliff(blockX, blockZ, seed) <= 0.05) {
            return null;
        }
        return riverCliff.get(Math.clamp((int) (riverStretchAt(blockX, blockZ, CLIFF_ROCK, seed) * riverCliff.size()),
                0, riverCliff.size() - 1));
    }

    private double cliff(int blockX, int blockZ, long seed) {
        return Math.clamp((riverStretchAt(blockX, blockZ, 3, seed) - 0.56) / 0.24, 0.0, 1.0) * (1.0 - marsh(blockX, blockZ, seed));
    }

    private double marsh(int blockX, int blockZ, long seed) {
        return Math.clamp((riverStretchAt(blockX, blockZ, MARSH_STRETCH, seed) - MARSH_FROM) / 0.08, 0.0, 1.0);
    }

    private Channel channelAt(int blockX, int blockZ, long seed) {
        long key = packXZ(blockX, blockZ);
        Channel cached = riverCache.get(key, seed);
        if (cached == null) {
            cached = channel(rivers, blockX, blockZ, seed).with(channel(streams, blockX, blockZ, seed));
            riverCache.put(key, seed, cached);
        }
        return cached;
    }

    private Channel channel(RiverNetwork network, int blockX, int blockZ, long seed) {
        RiverNetwork.Near near = river(network, blockX, blockZ, seed);
        if (near == null) {
            return Channel.NONE;
        }
        MapDescriptor.Rivers style = descriptor.rivers().orElseThrow();
        double uneven = sway(seed ^ RIVER_SALT * 11, blockX, blockZ, RIVER_BEND);
        double half = style.width(near.breadth()) * 0.5 * (1.0 + uneven * 0.2);
        double calm = Math.clamp(half / 16.0, 0.2, 1.0);
        double distance = near.distance() * descriptor.blocksPerPixel()
                + calm * (sway(seed ^ RIVER_SALT * 29, blockX, blockZ, 12) * 2.5 + sway(seed ^ RIVER_SALT * 31, blockX, blockZ, 36) * 4.0);
        double shoal = riverStretchAt(blockX, blockZ, 0, seed);
        double marsh = marsh(blockX, blockZ, seed);
        double wetland = marsh <= 0.0 ? 0.0 : style.level() - 0.7 + Math.clamp((distance - half) * 0.03, -1.1, 1.0)
                + sway(seed ^ RIVER_SALT * 41, blockX, blockZ, 14) * 1.3 + sway(seed ^ RIVER_SALT * 43, blockX, blockZ, 5) * 0.5;
        if (distance < half) {
            double shelf = Math.min(half * 0.5, 3.0 + shoal * 9.0);
            shelf += marsh * Math.max(0.0, Math.min(half * 0.7, MARSH_WIDTH) - shelf);
            double inward = half - distance;
            if (inward < shelf) {
                double edge = style.level() - 0.5 - EDGE_DEPTH - (SHELF_DEPTH - EDGE_DEPTH) * inward / shelf;
                return new Channel(edge + (wetland - edge) * marsh * Math.clamp((shelf - inward) / 6.0, 0.0, 1.0), -inward);
            }
            double part = distance / (half - shelf);
            return new Channel(style.level() - 0.5 - SHELF_DEPTH - (style.depth(near.breadth()) - SHELF_DEPTH) * (1.0 - part * part), -inward);
        }
        double shore = distance - half;
        double plain = FLOODPLAIN * marsh * calm;
        double rise = Math.max(0.0, shore - plain * 0.7);
        double bank = rise / (style.valley() * (1.0 + uneven * 0.4) * Math.max(STREAM_VALLEY, Math.min(1.0, near.breadth())));
        double cut = Math.min(shore, 3.0) * 0.6 * (1.0 - shoal) * (1.0 - marsh);
        double ledge = sway(seed ^ RIVER_SALT * 37, blockX, blockZ, 6) * 2.4;
        double cliff = Math.max(0.0, shore + Math.min(shore, 1.0) * ledge) * CLIFF_RISE * cliff(blockX, blockZ, seed);
        double ground = style.level() - 0.5 + rise * 0.15 + Math.max(cut, cliff) + bank * bank * VALLEY_RISE;
        double soaked = plain <= 0.0 ? 0.0 : marsh * Math.clamp((plain - shore) / (plain * 0.3), 0.0, 1.0);
        return new Channel(ground + (wetland - ground) * soaked, shore);
    }

    public BiomeVariant chooseVariant(int rgb, int quartX, int quartZ, long seed) {
        int blockX = quartX * 4;
        int blockZ = quartZ * 4;
        int pixelX = clamp(projection.blockToPixelX(blockX), width);
        int pixelZ = clamp(projection.blockToPixelZ(blockZ), height);
        return chooseVariantAt(rgb, pixelX, pixelZ, blockX, blockZ, seed);
    }

    private BiomeVariant chooseVariantAt(int rgb, int pixelX, int pixelZ, int blockX, int blockZ, long seed) {
        BiomePack pack = requireBiomePack(rgb, pixelX, pixelZ);
        if (pack.shoreBiome() != null && pack.terrain() == Terrain.LAND) {
            double wobble = (SpatialBiomeVariantSelector.sample(seed ^ SHORE_SALT, blockX, blockZ, 96) - 0.5)
                    * 0.5 * pack.shoreDistanceBlocks();
            if (waterDistanceBlocks(blockX, blockZ) < pack.shoreDistanceBlocks() + wobble) {
                return new BiomeVariant(pack.shoreBiome(), 1);
            }
        }
        BiomeVariant best = null;
        double bestKey = Double.NEGATIVE_INFINITY;
        for (BiomeVariant variant : pack.variants()) {
            long salt = Integer.toUnsignedLong(variant.biome().hashCode()) * 0x9E3779B97F4A7C15L;
            double field = SpatialBiomeVariantSelector.sample(seed ^ salt, blockX, blockZ,
                    pack.variantSelectionScaleBlocks());
            double key = Math.log(Math.max(field, 1.0E-12)) / variant.weight();
            if (key > bestKey) {
                bestKey = key;
                best = variant;
            }
        }
        if (best == null) {
            throw new IllegalStateException("Unable to select a Terrumbra biome variant for " + formatColor(rgb));
        }
        return best;
    }

    public VariantSpec variantAt(int blockX, int blockZ, long seed) {
        int quartX = Math.floorDiv(blockX, 4);
        int quartZ = Math.floorDiv(blockZ, 4);
        int rgb = sampleBiomeColor(quartX, quartZ, seed);
        return variantFor(chooseVariant(rgb, quartX, quartZ, seed).biome(), blockX, blockZ, seed);
    }

    private VariantSpec variantFor(Identifier biome, int blockX, int blockZ, long seed) {
        VariantSet set = variantSets.get(biome);
        if (set == null || set.chance() <= 0.0) {
            return null;
        }
        for (int pass = 0; pass < 2; pass++) {
            List<WeightedVariant> list = pass == 0 ? set.large() : set.small();
            if (list.isEmpty()) {
                continue;
            }
            double value = RegionCells.value(seed ^ (pass == 0 ? VARIANT_LARGE_SALT : VARIANT_SMALL_SALT),
                    blockX, blockZ, pass == 0 ? VARIANT_LARGE_SCALE_BLOCKS : VARIANT_SMALL_SCALE_BLOCKS);
            if (value < set.chance()) {
                return pick(list, value / set.chance());
            }
        }
        return null;
    }

    private static VariantSpec pick(List<WeightedVariant> list, double fraction) {
        int total = list.stream().mapToInt(WeightedVariant::weight).sum();
        double target = fraction * total;
        for (WeightedVariant entry : list) {
            target -= entry.weight();
            if (target < 0.0) {
                return entry.spec();
            }
        }
        return list.getLast().spec();
    }

    public double terrainParameterAt(int blockX, int blockZ, long seed, TerrainParameter parameter) {
        return terrainProfileAt(blockX, blockZ, seed).value(parameter.ordinal());
    }

    public SurfaceMaterialProfile surfaceMaterialsFor(Identifier biome) {
        SurfaceMaterialProfile override = biomeSurfaceMaterials.get(biome);
        if (override == null) {
            return defaultSurfaceMaterials;
        }
        return mergeSurfaceMaterialProfiles(defaultSurfaceMaterials, override);
    }

    private static SurfaceMaterialProfile mergeSurfaceMaterialProfiles(SurfaceMaterialProfile defaults,
                                                                         SurfaceMaterialProfile override) {
        return new SurfaceMaterialProfile(
                override.patches() == null ? defaults.patches() : override.patches(),
                override.heightBands() == null ? defaults.heightBands() : override.heightBands(),
                override.heightBandNoise() == null ? defaults.heightBandNoise() : override.heightBandNoise(),
                override.heightBandVariation() == null ? defaults.heightBandVariation() : override.heightBandVariation(),
                override.snow() == null ? defaults.snow() : override.snow(),
                override.strata() == null ? defaults.strata() : override.strata(),
                override.rockLayers() == null ? defaults.rockLayers() : override.rockLayers());
    }

    private ParamField.Sample terrainProfileAt(int blockX, int blockZ, long seed) {
        long key = packXZ(blockX, blockZ);
        ParamField.Sample cached = terrainProfileCache.get(key, seed);
        if (cached != null) {
            return cached;
        }

        ParamField.Sample profile = ParamField.sampleProfileInBlocks(blockX, blockZ,
                maxTransitionRadiusBlocks, seed, this::latticeProfileAt);
        terrainProfileCache.put(key, seed, profile);
        return profile;
    }

    private ParamField.Sample latticeProfileAt(int blockX, int blockZ, long seed) {
        long key = packXZ(blockX, blockZ);
        ParamField.Sample cached = latticeProfileCache.get(key, seed);
        if (cached != null) {
            return cached;
        }
        ParamField.Sample profile = profileAtBlock(blockX, blockZ, seed);
        latticeProfileCache.put(key, seed, profile);
        return profile;
    }

    private static long packXZ(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    public MapLocation locationAt(int blockX, int blockZ, long seed) {
        int pixelX = projection.blockToPixelX(blockX);
        int pixelZ = projection.blockToPixelZ(blockZ);
        int color = sampleBiomeColor(Math.floorDiv(blockX, 4), Math.floorDiv(blockZ, 4), seed);
        return new MapLocation(pixelX, pixelZ, color, colorNames.getOrDefault(color, "Unknown"),
                biomePacks.containsKey(color), projection.isInMapBounds(pixelX, pixelZ));
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public MapDescriptor descriptor() {
        return descriptor;
    }

    private ParamField.Sample profileAtBlock(int blockX, int blockZ, long seed) {
        int quartX = Math.floorDiv(blockX, 4);
        int quartZ = Math.floorDiv(blockZ, 4);
        int rgb = sampleBiomeColor(quartX, quartZ, seed);
        int pixelX = clamp(projection.blockToPixelX(blockX), width);
        int pixelZ = clamp(projection.blockToPixelZ(blockZ), height);
        BiomePack pack = requireBiomePack(rgb, pixelX, pixelZ);
        BiomeVariant variant = chooseVariant(rgb, quartX, quartZ, seed);
        TerrainProfile overrides = biomeTerrainProfiles.get(variant.biome());
        VariantSpec landVariant = variantFor(variant.biome(), blockX, blockZ, seed);
        double heightMultiplier = overrides != null && overrides.heightMultiplier() != null
                ? overrides.heightMultiplier() : pack.heightMultiplier();
        double baseHeight = overrides != null && overrides.baseHeight() != null
                ? overrides.baseHeight() : pack.baseHeight();
        double ridgeStrengthMultiplier = overrides != null && overrides.ridgeStrength() != null
                ? overrides.ridgeStrength() : terrainDefaults.ridgeStrength() * heightMultiplier;
        double ridgeSharpness = overrides != null && overrides.ridgeSharpness() != null
                ? overrides.ridgeSharpness() : 0.0;
        double amplitude = pack.terrain() == Terrain.WATER
                ? 0.0 : terrainDefaults.amplitude() * heightMultiplier
                * (landVariant == null ? 1.0 : landVariant.hillFactor());
        if (landVariant != null && pack.terrain() != Terrain.WATER) {
            baseHeight += landVariant.heightBoost() * terrainDefaults.amplitude();
        }
        double ridgeStrength = pack.terrain() == Terrain.WATER ? 0.0 : ridgeStrengthMultiplier * amplitude;
        double noiseScale = overrides != null && overrides.noiseScale() != null
                ? overrides.noiseScale() : terrainDefaults.noiseScale();
        double noiseOctaves = overrides != null && overrides.noiseOctaves() != null
                ? overrides.noiseOctaves() : terrainDefaults.noiseOctaves();
        double noiseLacunarity = overrides != null && overrides.noiseLacunarity() != null
                ? overrides.noiseLacunarity() : terrainDefaults.noiseLacunarity();
        double noisePersistence = overrides != null && overrides.noisePersistence() != null
                ? overrides.noisePersistence() : terrainDefaults.noisePersistence();
        double cuestaHeight = pack.terrain() == Terrain.WATER || overrides == null || overrides.cuestaHeight() == null
                ? 0.0 : overrides.cuestaHeight();
        double rampartHeight = pack.terrain() == Terrain.WATER || overrides == null || overrides.rampartHeight() == null
                ? 0.0 : overrides.rampartHeight();
        double canyonHeight = pack.terrain() == Terrain.WATER || overrides == null || overrides.canyonHeight() == null
                ? 0.0 : overrides.canyonHeight();
        double foldHeight = pack.terrain() == Terrain.WATER || overrides == null || overrides.foldHeight() == null
                ? 0.0 : overrides.foldHeight();
        double fjordHeight = pack.terrain() == Terrain.WATER || overrides == null || overrides.fjordHeight() == null
                ? 0.0 : overrides.fjordHeight();
        double rockTownHeight = pack.terrain() == Terrain.WATER || overrides == null || overrides.rockTownHeight() == null
                ? 0.0 : overrides.rockTownHeight();
        TransitionProfile transition = overrides == null || overrides.transition() == null
                ? terrainDefaults.transition() : overrides.transition();
        double transitionRadius = transition.radiusBlocks();
        if (transition.widthVariation() > 0.0) {
            long biomeSalt = Integer.toUnsignedLong(variant.biome().toString().hashCode()) * 0x9E3779B97F4A7C15L;
            double variation = SpatialBiomeVariantSelector.sample(seed ^ biomeSalt, blockX, blockZ,
                    transition.variationScaleBlocks());
            transitionRadius *= 1.0 + transition.widthVariation() * (variation * 2.0 - 1.0);
        }
        return new ParamField.Sample(new double[]{baseHeight, amplitude, ridgeStrength, ridgeSharpness,
                noiseScale, noiseOctaves, noiseLacunarity, noisePersistence,
                cuestaHeight, rampartHeight, canyonHeight, foldHeight, fjordHeight, rockTownHeight},
                transitionRadius, transition.falloff());
    }

    public double waterDistanceBlocksAt(int blockX, int blockZ) {
        return waterDistanceBlocks(blockX, blockZ);
    }

    private double waterDistanceBlocks(int blockX, int blockZ) {
        double bpp = descriptor.blocksPerPixel();
        double px = (blockX - descriptor.originX()) / bpp - 0.5;
        double pz = (blockZ - descriptor.originZ()) / bpp - 0.5;
        int x0 = (int) Math.floor(px);
        int z0 = (int) Math.floor(pz);
        double tx = px - x0;
        double tz = pz - z0;
        double a = waterDistanceAt(x0, z0);
        double b = waterDistanceAt(x0 + 1, z0);
        double c = waterDistanceAt(x0, z0 + 1);
        double d = waterDistanceAt(x0 + 1, z0 + 1);
        double pixels = (a + (b - a) * tx + ((c + (d - c) * tx) - (a + (b - a) * tx)) * tz) / 3.0;
        return Math.max(0.0, (pixels - 0.5) * bpp);
    }

    private int waterDistanceAt(int x, int z) {
        return waterDistance[clamp(z, height) * width + clamp(x, width)];
    }

    private static int[] waterDistanceField(int width, int height, byte[] palette, int[] colors,
                                            Map<Integer, BiomePack> packs) {
        int cap = 3 * 64;
        int[] distance = new int[width * height];
        for (int i = 0; i < distance.length; i++) {
            BiomePack pack = packs.get(colors[Byte.toUnsignedInt(palette[i])]);
            distance[i] = pack != null && pack.terrain() == Terrain.WATER ? 0 : cap;
        }
        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                int i = z * width + x;
                int best = distance[i];
                if (x > 0) best = Math.min(best, distance[i - 1] + 3);
                if (z > 0) {
                    best = Math.min(best, distance[i - width] + 3);
                    if (x > 0) best = Math.min(best, distance[i - width - 1] + 4);
                    if (x < width - 1) best = Math.min(best, distance[i - width + 1] + 4);
                }
                distance[i] = Math.min(best, cap);
            }
        }
        for (int z = height - 1; z >= 0; z--) {
            for (int x = width - 1; x >= 0; x--) {
                int i = z * width + x;
                int best = distance[i];
                if (x < width - 1) best = Math.min(best, distance[i + 1] + 3);
                if (z < height - 1) {
                    best = Math.min(best, distance[i + width] + 3);
                    if (x < width - 1) best = Math.min(best, distance[i + width + 1] + 4);
                    if (x > 0) best = Math.min(best, distance[i + width - 1] + 4);
                }
                distance[i] = Math.min(best, cap);
            }
        }
        return distance;
    }

    private BiomePack requireBiomePack(int rgb, int pixelX, int pixelZ) {
        BiomePack pack = biomePacks.get(rgb);
        if (pack == null) {
            String name = colorNames.getOrDefault(rgb, "unnamed color");
            throw new IllegalStateException("No biome pack configured for " + name + " " + formatColor(rgb)
                    + " at map pixel (" + pixelX + ", " + pixelZ + ")");
        }
        return pack;
    }

    private int paletteIndexAtClampedPixel(int x, int z) {
        int clampedX = clamp(x, width);
        int clampedZ = clamp(z, height);
        return Byte.toUnsignedInt(pixelPalette[clampedZ * width + clampedX]);
    }

    private static Map<Integer, BiomePack> readBiomePacks(JsonObject root, Map<Integer, String> colorNames,
                                                         TerrainDefaults defaults) throws IOException {
        JsonObject packsJson = root.getAsJsonObject("biome_packs");
        if (packsJson == null) {
            throw new IOException("Terrumbra biome index has no biome_packs");
        }

        Map<Integer, BiomePack> packs = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : packsJson.entrySet()) {
            int rgb = parseColor(entry.getKey());
            if (!colorNames.containsKey(rgb)) {
                throw new IOException("Biome pack references an unnamed map color: " + entry.getKey());
            }
            JsonObject pack = entry.getValue().getAsJsonObject();
            String name = pack.get("name").getAsString();
            if (!name.equals(colorNames.get(rgb))) {
                throw new IOException("Biome pack name does not match color_names for " + entry.getKey());
            }
            Terrain terrain;
            try {
                terrain = Terrain.valueOf(pack.get("terrain").getAsString().toUpperCase(Locale.ROOT));
            } catch (RuntimeException exception) {
                throw new IOException("Biome pack " + entry.getKey() + " needs terrain set to land or water", exception);
            }

            JsonArray variantsJson = pack.getAsJsonArray("biomes");
            if (variantsJson == null || variantsJson.isEmpty()) {
                throw new IOException("Biome pack " + entry.getKey() + " has no biomes");
            }
            List<BiomeVariant> variants = new ArrayList<>();
            for (JsonElement variantElement : variantsJson) {
                JsonObject variant = variantElement.getAsJsonObject();
                Identifier biome = Identifier.tryParse(variant.get("biome").getAsString());
                int weight = variant.get("weight").getAsInt();
                if (biome == null || weight <= 0) {
                    throw new IOException("Invalid biome entry in pack " + entry.getKey());
                }
                variants.add(new BiomeVariant(biome, weight));
            }
            double heightMultiplier = pack.has("terrain_height_multiplier")
                    ? pack.get("terrain_height_multiplier").getAsDouble() : 1.0;
            if (!Double.isFinite(heightMultiplier) || heightMultiplier <= 0.0 || heightMultiplier > 8.0) {
                throw new IOException("Invalid terrain_height_multiplier in pack " + entry.getKey());
            }
            int defaultBaseHeight = terrain == Terrain.WATER
                    ? defaults.oceanFloorHeight() : defaults.landBaseHeight();
            int baseHeight = pack.has("terrain_base_height")
                    ? pack.get("terrain_base_height").getAsInt() : defaultBaseHeight;
            if (baseHeight < -64 || baseHeight > 320) {
                throw new IOException("Invalid terrain_base_height in pack " + entry.getKey());
            }
            int variantSelectionScaleBlocks = pack.has("variant_selection_scale_blocks")
                    ? pack.get("variant_selection_scale_blocks").getAsInt() : defaults.biomeSelectionScaleBlocks();
            if (variantSelectionScaleBlocks < 64 || variantSelectionScaleBlocks > 8192) {
                throw new IOException("Invalid variant_selection_scale_blocks in pack " + entry.getKey());
            }
            Identifier shoreBiome = null;
            int shoreDistance = 0;
            if (pack.has("shore")) {
                JsonObject shore = pack.getAsJsonObject("shore");
                shoreBiome = Identifier.tryParse(shore.get("biome").getAsString());
                shoreDistance = shore.get("within_water_distance_blocks").getAsInt();
                if (shoreBiome == null || shoreDistance < 0 || shoreDistance > 2048) {
                    throw new IOException("Invalid shore in pack " + entry.getKey());
                }
            }
            packs.put(rgb, new BiomePack(name, terrain, List.copyOf(variants), heightMultiplier, baseHeight,
                    variantSelectionScaleBlocks,
                    shoreBiome, shoreDistance));
        }
        return packs;
    }

    private static Map<Identifier, TerrainProfile> readBiomeTerrainProfiles(
            JsonObject root, TerrainDefaults defaults, Map<Integer, BiomePack> biomePacks) throws IOException {
        JsonObject profilesJson = root.getAsJsonObject("biome_terrain_profiles");
        if (profilesJson == null) {
            throw new IOException("Terrumbra biome index has no biome_terrain_profiles");
        }

        Map<Identifier, TerrainProfile> profiles = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : profilesJson.entrySet()) {
            Identifier biome = Identifier.tryParse(entry.getKey());
            if (biome == null || !containsBiome(biomePacks, biome)) {
                throw new IOException("Terrain profile references an unknown Terrumbra biome: " + entry.getKey());
            }
            JsonObject profile = entry.getValue().getAsJsonObject();
            Double baseHeight = profile.has("base_height") ? profile.get("base_height").getAsDouble() : null;
            Double heightMultiplier = profile.has("height_multiplier")
                    ? profile.get("height_multiplier").getAsDouble() : null;
            Double ridgeStrength = profile.has("ridge_strength") ? profile.get("ridge_strength").getAsDouble() : null;
            Double ridgeSharpness = profile.has("ridge_sharpness")
                    ? profile.get("ridge_sharpness").getAsDouble() : null;
            Double noiseScale = profile.has("noise_scale") ? profile.get("noise_scale").getAsDouble() : null;
            Double noiseOctaves = profile.has("noise_octaves") ? profile.get("noise_octaves").getAsDouble() : null;
            Double noiseLacunarity = profile.has("noise_lacunarity")
                    ? profile.get("noise_lacunarity").getAsDouble() : null;
            Double noisePersistence = profile.has("noise_persistence")
                    ? profile.get("noise_persistence").getAsDouble() : null;
            Double cuestaHeight = profile.has("cuesta_height") ? profile.get("cuesta_height").getAsDouble() : null;
            Double rampartHeight = profile.has("rampart_height") ? profile.get("rampart_height").getAsDouble() : null;
            Double canyonHeight = profile.has("canyon_height") ? profile.get("canyon_height").getAsDouble() : null;
            Double foldHeight = profile.has("fold_height") ? profile.get("fold_height").getAsDouble() : null;
            Double fjordHeight = profile.has("fjord_height") ? profile.get("fjord_height").getAsDouble() : null;
            Double rockTownHeight = profile.has("rock_town_height") ? profile.get("rock_town_height").getAsDouble() : null;
            if ((baseHeight != null && (!Double.isFinite(baseHeight) || baseHeight < -64 || baseHeight > 320))
                    || (heightMultiplier != null && (!Double.isFinite(heightMultiplier)
                    || heightMultiplier < 0.0 || heightMultiplier > 8.0))
                    || (ridgeStrength != null && (!Double.isFinite(ridgeStrength)
                    || ridgeStrength < 0.0 || ridgeStrength > 8.0))
                    || (ridgeSharpness != null && (!Double.isFinite(ridgeSharpness)
                    || ridgeSharpness < 0.0 || ridgeSharpness > 1.0))
                    || (noiseScale != null && (!Double.isFinite(noiseScale) || noiseScale <= 0.0 || noiseScale > 8.0))
                    || (noiseOctaves != null && (!Double.isFinite(noiseOctaves)
                    || noiseOctaves < 1.0 || noiseOctaves > 8.0))
                    || (noiseLacunarity != null && (!Double.isFinite(noiseLacunarity)
                    || noiseLacunarity < 1.0 || noiseLacunarity > 4.0))
                    || (noisePersistence != null && (!Double.isFinite(noisePersistence)
                    || noisePersistence < 0.0 || noisePersistence > 1.0))
                    || (cuestaHeight != null && (!Double.isFinite(cuestaHeight) || cuestaHeight < 0.0 || cuestaHeight > 128.0))
                    || (rampartHeight != null && (!Double.isFinite(rampartHeight) || rampartHeight < 0.0 || rampartHeight > 64.0))
                    || (canyonHeight != null && (!Double.isFinite(canyonHeight) || canyonHeight < 0.0 || canyonHeight > 128.0))
                    || (foldHeight != null && (!Double.isFinite(foldHeight) || foldHeight < 0.0 || foldHeight > 192.0))
                    || (fjordHeight != null && (!Double.isFinite(fjordHeight) || fjordHeight < 0.0 || fjordHeight > 192.0))
                    || (rockTownHeight != null && (!Double.isFinite(rockTownHeight) || rockTownHeight < 0.0 || rockTownHeight > 96.0))) {
                throw new IOException("Invalid terrain profile for biome " + biome);
            }
            TransitionProfile transition = readTransitionProfile(profile.getAsJsonObject("transition"),
                    defaults.transition(), biome.toString());
            profiles.put(biome, new TerrainProfile(baseHeight, heightMultiplier, ridgeStrength,
                    ridgeSharpness, noiseScale, noiseOctaves, noiseLacunarity, noisePersistence, cuestaHeight, rampartHeight,
                    canyonHeight, foldHeight, fjordHeight, rockTownHeight, transition));
        }
        return profiles;
    }

    private static Map<String, VariantSpec> readVariantSpecs(JsonObject root) throws IOException {
        JsonObject definitions = root.getAsJsonObject("variant_definitions");
        if (definitions == null) {
            throw new IOException("Terrumbra biome index has no variant_definitions");
        }
        Map<String, VariantSpec> specs = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : definitions.entrySet()) {
            JsonObject json = entry.getValue().getAsJsonObject();
            VariantSpec spec = new VariantSpec(entry.getKey(), json.get("height_boost").getAsDouble(),
                    json.get("hill_factor").getAsDouble(), json.get("tree_factor").getAsDouble(),
                    json.get("old_tree_chance").getAsDouble());
            if (!Double.isFinite(spec.heightBoost()) || !Double.isFinite(spec.hillFactor()) || spec.hillFactor() < 0.0
                    || !Double.isFinite(spec.treeFactor()) || spec.treeFactor() < 0.0
                    || !(spec.oldTreeChance() >= 0.0 && spec.oldTreeChance() <= 1.0)) {
                throw new IOException("Invalid variant definition " + entry.getKey());
            }
            specs.put(entry.getKey(), spec);
        }
        return specs;
    }

    private static Map<Identifier, VariantSet> readVariantSets(JsonObject root, Map<String, VariantSpec> specs)
            throws IOException {
        JsonObject runtime = root.getAsJsonObject("biome_runtime");
        Map<Identifier, VariantSet> sets = new LinkedHashMap<>();
        if (runtime == null) {
            return sets;
        }
        for (Map.Entry<String, JsonElement> entry : runtime.entrySet()) {
            JsonObject variants = entry.getValue().getAsJsonObject().getAsJsonObject("variants");
            if (variants == null || !variants.has("chance") || variants.get("chance").getAsDouble() <= 0.0) {
                continue;
            }
            sets.put(Identifier.parse(entry.getKey()), new VariantSet(variants.get("chance").getAsDouble(),
                    readVariantList(variants, "large", specs, entry.getKey()),
                    readVariantList(variants, "small", specs, entry.getKey())));
        }
        return sets;
    }

    private static List<WeightedVariant> readVariantList(JsonObject variants, String scale,
                                                         Map<String, VariantSpec> specs, String biome) throws IOException {
        List<WeightedVariant> list = new ArrayList<>();
        JsonArray json = variants.getAsJsonArray(scale);
        if (json == null) {
            return list;
        }
        for (JsonElement element : json) {
            JsonArray pair = element.getAsJsonArray();
            VariantSpec spec = specs.get(pair.get(0).getAsString());
            if (spec == null || pair.get(1).getAsInt() <= 0) {
                throw new IOException("Biome " + biome + " lists an unknown or weightless variant " + pair);
            }
            list.add(new WeightedVariant(spec, pair.get(1).getAsInt()));
        }
        return List.copyOf(list);
    }

    private static boolean containsBiome(Map<Integer, BiomePack> biomePacks, Identifier biome) {
        return biomePacks.values().stream().anyMatch(pack -> biome.equals(pack.shoreBiome())
                || pack.variants().stream().anyMatch(variant -> variant.biome().equals(biome)));
    }

    private static TransitionProfile readTransitionProfile(JsonObject json, TransitionProfile defaults,
                                                           String name) throws IOException {
        if (json == null) {
            return defaults;
        }
        TransitionProfile profile = new TransitionProfile(
                json.has("radius_blocks") ? json.get("radius_blocks").getAsDouble() : defaults.radiusBlocks(),
                json.has("falloff") ? json.get("falloff").getAsDouble() : defaults.falloff(),
                json.has("width_variation") ? json.get("width_variation").getAsDouble()
                        : defaults.widthVariation(),
                json.has("variation_scale_blocks") ? json.get("variation_scale_blocks").getAsInt()
                        : defaults.variationScaleBlocks());
        if (!Double.isFinite(profile.radiusBlocks()) || profile.radiusBlocks() < 0.0
                || profile.radiusBlocks() > 2048.0 || !Double.isFinite(profile.falloff())
                || profile.falloff() <= 0.0 || profile.falloff() > 8.0
                || !Double.isFinite(profile.widthVariation()) || profile.widthVariation() < 0.0
                || profile.widthVariation() > 0.9
                || profile.variationScaleBlocks() < 16 || profile.variationScaleBlocks() > 16_384) {
            throw new IOException("Invalid terrain transition profile for " + name);
        }
        return profile;
    }

    private static TerrainDefaults readTerrainDefaults(JsonObject root) throws IOException {
        JsonObject defaults = root.getAsJsonObject("terrain_defaults");
        if (defaults == null) {
            throw new IOException("Terrumbra map descriptor has no terrain_defaults");
        }
        TerrainDefaults result = new TerrainDefaults(
                defaults.get("land_base_height").getAsInt(),
                defaults.get("ocean_floor_height").getAsInt(),
                defaults.get("amplitude").getAsDouble(),
                defaults.get("ridge_strength").getAsDouble(),
                defaults.has("noise_scale") ? defaults.get("noise_scale").getAsDouble() : 1.0,
                defaults.has("noise_octaves") ? defaults.get("noise_octaves").getAsDouble() : 4.0,
                defaults.has("noise_lacunarity") ? defaults.get("noise_lacunarity").getAsDouble() : 2.0,
                defaults.has("noise_persistence") ? defaults.get("noise_persistence").getAsDouble() : 0.5,
                readTransitionProfile(defaults.getAsJsonObject("transition"),
                        new TransitionProfile(128.0, 2.0, 0.35, 384), "terrain_defaults"),
                defaults.get("biome_selection_scale_blocks").getAsInt());
        if (!Double.isFinite(result.amplitude()) || result.amplitude() < 0.0 || result.amplitude() > 512.0
                || !Double.isFinite(result.ridgeStrength()) || result.ridgeStrength() < 0.0
                || result.ridgeStrength() > 8.0
                || !Double.isFinite(result.noiseScale()) || result.noiseScale() <= 0.0
                || result.noiseScale() > 8.0 || !Double.isFinite(result.noiseOctaves())
                || result.noiseOctaves() < 1.0 || result.noiseOctaves() > 8.0
                || !Double.isFinite(result.noiseLacunarity()) || result.noiseLacunarity() < 1.0
                || result.noiseLacunarity() > 4.0 || !Double.isFinite(result.noisePersistence())
                || result.noisePersistence() < 0.0 || result.noisePersistence() > 1.0) {
            throw new IOException("Invalid terrain_defaults values in Terrumbra map descriptor");
        }
        return result;
    }

    private static SurfaceMaterials readSurfaceMaterials(JsonObject root, Map<Integer, BiomePack> biomePacks)
            throws IOException {
        JsonObject surfaceMaterials = root.getAsJsonObject("surface_materials");
        if (surfaceMaterials == null) {
            throw new IOException("Terrumbra biome index has no surface_materials");
        }
        SurfaceMaterialProfile defaults = readSurfaceMaterialProfile(
                surfaceMaterials.getAsJsonObject("defaults"), "surface_materials.defaults");
        if (defaults.patches() == null || defaults.heightBands() == null || defaults.heightBandNoise() == null
                || defaults.heightBandVariation() == null || defaults.snow() == null) {
            throw new IOException("Terrumbra default surface material profile is incomplete");
        }

        JsonObject overridesJson = surfaceMaterials.getAsJsonObject("biomes");
        if (overridesJson == null) {
            throw new IOException("Terrumbra surface_materials has no biome overrides");
        }
        Map<Identifier, SurfaceMaterialProfile> overrides = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : overridesJson.entrySet()) {
            Identifier biome = Identifier.tryParse(entry.getKey());
            if (biome == null || !containsBiome(biomePacks, biome)) {
                throw new IOException("Surface material profile references an unknown Terrumbra biome: "
                        + entry.getKey());
            }
            SurfaceMaterialProfile override = readSurfaceMaterialProfile(entry.getValue().getAsJsonObject(),
                    "surface_materials.biomes." + biome);
            SurfaceMaterialProfile resolved = mergeSurfaceMaterialProfiles(defaults, override);
            if (!resolved.heightBands().isEmpty()
                    && (resolved.heightBandNoise() == null || resolved.heightBandVariation() == null)) {
                throw new IOException("Height bands require a noise and variation in surface_materials.biomes." + biome);
            }
            overrides.put(biome, override);
        }
        return new SurfaceMaterials(defaults, Map.copyOf(overrides));
    }

    private static SurfaceMaterialProfile readSurfaceMaterialProfile(JsonObject json, String name) throws IOException {
        if (json == null) {
            throw new IOException("Missing " + name);
        }

        List<PatchMaterial> patches = null;
        if (json.has("patches")) {
            JsonArray patchesJson = json.getAsJsonArray("patches");
            patches = new ArrayList<>();
            for (int index = 0; index < patchesJson.size(); index++) {
                JsonObject patch = patchesJson.get(index).getAsJsonObject();
                Identifier block = parseIdentifier(patch.get("block"), name + ".patches[" + index + "].block");
                Identifier noise = parseIdentifier(patch.get("noise"), name + ".patches[" + index + "].noise");
                double minThreshold = patch.get("min_threshold").getAsDouble();
                double maxThreshold = patch.get("max_threshold").getAsDouble();
                if (!validNoiseRange(minThreshold, maxThreshold)) {
                    throw new IOException("Invalid noise thresholds in " + name + ".patches[" + index + "]");
                }

                Integer minY = patch.has("min_y") ? patch.get("min_y").getAsInt() : null;
                Integer maxY = patch.has("max_y") ? patch.get("max_y").getAsInt() : null;
                Integer maxNeighborHeightDifference = patch.has("max_neighbor_height_difference")
                        ? patch.get("max_neighbor_height_difference").getAsInt() : null;
                Integer minNeighborHeightDifference = patch.has("min_neighbor_height_difference")
                        ? patch.get("min_neighbor_height_difference").getAsInt() : null;
                if ((minY != null && (minY < -2048 || minY > 2048))
                        || (maxY != null && (maxY < -2048 || maxY > 2048))
                        || (minY != null && maxY != null && minY > maxY)
                        || (maxNeighborHeightDifference != null
                        && (maxNeighborHeightDifference < 0 || maxNeighborHeightDifference > 64))
                        || (minNeighborHeightDifference != null
                        && (minNeighborHeightDifference < 1 || minNeighborHeightDifference > 64))) {
                    throw new IOException("Invalid terrain limits in " + name + ".patches[" + index + "]");
                }

                Identifier edgeNoise = null;
                Double edgeMinThreshold = null;
                Double edgeMaxThreshold = null;
                Double edgeNoiseMinThreshold = null;
                Double edgeNoiseMaxThreshold = null;
                if (patch.has("edge_noise")) {
                    edgeNoise = parseIdentifier(patch.get("edge_noise"),
                            name + ".patches[" + index + "].edge_noise");
                    edgeMinThreshold = patch.get("edge_min_threshold").getAsDouble();
                    edgeMaxThreshold = patch.get("edge_max_threshold").getAsDouble();
                    edgeNoiseMinThreshold = patch.get("edge_noise_min_threshold").getAsDouble();
                    edgeNoiseMaxThreshold = patch.get("edge_noise_max_threshold").getAsDouble();
                    if (!validNoiseRange(edgeMinThreshold, edgeMaxThreshold)
                            || !validNoiseRange(edgeNoiseMinThreshold, edgeNoiseMaxThreshold)) {
                        throw new IOException("Invalid edge noise thresholds in " + name + ".patches[" + index + "]");
                    }
                }
                patches.add(new PatchMaterial(block, noise, minThreshold, maxThreshold, edgeNoise,
                        edgeMinThreshold, edgeMaxThreshold, edgeNoiseMinThreshold, edgeNoiseMaxThreshold,
                        minY, maxY, maxNeighborHeightDifference, minNeighborHeightDifference));
            }
            patches = List.copyOf(patches);
        }

        List<HeightBand> heightBands = null;
        if (json.has("height_bands")) {
            JsonArray bandsJson = json.getAsJsonArray("height_bands");
            heightBands = new ArrayList<>();
            for (int index = 0; index < bandsJson.size(); index++) {
                JsonObject band = bandsJson.get(index).getAsJsonObject();
                int minY = band.get("min_y").getAsInt();
                int maxY = band.get("max_y").getAsInt();
                if (minY > maxY || minY < -2048 || maxY > 2048) {
                    throw new IOException("Invalid height range in " + name + ".height_bands[" + index + "]");
                }
                Identifier block = parseIdentifier(band.get("block"),
                        name + ".height_bands[" + index + "].block");
                heightBands.add(new HeightBand(minY, maxY, block));
            }
            heightBands = List.copyOf(heightBands);
        }

        Identifier heightBandNoise = json.has("height_band_noise")
                ? parseIdentifier(json.get("height_band_noise"), name + ".height_band_noise") : null;
        Double heightBandVariation = json.has("height_band_variation")
                ? json.get("height_band_variation").getAsDouble() : null;
        if (heightBandVariation != null
                && (!Double.isFinite(heightBandVariation) || heightBandVariation < 0.0 || heightBandVariation > 64.0)) {
            throw new IOException("Invalid height_band_variation in " + name);
        }

        SnowMaterial snow = null;
        if (json.has("snow")) {
            JsonObject snowJson = json.getAsJsonObject("snow");
            boolean enabled = snowJson.get("enabled").getAsBoolean();
            Identifier block = snowJson.has("block")
                    ? parseIdentifier(snowJson.get("block"), name + ".snow.block") : null;
            int height = snowJson.has("height") ? snowJson.get("height").getAsInt() : 0;
            int maxSlopeDifference = snowJson.has("max_slope_difference")
                    ? snowJson.get("max_slope_difference").getAsInt() : 0;
            Identifier boundaryNoise = snowJson.has("boundary_noise")
                    ? parseIdentifier(snowJson.get("boundary_noise"), name + ".snow.boundary_noise") : null;
            double boundaryVariation = snowJson.has("boundary_variation")
                    ? snowJson.get("boundary_variation").getAsDouble() : 0.0;
            if (enabled && (!snowJson.has("height") || height < -2048 || height > 2048
                    || block == null || maxSlopeDifference < 1 || maxSlopeDifference > 64
                    || boundaryNoise == null || !Double.isFinite(boundaryVariation)
                    || boundaryVariation < 0.0 || boundaryVariation > 64.0)) {
                throw new IOException("Invalid enabled snow profile in " + name);
            }
            snow = new SnowMaterial(enabled, block, height, maxSlopeDifference, boundaryNoise, boundaryVariation);
        }

        Strata strata = null;
        if (json.has("strata")) {
            JsonObject strataJson = json.getAsJsonObject("strata");
            int from = strataJson.get("from").getAsInt();
            int to = strataJson.get("to").getAsInt();
            JsonArray bandsJson = strataJson.getAsJsonArray("bands");
            if (to <= from || to - from > 4096 || bandsJson == null || bandsJson.isEmpty()) {
                throw new IOException("Invalid strata in " + name);
            }
            List<Identifier> blocks = new ArrayList<>();
            List<Integer> thicknesses = new ArrayList<>();
            for (JsonElement bandElement : bandsJson) {
                JsonObject band = bandElement.getAsJsonObject();
                int thickness = band.get("thickness").getAsInt();
                if (thickness < 1 || thickness > 64) {
                    throw new IOException("Invalid strata thickness in " + name);
                }
                blocks.add(parseIdentifier(band.get("block"), name + ".strata.block"));
                thicknesses.add(thickness);
            }
            Identifier[] byHeight = new Identifier[to - from];
            int band = 0;
            int left = thicknesses.get(0);
            for (int i = 0; i < byHeight.length; i++) {
                byHeight[i] = blocks.get(band);
                if (--left == 0) {
                    band = (band + 1) % blocks.size();
                    left = thicknesses.get(band);
                }
            }
            strata = new Strata(from, to, byHeight);
        }

        List<RockLayer> rockLayers = json.has("rock_layers")
                ? parseRockLayers(json.getAsJsonArray("rock_layers"), name + ".rock_layers") : null;
        return new SurfaceMaterialProfile(patches, heightBands, heightBandNoise, heightBandVariation, snow, strata,
                rockLayers);
    }

    private static List<RockLayer> parseRockLayers(JsonArray json, String name) throws IOException {
        List<RockLayer> layers = new ArrayList<>();
        for (int index = 0; index < json.size(); index++) {
            JsonObject layer = json.get(index).getAsJsonObject();
            String label = name + "[" + index + "]";
            Identifier block = parseIdentifier(layer.get("block"), label + ".block");
            if (index == json.size() - 1) {
                layers.add(new RockLayer(block, Integer.MIN_VALUE, 0.0, null));
                break;
            }
            int downTo = layer.get("down_to").getAsInt();
            double variation = layer.get("variation").getAsDouble();
            if (downTo < -2048 || downTo > 2048 || !(variation >= 0.0 && variation <= 128.0)
                    || !layers.isEmpty() && downTo >= layers.getLast().downTo()) {
                throw new IOException("Invalid depth in " + label);
            }
            layers.add(new RockLayer(block, downTo, variation,
                    parseIdentifier(layer.get("noise"), label + ".noise")));
        }
        return List.copyOf(layers);
    }

    private static Identifier parseIdentifier(JsonElement element, String name) throws IOException {
        Identifier identifier = element == null ? null : Identifier.tryParse(element.getAsString());
        if (identifier == null) {
            throw new IOException("Invalid identifier in " + name);
        }
        return identifier;
    }

    private static boolean validNoiseRange(double min, double max) {
        return Double.isFinite(min) && Double.isFinite(max) && min >= -1.0 && max <= 1.0 && min <= max;
    }

    private static JsonObject readJson(ResourceManager manager, Identifier id) throws IOException {
        var resource = manager.getResource(id);
        if (resource.isEmpty()) {
            Identifier jsonId = Identifier.tryParse(id.getNamespace() + ":" + id.getPath() + ".json");
            resource = jsonId == null ? Optional.empty() : manager.getResource(jsonId);
        }
        if (resource.isEmpty()) {
            throw new IOException("Terrumbra data resource not found: " + id);
        }
        try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static int parseColor(String hex) throws IOException {
        if (hex == null || !hex.matches("#[0-9A-Fa-f]{6}")) {
            throw new IOException("Invalid RGB color key: " + hex);
        }
        return Integer.parseInt(hex.substring(1), 16);
    }

    private static int clamp(int value, int size) {
        return Math.max(0, Math.min(size - 1, value));
    }

    private static String formatColor(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    private static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    public enum Terrain {
        LAND,
        WATER
    }

    public enum TerrainParameter {
        BASE_HEIGHT,
        AMPLITUDE,
        RIDGE_STRENGTH,
        RIDGE_SHARPNESS,
        NOISE_SCALE,
        NOISE_OCTAVES,
        NOISE_LACUNARITY,
        NOISE_PERSISTENCE,
        CUESTA_HEIGHT,
        RAMPART_HEIGHT,
        CANYON_HEIGHT,
        FOLD_HEIGHT,
        FJORD_HEIGHT,
        ROCK_TOWN_HEIGHT
    }

    public record BiomePack(String name, Terrain terrain, List<BiomeVariant> variants,
                            double heightMultiplier, int baseHeight, int variantSelectionScaleBlocks,
                            Identifier shoreBiome, int shoreDistanceBlocks) {
    }

    public record BiomeVariant(Identifier biome, int weight) {
    }

    public record VariantSpec(String name, double heightBoost, double hillFactor, double treeFactor,
                              double oldTreeChance) {
    }

    private record WeightedVariant(VariantSpec spec, int weight) {
    }

    private record VariantSet(double chance, List<WeightedVariant> large, List<WeightedVariant> small) {
    }

    public record TerrainProfile(Double baseHeight, Double heightMultiplier, Double ridgeStrength,
                                 Double ridgeSharpness, Double noiseScale, Double noiseOctaves,
                                 Double noiseLacunarity, Double noisePersistence, Double cuestaHeight, Double rampartHeight,
                                 Double canyonHeight, Double foldHeight, Double fjordHeight, Double rockTownHeight, TransitionProfile transition) {
    }

    public record SurfaceMaterialProfile(List<PatchMaterial> patches, List<HeightBand> heightBands, Identifier heightBandNoise,
                                         Double heightBandVariation, SnowMaterial snow, Strata strata,
                                         List<RockLayer> rockLayers) {
    }

    public record RockLayer(Identifier block, int downTo, double variation, Identifier noise) {
    }

    private record Channel(double ceiling, double shore) {
        private static final Channel NONE = new Channel(NO_RIVER, NO_RIVER);

        private Channel with(Channel other) {
            return new Channel(Math.min(ceiling, other.ceiling), Math.min(shore, other.shore));
        }
    }

    public record Strata(int from, int to, Identifier[] byHeight) {
        public Identifier blockAt(int y) {
            return y < from || y >= to ? null : byHeight[y - from];
        }
    }

    public record PatchMaterial(Identifier block, Identifier noise, double minThreshold, double maxThreshold,
                                Identifier edgeNoise, Double edgeMinThreshold, Double edgeMaxThreshold,
                                Double edgeNoiseMinThreshold, Double edgeNoiseMaxThreshold,
                                Integer minY, Integer maxY, Integer maxNeighborHeightDifference,
                                Integer minNeighborHeightDifference) {
    }

    public record HeightBand(int minY, int maxY, Identifier block) {
    }

    public record SnowMaterial(boolean enabled, Identifier block, int height, int maxSlopeDifference,
                               Identifier boundaryNoise, double boundaryVariation) {
    }

    public record TransitionProfile(double radiusBlocks, double falloff, double widthVariation,
                                    int variationScaleBlocks) {
        private int maxRadiusBlocks() {
            return (int) Math.ceil(radiusBlocks * (1.0 + widthVariation));
        }
    }

    public record MapLocation(int pixelX, int pixelZ, int color, String name, boolean hasBiomePack, boolean inBounds) {
    }

    private record TerrainDefaults(int landBaseHeight, int oceanFloorHeight, double amplitude, double ridgeStrength,
                                   double noiseScale, double noiseOctaves, double noiseLacunarity,
                                   double noisePersistence, TransitionProfile transition,
                                   int biomeSelectionScaleBlocks) {
    }

    private record SurfaceMaterials(SurfaceMaterialProfile defaults,
                                    Map<Identifier, SurfaceMaterialProfile> biomeOverrides) {
    }

    private static final class SlotCache<V> {
        private final Object[] slots;
        private final int mask;

        private SlotCache(int capacity) {
            int size = Integer.highestOneBit(capacity - 1) << 1;
            slots = new Object[size];
            mask = size - 1;
        }

        @SuppressWarnings("unchecked")
        V get(long key, long seed) {
            Entry<V> entry = (Entry<V>) slots[index(key, seed)];
            return entry != null && entry.key() == key && entry.seed() == seed ? entry.value() : null;
        }

        void put(long key, long seed, V value) {
            slots[index(key, seed)] = new Entry<>(key, seed, value);
        }

        private int index(long key, long seed) {
            return (int) mix64(key ^ seed * 0x9E3779B97F4A7C15L) & mask;
        }

        private record Entry<V>(long key, long seed, V value) {
        }
    }
}