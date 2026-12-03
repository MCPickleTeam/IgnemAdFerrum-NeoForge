package net.picklejar.ignemadferrum.common.worldgen;

import java.util.Objects;

public final class NoiseKinds {
    private static final long OCTAVE_SALT = 0xD1B54A32D192ED03L;
    private static final long FEATURE_Z_SALT = 0x94D049BB133111EBL;
    private static final long X_SALT = 0x9E3779B97F4A7C15L;
    private static final long Z_SALT = 0xC2B2AE3D27D4EB4FL;
    private static final double INVERSE_SQRT_TWO = 1.0 / Math.sqrt(2.0);
    private static final long CUESTA_FIELD_SALT = 0x5851F42D4C957F2DL;
    private static final long CUESTA_WARP_SALT = 0x14057B7EF767814FL;
    private static final long CUESTA_HEIGHT_SALT = 0x2545F4914F6CDD1DL;
    private static final long CUESTA_CLIFF_SALT = 0x9FB21C651E98DF25L;
    private static final long CUESTA_DETAIL_SALT = 0xD6E8FEB86659FD93L;
    private static final long CUESTA_TIER_SALT = 0x7A646E4D3E0B56C1L;
    /** Width of a ledge between two cliffs, relative to the width of one cliff. */
    private static final double CUESTA_LEDGE = 2.5;
    private static final long CANYON_MAIN_SALT = 0x3C6EF372FE94F82BL;
    private static final long CANYON_BRANCH_SALT = 0xA54FF53A5F1D36F1L;
    private static final long CANYON_WIDTH_SALT = 0x510E527FADE682D1L;
    private static final long CANYON_TIER_SALT = 0x9B05688C2B3E6C1FL;
    private static final long CANYON_DETAIL_SALT = 0x1F83D9ABFB41BD6BL;
    /** Share of each tier taken by its cliff; the rest is the ledge above it. */
    private static final double CANYON_CLIFF = 0.35;
    private static final long FJORD_MAIN_SALT = 0x923F82A4AF194F9BL;
    private static final long FJORD_BRANCH_SALT = 0xAB1C5ED5DA6D8118L;
    private static final long FJORD_WIDTH_SALT = 0xD807AA98A3030242L;
    private static final long FJORD_PEAK_SALT = 0x12835B0145706FBEL;
    private static final long FJORD_DETAIL_SALT = 0x243185BE4EE4B28CL;
    private static final long FOLDS_FIELD_SALT = 0x71374491B5C0FBCFL;
    private static final long FOLDS_WARP_SALT = 0xE9B5DBA5D8F2B6C5L;
    private static final long FOLDS_SUMMIT_SALT = 0x3956C25BF348B538L;
    private static final long FOLDS_SPUR_SALT = 0x59F111F1B605D019L;
    /** Folds per field unit, as for the cuestas: the field changes slowly, so ridges run long and side by side. */
    private static final double FOLDS_FIELD_SPAN = 6.0;
    /** Height of the valley floor in the folds' range; below it only the river bed. */
    private static final double FOLDS_FLOOR = 0.06;
    /** Height of the gorge floor in the canyon's range; below it only the river bed. */
    private static final double CANYON_FLOOR = 0.07;
    /** Height of the ordinary plateau; above it only the rare high tablelands, two or three floors up. */
    private static final double CANYON_PLATEAU = 0.69;
    private static final long CANYON_HIGH_SALT = 0x428A2F98D728AE22L;
    private static final long CANYON_TALUS_SALT = 0xBB67AE8584CAA73BL;
    /** How far the talus runs out from the foot of a wall (in wall widths) and how high it climbs (share of a tier). */
    private static final double CANYON_TALUS_REACH = 0.35;
    private static final double CANYON_TALUS_HEIGHT = 0.2;
    private static final long CANYON_BUTTE_SALT = 0x5BE0CD19137E2179L;
    private static final long CANYON_RIM_SALT = 0x6A09E667F3BCC908L;
    /** The strata field is this many times wider than one scarp period. */
    private static final double CUESTA_FIELD_SPAN = 16.0;

    private NoiseKinds() {
    }

    public static double sample(Kind kind, long seed, double x, double z, double frequency,
                                int octaves, double lacunarity, double persistence) {
        return sample(kind, seed, x, z, frequency, octaves, lacunarity, persistence, 0.0);
    }

