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
    // ledge width vs one cliff
    private static final double CUESTA_LEDGE = 2.5;
    private static final long CANYON_MAIN_SALT = 0x3C6EF372FE94F82BL;
    private static final long CANYON_BRANCH_SALT = 0xA54FF53A5F1D36F1L;
    private static final long CANYON_WIDTH_SALT = 0x510E527FADE682D1L;
    private static final long CANYON_TIER_SALT = 0x9B05688C2B3E6C1FL;
    private static final long CANYON_DETAIL_SALT = 0x1F83D9ABFB41BD6BL;
    // cliff share per tier, rest is ledge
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
    // folds per field unit like cuestas. field changes slow so ridges run long and parallel
    private static final double FOLDS_FIELD_SPAN = 6.0;
    // valley floor height, below = river bed only
    private static final double FOLDS_FLOOR = 0.06;
    // gorge floor same
    private static final double CANYON_FLOOR = 0.07;
    // plateau height, above only rare high tablelands 2-3 floors up
    private static final double CANYON_PLATEAU = 0.69;
    private static final long CANYON_HIGH_SALT = 0x428A2F98D728AE22L;
    private static final long CANYON_TALUS_SALT = 0xBB67AE8584CAA73BL;
    // talus runout (wall widths) and how high it climbs (tier share)
    private static final double CANYON_TALUS_REACH = 0.35;
    private static final double CANYON_TALUS_HEIGHT = 0.2;
    private static final long CANYON_BUTTE_SALT = 0x5BE0CD19137E2179L;
    private static final long CANYON_RIM_SALT = 0x6A09E667F3BCC908L;
    // strata field is this many scarp periods wide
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

    // cuestas: bands along contours of a wide smooth field so scarps run side by side same way.
    // gentle dip slope most of the band then a short scarp, small warp bends them. ~1 band per 1/frequency blocks,
    // cliffFraction = scarp share. -1 foot, 1 crest
    private static double cuesta(long seed, double x, double z, double frequency, double cliffFraction,
                                 double maxTiers) {
        double fieldFrequency = frequency / CUESTA_FIELD_SPAN;
        double field = GradientNoise.sample(seed ^ CUESTA_FIELD_SALT, x * fieldFrequency, z * fieldFrequency)
                + 0.07 * GradientNoise.sample(seed ^ CUESTA_WARP_SALT, x * frequency * 1.5, z * frequency * 1.5)
                + 0.025 * GradientNoise.sample(seed ^ CUESTA_WARP_SALT, x * frequency * 4.0, z * frequency * 4.0);
        // gradient noise moves ~1.5 per unit, so this many bands per unit = one per 1/frequency
        double band = field * CUESTA_FIELD_SPAN / 1.5;
        double position = band - Math.floor(band);
        // uneven on purpose, height and steepness drift along the scarp
        double heightScale = Math.max(0.35, Math.min(1.0,
                0.7 + 0.6 * GradientNoise.sample(seed ^ CUESTA_HEIGHT_SALT, x * frequency * 0.8, z * frequency * 0.8)));
        double cliff = Math.max(0.02, Math.min(0.5, cliffFraction
                * (1.0 + 0.8 * GradientNoise.sample(seed ^ CUESTA_CLIFF_SALT, x * frequency * 1.2, z * frequency * 1.2))));
        // tiers (like slovak castle hills): scarp in several cliffs with ledges, count drifts 1..maxTiers, blended so no seam
        double tiers = 1.0 + Math.max(0.0, maxTiers - 1.0) * 0.5
                * (1.0 + Math.max(-1.0, Math.min(1.0, 1.6 * GradientNoise.sample(seed ^ CUESTA_TIER_SALT,
                x * frequency * 0.5, z * frequency * 0.5))));
        int lowerTiers = (int) Math.floor(tiers);
        double tierBlend = smoothstep(tiers - lowerTiers);
        double height = profile(position, cliff, lowerTiers) * (1.0 - tierBlend)
                + profile(position, cliff, lowerTiers + 1) * tierBlend;
        double descent = Math.min(0.6, cliff * (1.0 + (tiers - 1.0) * (1.0 + CUESTA_LEDGE)));
        // faces break up more than the dip slope
        double faceWeight = position >= 1.0 - descent ? 1.0
                : Math.max(0.2, 1.0 - (1.0 - descent - position) / 0.06);
        // ledges and gullies on the face, slight bumps on the slope
        double detail = 0.65 * GradientNoise.sample(seed ^ CUESTA_DETAIL_SALT, x * frequency * 6.0, z * frequency * 6.0)
                + 0.35 * GradientNoise.sample(seed ^ CUESTA_DETAIL_SALT, x * frequency * 14.0, z * frequency * 14.0);
        height = height * heightScale + 0.14 * detail * faceWeight;
        return clamp(2.0 * height - 1.0);
    }

    // mesas: flat plateau, winding flat-floored gorges along zero lines of 2 fields (main meanders, branch wider)
    // so they fork and join. floor width drifts, walls steep, 1..maxTiers cliffs. ~1 gorge per 1/frequency blocks,
    // wall = wall width in field units (smaller steeper). -1 floor, 1 plateau
    private static double canyon(long seed, double x, double z, double frequency, double wall, double maxTiers) {
        double main = GradientNoise.sample(seed ^ CANYON_MAIN_SALT, x * frequency, z * frequency)
                + 0.22 * GradientNoise.sample(seed ^ CANYON_MAIN_SALT, x * frequency * 2.7, z * frequency * 2.7);
        double branch = GradientNoise.sample(seed ^ CANYON_BRANCH_SALT, x * frequency * 0.6, z * frequency * 0.6)
                + 0.18 * GradientNoise.sample(seed ^ CANYON_BRANCH_SALT, x * frequency * 2.1, z * frequency * 2.1);
        // ragged rims, buttresses and alcoves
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
        // talus apron at the wall foot, bigger in some stretches
        double outFromWall = (distance - Math.max(0.01, width)) / wallWidth;
        if (outFromWall > -CANYON_TALUS_REACH && outFromWall < 0.1) {
            double along = 0.5 + 0.5 * GradientNoise.sample(seed ^ CANYON_TALUS_SALT, x * frequency * 3.0, z * frequency * 3.0);
            double rise = (outFromWall + CANYON_TALUS_REACH) / (CANYON_TALUS_REACH + 0.1);
            height = Math.max(height, CANYON_TALUS_HEIGHT / lowerTiers * (0.4 + 0.6 * along) * Math.pow(rise, 1.8));
        }
        // buttes and mesas left standing in the gorges
        double butte = GradientNoise.sample(seed ^ CANYON_BUTTE_SALT, x * frequency * 2.2, z * frequency * 2.2)
                + 0.15 * rim;
        if (butte > 0.38) {
            double rise = Math.min(1.0, (butte - 0.38) / 0.06);
            double top = GradientNoise.sample(seed ^ CANYON_BUTTE_SALT, x * frequency * 0.7, z * frequency * 0.7) > 0.0
                    ? 1.0 : 0.62;
            height = Math.max(height, top * terrace(rise, lowerTiers));
            across = Math.max(across, rise);
        }
        // flat top and floor, walls break up
        double onWall = across > 0.0 && across < 1.0 ? 1.0 : 0.0;
        double detail = 0.65 * GradientNoise.sample(seed ^ CANYON_DETAIL_SALT, x * frequency * 8.0, z * frequency * 8.0)
                + 0.35 * GradientNoise.sample(seed ^ CANYON_DETAIL_SALT, x * frequency * 20.0, z * frequency * 20.0);
        height += detail * (0.015 + 0.06 * onWall);
        // floor a tenth up, river bed down the middle below it so the template can sink it under sea level and it fills
        // rare high tablelands, 2-3 more floors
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

    // folded mountains (carpathians): long round ridges in arcs, spurs, flat valleys with a river each.
    // ridges follow a wide field so they run alike, height drifts. ~1 ridge per 1/frequency blocks, valley = flat share.
    // -1 river bed, ~-0.88 valley floor, 1 top crests
    private static double folds(long seed, double x, double z, double frequency, double valley) {
        double fieldFrequency = frequency / FOLDS_FIELD_SPAN;
        double field = GradientNoise.sample(seed ^ FOLDS_FIELD_SALT, x * fieldFrequency, z * fieldFrequency)
                + 0.08 * GradientNoise.sample(seed ^ FOLDS_WARP_SALT, x * frequency * 1.3, z * frequency * 1.3)
                + 0.03 * GradientNoise.sample(seed ^ FOLDS_WARP_SALT, x * frequency * 3.5, z * frequency * 3.5);
        double band = field * FOLDS_FIELD_SPAN / 1.5;
        double position = band - Math.floor(band);
        // crest middle, valleys at edges
        double crest = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * position);
        double floor = Math.max(0.0, Math.min(0.45, valley));
        double rise = Math.max(0.0, (crest - floor) / (1.0 - floor));
        double height = Math.pow(rise, 1.25);  // concave feet, round tops
        // saddles and higher summits
        double summit = Math.max(0.35, Math.min(1.0, 0.68 + 0.4 * GradientNoise.sample(seed ^ FOLDS_SUMMIT_SALT,
                x * frequency * 0.7, z * frequency * 0.7)));
        height *= summit;
        // spurs and side valleys
        double spur = 1.0 - Math.abs(GradientNoise.sample(seed ^ FOLDS_SPUR_SALT, x * frequency * 2.6, z * frequency * 2.6));
        height += 0.16 * (spur * spur - 0.5) * Math.sin(Math.PI * Math.min(1.0, rise));
        height = Math.max(0.0, height);
        double shaped = FOLDS_FLOOR + (1.0 - FOLDS_FLOOR) * height;
        // river
        double fromValleyMiddle = Math.min(position, 1.0 - position);
        double riverWidth = 0.035 * (1.0 + 0.4 * GradientNoise.sample(seed ^ FOLDS_SPUR_SALT, x * frequency * 0.9,
                z * frequency * 0.9));
        if (fromValleyMiddle < riverWidth && height < 0.02) {
            shaped = Math.min(shaped, FOLDS_FLOOR * smoothstep(fromValleyMiddle / riverWidth));
        }
        return clamp(2.0 * shaped - 1.0);
    }

    // fjords: rough mountains cut by glacial troughs along zero lines of 2 fields (long main + wider branch), fork and join.
    // flat bed, U walls steep at the foot easing up. off the troughs all mountain, ridged peaks and saddles no flat tops.
    // ~1 trough per 1/frequency blocks, wall = wall width. -1 bed, up to 1 peaks
    private static double fjords(long seed, double x, double z, double frequency, double wall) {
        double main = GradientNoise.sample(seed ^ FJORD_MAIN_SALT, x * frequency, z * frequency)
                + 0.05 * GradientNoise.sample(seed ^ FJORD_MAIN_SALT, x * frequency * 2.6, z * frequency * 2.6);
        double branch = GradientNoise.sample(seed ^ FJORD_BRANCH_SALT, x * frequency * 0.55, z * frequency * 0.55)
                + 0.04 * GradientNoise.sample(seed ^ FJORD_BRANCH_SALT, x * frequency * 2.0, z * frequency * 2.0);
        double distance = Math.min(Math.abs(main), 1.6 * Math.abs(branch));
        double bed = 0.048 * (1.0 + 0.5 * GradientNoise.sample(seed ^ FJORD_WIDTH_SALT, x * frequency * 0.8,
                z * frequency * 0.8));
        double across = Math.max(0.0, Math.min(1.0, (distance - Math.max(0.005, bed)) / Math.max(0.02, wall)));
        // U trough
        double rise = 1.0 - Math.pow(1.0 - across, 2.6);
        // ridged peaks and saddles off the troughs
        double ridges = 1.0 - Math.abs(GradientNoise.sample(seed ^ FJORD_PEAK_SALT, x * frequency * 2.2, z * frequency * 2.2));
        double peaks = 0.65 * ridges * ridges
                + 0.35 * (0.5 + 0.5 * GradientNoise.sample(seed ^ FJORD_PEAK_SALT, x * frequency * 0.9, z * frequency * 0.9));
        double detail = GradientNoise.sample(seed ^ FJORD_DETAIL_SALT, x * frequency * 9.0, z * frequency * 9.0);
        double mountain = Math.max(0.0, Math.min(1.0, 0.38 + 0.62 * peaks + 0.06 * detail));
        double height = rise * mountain;
        return clamp(2.0 * height - 1.0);
    }

    // 0..1 across a tiered canyon wall, flat ledge above each cliff
    private static double terrace(double across, int tiers) {
        if (across >= 1.0) {
            return 1.0;
        }
        double scaled = across * tiers;
        int tier = Math.min(tiers - 1, (int) Math.floor(scaled));
        double inTier = scaled - tier;
        return (tier + smoothstep(Math.min(1.0, inTier / CANYON_CLIFF))) / tiers;
    }

    // one tiered cuesta band 0..1: gentle slope to crest then tiered scarp, ledge after each but the last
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