    public static double sample(Kind kind, long seed, double x, double z, double frequency,
                                double octaves, double lacunarity, double persistence) {
        return sample(kind, seed, x, z, frequency, octaves, lacunarity, persistence, 0.0);
    }

    public static double sample(Kind kind, long seed, double x, double z, double frequency,
                                double octaves, double lacunarity, double persistence, double sharpness) {
        Objects.requireNonNull(kind, "kind");
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Noise coordinates must be finite");
        }
        if (!Double.isFinite(frequency) || frequency <= 0.0) {
            throw new IllegalArgumentException("frequency must be finite and positive");
        }
        if (!Double.isFinite(octaves) || octaves < 1.0 || octaves > 8.0) {
            throw new IllegalArgumentException("octaves must be between 1 and 8");
        }
        if (!Double.isFinite(lacunarity) || lacunarity <= 0.0) {
            throw new IllegalArgumentException("lacunarity must be finite and positive");
        }
        if (!Double.isFinite(persistence) || persistence < 0.0 || persistence > 1.0) {
            throw new IllegalArgumentException("persistence must be between 0 and 1");
        }
        if (!Double.isFinite(sharpness) || sharpness < 0.0 || sharpness > 4.0) {
            throw new IllegalArgumentException("sharpness must be between 0 and 4");
        }

        if (kind == Kind.CUESTA) {
            return cuesta(seed, x, z, frequency, sharpness, octaves);
        }
        if (kind == Kind.CANYON) {
            return canyon(seed, x, z, frequency, sharpness, octaves);
        }
        if (kind == Kind.FOLDS) {
            return folds(seed, x, z, frequency, sharpness);
        }
        if (kind == Kind.FJORDS) {
            return fjords(seed, x, z, frequency, sharpness);
        }

        double weightedNoise = 0.0;
        double totalAmplitude = 0.0;
        double amplitude = 1.0;
        double octaveFrequency = frequency;
        int octaveCount = (int) Math.ceil(octaves);
        for (int octave = 0; octave < octaveCount; octave++) {
            double octaveContribution = Math.min(1.0, octaves - octave);
            double sampleX = x * octaveFrequency;
            double sampleZ = z * octaveFrequency;
            if (!Double.isFinite(sampleX) || !Double.isFinite(sampleZ)) {
                throw new IllegalArgumentException("Noise frequency exceeds the supported coordinate range");
            }

            long octaveSeed = seed + octave * OCTAVE_SALT;
            double noise = switch (kind) {
                case FBM -> GradientNoise.sample(octaveSeed, sampleX, sampleZ);
                case RIDGED -> ridged(GradientNoise.sample(octaveSeed, sampleX, sampleZ), sharpness);
                case BILLOW -> 2.0 * Math.abs(GradientNoise.sample(octaveSeed, sampleX, sampleZ)) - 1.0;
                case CELLULAR -> cellular(octaveSeed, sampleX, sampleZ);
                case CUESTA, CANYON, FOLDS, FJORDS -> throw new IllegalStateException(kind + " is sampled once, not by octaves");
            };
            weightedNoise += noise * amplitude * octaveContribution;
            totalAmplitude += amplitude * octaveContribution;

            if (octave + 1 == octaveCount || persistence == 0.0) {
                break;
            }
            amplitude *= persistence;
            octaveFrequency *= lacunarity;
        }
        return clamp(weightedNoise / totalAmplitude);
    }

    /**
     * Tilted strata (cuestas): bands cut along the contours of a wide, smooth field, so neighbouring scarps run side by
     * side and face the same way. Across each band the height rises gently over most of its width (the dip slope) and
     * falls in a short scarp; a small warp bends the scarps. {@code frequency} is about one band per 1/frequency
     * blocks, {@code cliffFraction} the share of the band taken by the scarp. Returns -1 at the foot, 1 at the crest.
     */
    private static double cuesta(long seed, double x, double z, double frequency, double cliffFraction,
                                 double maxTiers) {
        double fieldFrequency = frequency / CUESTA_FIELD_SPAN;
        double field = GradientNoise.sample(seed ^ CUESTA_FIELD_SALT, x * fieldFrequency, z * fieldFrequency)
                + 0.07 * GradientNoise.sample(seed ^ CUESTA_WARP_SALT, x * frequency * 1.5, z * frequency * 1.5)
                + 0.025 * GradientNoise.sample(seed ^ CUESTA_WARP_SALT, x * frequency * 4.0, z * frequency * 4.0);
        // gradient noise changes by about 1.5 per unit, so this many bands per field unit give one per 1/frequency
        double band = field * CUESTA_FIELD_SPAN / 1.5;
        double position = band - Math.floor(band);
        // Nature is uneven: the scarp height and its steepness change along the scarp.
        double heightScale = Math.max(0.35, Math.min(1.0,
                0.7 + 0.6 * GradientNoise.sample(seed ^ CUESTA_HEIGHT_SALT, x * frequency * 0.8, z * frequency * 0.8)));
        double cliff = Math.max(0.02, Math.min(0.5, cliffFraction
                * (1.0 + 0.8 * GradientNoise.sample(seed ^ CUESTA_CLIFF_SALT, x * frequency * 1.2, z * frequency * 1.2))));
        // Tiers (as Slovak castle hills): the scarp may come down in several cliffs with ledges between; their number
        // drifts smoothly from 1 to maxTiers across the land, blending neighbouring counts so there is no seam.
        double tiers = 1.0 + Math.max(0.0, maxTiers - 1.0) * 0.5
                * (1.0 + Math.max(-1.0, Math.min(1.0, 1.6 * GradientNoise.sample(seed ^ CUESTA_TIER_SALT,
                x * frequency * 0.5, z * frequency * 0.5))));
        int lowerTiers = (int) Math.floor(tiers);
        double tierBlend = smoothstep(tiers - lowerTiers);
        double height = profile(position, cliff, lowerTiers) * (1.0 - tierBlend)
                + profile(position, cliff, lowerTiers + 1) * tierBlend;
        double descent = Math.min(0.6, cliff * (1.0 + (tiers - 1.0) * (1.0 + CUESTA_LEDGE)));
        // the faces (and the last stretch before the edge) break up more than the dip slope
        double faceWeight = position >= 1.0 - descent ? 1.0
                : Math.max(0.2, 1.0 - (1.0 - descent - position) / 0.06);
        // Roughness: ledges and gullies on the face, a gentle unevenness on the dip slope.
        double detail = 0.65 * GradientNoise.sample(seed ^ CUESTA_DETAIL_SALT, x * frequency * 6.0, z * frequency * 6.0)
                + 0.35 * GradientNoise.sample(seed ^ CUESTA_DETAIL_SALT, x * frequency * 14.0, z * frequency * 14.0);
        height = height * heightScale + 0.14 * detail * faceWeight;
        return clamp(2.0 * height - 1.0);
    }

    /**
     * Canyon land (mesas): a flat plateau cut by a network of winding gorges with flat floors. The gorges follow the
     * zero lines of two smooth fields (a main one that meanders and a wider branch one), so they run on, fork and
     * join. Their floor width drifts along them; the walls are steep and come down in 1 to {@code maxTiers} cliffs
     * with ledges between. {@code frequency} is about one gorge per 1/frequency blocks, {@code wall} the wall width in
     * field units (smaller is steeper). Returns -1 on the gorge floor and 1 on the plateau.
     */
    private static double canyon(long seed, double x, double z, double frequency, double wall, double maxTiers) {
        double main = GradientNoise.sample(seed ^ CANYON_MAIN_SALT, x * frequency, z * frequency)
                + 0.22 * GradientNoise.sample(seed ^ CANYON_MAIN_SALT, x * frequency * 2.7, z * frequency * 2.7);
        double branch = GradientNoise.sample(seed ^ CANYON_BRANCH_SALT, x * frequency * 0.6, z * frequency * 0.6)
                + 0.18 * GradientNoise.sample(seed ^ CANYON_BRANCH_SALT, x * frequency * 2.1, z * frequency * 2.1);
        // ragged rims: buttresses and alcoves along the walls instead of smooth curves
        double rim = 0.6 * GradientNoise.sample(seed ^ CANYON_RIM_SALT, x * frequency * 5.0, z * frequency * 5.0)
                + 0.4 * GradientNoise.sample(seed ^ CANYON_RIM_SALT, x * frequency * 11.0, z * frequency * 11.0);
        double gorgeCentre = Math.min(Math.abs(main), 1.25 * Math.abs(branch));
        double distance = Math.min(Math.abs(main), 1.25 * Math.abs(branch)) + 0.035 * rim;
        double width = 0.07 * (1.0 + 0.6 * GradientNoise.sample(seed ^ CANYON_WIDTH_SALT, x * frequency * 0.9,
                z * frequency * 0.9));
        double wallWidth = Math.max(0.01, wall);
        double across = Math.max(0.0, Math.min(1.0, (distance - Math.max(0.01, width)) / wallWidth));
        double tiers = 1.0 + Math.max(0.0, maxTiers - 1.0) * 0.5
                * (1.0 + Math.max(-1.0, Math.min(1.0, 1.6 * GradientNoise.sample(seed ^ CANYON_TIER_SALT,
                x * frequency * 0.5, z * frequency * 0.5))));
        int lowerTiers = (int) Math.floor(tiers);
        double tierBlend = smoothstep(tiers - lowerTiers);
        double height = terrace(across, lowerTiers) * (1.0 - tierBlend) + terrace(across, lowerTiers + 1) * tierBlend;
        // talus: a concave apron of fallen rock at the foot of the walls, running out onto the floor; it is bigger
        // in some stretches than in others
        double outFromWall = (distance - Math.max(0.01, width)) / wallWidth;
        if (outFromWall > -CANYON_TALUS_REACH && outFromWall < 0.1) {
            double along = 0.5 + 0.5 * GradientNoise.sample(seed ^ CANYON_TALUS_SALT, x * frequency * 3.0, z * frequency * 3.0);
            double rise = (outFromWall + CANYON_TALUS_REACH) / (CANYON_TALUS_REACH + 0.1);
            height = Math.max(height, CANYON_TALUS_HEIGHT / lowerTiers * (0.4 + 0.6 * along) * Math.pow(rise, 1.8));
        }
        // buttes and mesas: isolated remnants standing up from the gorge floors, some to the plateau, some lower
        double butte = GradientNoise.sample(seed ^ CANYON_BUTTE_SALT, x * frequency * 2.2, z * frequency * 2.2)
                + 0.15 * rim;
        if (butte > 0.38) {
            double rise = Math.min(1.0, (butte - 0.38) / 0.06);
            double top = GradientNoise.sample(seed ^ CANYON_BUTTE_SALT, x * frequency * 0.7, z * frequency * 0.7) > 0.0
                    ? 1.0 : 0.62;
            height = Math.max(height, top * terrace(rise, lowerTiers));
            across = Math.max(across, rise);
        }
        // flat on the plateau and the floor; the walls break up into buttresses and gullies
        double onWall = across > 0.0 && across < 1.0 ? 1.0 : 0.0;
        double detail = 0.65 * GradientNoise.sample(seed ^ CANYON_DETAIL_SALT, x * frequency * 8.0, z * frequency * 8.0)
                + 0.35 * GradientNoise.sample(seed ^ CANYON_DETAIL_SALT, x * frequency * 20.0, z * frequency * 20.0);
        height += detail * (0.015 + 0.06 * onWall);
        // the floor sits a tenth up; a river cuts its bed down the middle of each gorge (below the floor, so the
        // template can put it under sea level and it fills with water)
        // rare high tablelands: a few stretches of the plateau rise two or three more floors, cliff above cliff
        double highField = GradientNoise.sample(seed ^ CANYON_HIGH_SALT, x * frequency * 0.3, z * frequency * 0.3)
                + 0.12 * rim;
        double high = 0.0;
        if (highField > 0.42) {
            int floors = GradientNoise.sample(seed ^ CANYON_HIGH_SALT, x * frequency * 0.12, z * frequency * 0.12) > 0.0
                    ? 3 : 2;
            high = terrace(Math.min(1.0, (highField - 0.42) / 0.1), floors);
        }
        double shaped = CANYON_FLOOR + (CANYON_PLATEAU - CANYON_FLOOR) * height
                + (1.0 - CANYON_PLATEAU) * high * height * height * height;
        double riverWidth = 0.3 * Math.max(0.01, width);
        if (gorgeCentre < riverWidth && height < 0.05) {
            shaped = Math.min(shaped, CANYON_FLOOR * smoothstep(gorgeCentre / riverWidth));
        }
        return clamp(2.0 * shaped - 1.0);
    }

    /**
     * Folded mountains (the Carpathians): long rounded ridges side by side, bent into arcs, with spurs on their flanks
     * and flat-floored valleys between them, a river down the middle of each valley. The ridges follow the contours
     * of a wide smooth field, so neighbouring ridges run alike; their height drifts along them. {@code frequency} is
     * about one ridge per 1/frequency blocks, {@code valley} the share of each fold that is flat valley floor.
     * Returns -1 at the river bed, about -0.88 on the valley floor and 1 on the highest crests.
     */
    private static double folds(long seed, double x, double z, double frequency, double valley) {
        double fieldFrequency = frequency / FOLDS_FIELD_SPAN;
        double field = GradientNoise.sample(seed ^ FOLDS_FIELD_SALT, x * fieldFrequency, z * fieldFrequency)
                + 0.08 * GradientNoise.sample(seed ^ FOLDS_WARP_SALT, x * frequency * 1.3, z * frequency * 1.3)
                + 0.03 * GradientNoise.sample(seed ^ FOLDS_WARP_SALT, x * frequency * 3.5, z * frequency * 3.5);
        double band = field * FOLDS_FIELD_SPAN / 1.5;
        double position = band - Math.floor(band);
        // rounded crest in the middle of the fold, valleys at its edges
        double crest = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * position);
        double floor = Math.max(0.0, Math.min(0.45, valley));
        double rise = Math.max(0.0, (crest - floor) / (1.0 - floor));
        double height = Math.pow(rise, 1.25);                          // concave foot slopes, broad round tops
        // crest height drifts along the ridges: saddles and higher summits
        double summit = Math.max(0.35, Math.min(1.0, 0.68 + 0.4 * GradientNoise.sample(seed ^ FOLDS_SUMMIT_SALT,
                x * frequency * 0.7, z * frequency * 0.7)));
        height *= summit;
        // spurs and side valleys on the flanks
        double spur = 1.0 - Math.abs(GradientNoise.sample(seed ^ FOLDS_SPUR_SALT, x * frequency * 2.6, z * frequency * 2.6));
        height += 0.16 * (spur * spur - 0.5) * Math.sin(Math.PI * Math.min(1.0, rise));
        height = Math.max(0.0, height);
        double shaped = FOLDS_FLOOR + (1.0 - FOLDS_FLOOR) * height;
        // the river along the middle of each valley
        double fromValleyMiddle = Math.min(position, 1.0 - position);
        double riverWidth = 0.035 * (1.0 + 0.4 * GradientNoise.sample(seed ^ FOLDS_SPUR_SALT, x * frequency * 0.9,
                z * frequency * 0.9));
        if (fromValleyMiddle < riverWidth && height < 0.02) {
            shaped = Math.min(shaped, FOLDS_FLOOR * smoothstep(fromValleyMiddle / riverWidth));
        }
        return clamp(2.0 * shaped - 1.0);
    }

    /**
     * Fjord land: rugged mountains cut by glacial troughs. The troughs follow the zero lines of two smooth fields (a
     * long main one and a wider branch one), so they run far, fork and join; each has a broad flat bed and U-shaped
     * walls that rise steeply from the bed and ease off into the mountains above. Away from the troughs the land is
     * all mountain: ridged peaks and saddles, no flat tops. {@code frequency} is about one trough per 1/frequency
     * blocks, {@code wall} the width of the trough walls in field units. Returns -1 on the trough bed, up to 1 on the
     * highest peaks.
     */
    private static double fjords(long seed, double x, double z, double frequency, double wall) {
        double main = GradientNoise.sample(seed ^ FJORD_MAIN_SALT, x * frequency, z * frequency)
                + 0.05 * GradientNoise.sample(seed ^ FJORD_MAIN_SALT, x * frequency * 2.6, z * frequency * 2.6);
        double branch = GradientNoise.sample(seed ^ FJORD_BRANCH_SALT, x * frequency * 0.55, z * frequency * 0.55)
                + 0.04 * GradientNoise.sample(seed ^ FJORD_BRANCH_SALT, x * frequency * 2.0, z * frequency * 2.0);
        double distance = Math.min(Math.abs(main), 1.6 * Math.abs(branch));
        double bed = 0.048 * (1.0 + 0.5 * GradientNoise.sample(seed ^ FJORD_WIDTH_SALT, x * frequency * 0.8,
                z * frequency * 0.8));
        double across = Math.max(0.0, Math.min(1.0, (distance - Math.max(0.005, bed)) / Math.max(0.02, wall)));
        // U-shaped trough: steep at the foot, easing into the slopes above
        double rise = 1.0 - Math.pow(1.0 - across, 2.6);
        // mountains: ridged peaks and saddles everywhere off the troughs, with rough detail
        double ridges = 1.0 - Math.abs(GradientNoise.sample(seed ^ FJORD_PEAK_SALT, x * frequency * 2.2, z * frequency * 2.2));
        double peaks = 0.65 * ridges * ridges
                + 0.35 * (0.5 + 0.5 * GradientNoise.sample(seed ^ FJORD_PEAK_SALT, x * frequency * 0.9, z * frequency * 0.9));
        double detail = GradientNoise.sample(seed ^ FJORD_DETAIL_SALT, x * frequency * 9.0, z * frequency * 9.0);
        double mountain = Math.max(0.0, Math.min(1.0, 0.38 + 0.62 * peaks + 0.06 * detail));
        double height = rise * mountain;
        return clamp(2.0 * height - 1.0);
    }

    /** Height in [0, 1] across a canyon wall of {@code tiers} cliffs, each with a flat ledge above it. */
    private static double terrace(double across, int tiers) {
        if (across >= 1.0) {
            return 1.0;
        }
        double scaled = across * tiers;
        int tier = Math.min(tiers - 1, (int) Math.floor(scaled));
        double inTier = scaled - tier;
        return (tier + smoothstep(Math.min(1.0, inTier / CANYON_CLIFF))) / tiers;
    }

    /**
     * One band of a tiered cuesta in [0, 1]: a gentle dip slope up to the crest, then the scarp coming down in
     * {@code tiers} cliffs, each followed by a ledge except the last.
     */
    private static double profile(double position, double cliff, int tiers) {
        double ledge = cliff * CUESTA_LEDGE;
        double descent = Math.min(0.6, cliff * tiers + ledge * (tiers - 1));
        if (position < 1.0 - descent) {
            return smoothstep(position / (1.0 - descent));
        }
        double into = (position - (1.0 - descent)) / descent * (cliff * tiers + ledge * (tiers - 1));
        double step = cliff + ledge;
        int tier = Math.min(tiers - 1, (int) Math.floor(into / step));
        double inStep = into - tier * step;
        double drop = smoothstep(Math.min(1.0, inStep / cliff));
        return 1.0 - (tier + drop) / tiers;
    }

    private static double smoothstep(double value) {
        return value * value * (3.0 - 2.0 * value);
    }

    private static double ridged(double value, double sharpness) {
        double ridge = 1.0 - Math.abs(value);
        return 2.0 * Math.pow(ridge, 1.0 + sharpness) - 1.0;
    }

    private static double cellular(long seed, double x, double z) {
        long cellX = floorCell(x);
        long cellZ = floorCell(z);
        double nearestDistanceSquared = Double.POSITIVE_INFINITY;
        for (int offsetZ = -2; offsetZ <= 2; offsetZ++) {
            for (int offsetX = -2; offsetX <= 2; offsetX++) {
                long featureCellX = cellX + offsetX;
                long featureCellZ = cellZ + offsetZ;
                long hash = mix64(seed ^ featureCellX * X_SALT
                        ^ Long.rotateLeft(featureCellZ * Z_SALT, 29));
                double featureX = featureCellX + unitDouble(hash);
                double featureZ = featureCellZ + unitDouble(mix64(hash ^ FEATURE_Z_SALT));
                double distanceX = x - featureX;
                double distanceZ = z - featureZ;
                nearestDistanceSquared = Math.min(nearestDistanceSquared,
                        distanceX * distanceX + distanceZ * distanceZ);
            }
        }

        double normalizedDistance = Math.min(1.0, Math.sqrt(nearestDistanceSquared) * INVERSE_SQRT_TWO);
        return 1.0 - 2.0 * normalizedDistance;
    }

    private static long floorCell(double coordinate) {
        if (coordinate < -0x1.0p63 || coordinate >= 0x1.0p63) {
            throw new IllegalArgumentException("Cellular noise coordinates exceed the supported range");
        }
        return (long) Math.floor(coordinate);
    }

    private static double unitDouble(long value) {
        return (mix64(value) >>> 11) * 0x1.0p-53;
    }

    private static long mix64(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }

    public enum Kind {
        FBM,
        RIDGED,
        BILLOW,
        CELLULAR,
        CUESTA,
        CANYON,
        FOLDS,
        FJORDS
    }
}