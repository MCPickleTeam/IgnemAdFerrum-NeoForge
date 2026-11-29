package net.picklejar.ignemadferrum.common.worldgen;

public final class VariantMask {
    private VariantMask() {
    }

    public static double sample(double axisPosition, double lowerBound, double upperBound, double edge) {
        if (!Double.isFinite(axisPosition) || axisPosition < 0.0 || axisPosition > 1.0) {
            throw new IllegalArgumentException("axisPosition must be between 0 and 1");
        }
        if (!Double.isFinite(lowerBound) || !Double.isFinite(upperBound)
                || lowerBound < 0.0 || upperBound > 1.0 || lowerBound > upperBound) {
            throw new IllegalArgumentException("Variant bounds must be ordered values between 0 and 1");
        }
        if (!Double.isFinite(edge) || edge < 0.0 || edge > 1.0) {
            throw new IllegalArgumentException("edge must be between 0 and 1");
        }
        if (lowerBound == upperBound) {
            return 0.0;
        }
        if (edge == 0.0) {
            return axisPosition >= lowerBound && (axisPosition < upperBound
                    || upperBound == 1.0 && axisPosition == 1.0) ? 1.0 : 0.0;
        }

        double entering = lowerBound == 0.0 ? 1.0
                : smoothstep(lowerBound - edge, lowerBound + edge, axisPosition);
        double leaving = upperBound == 1.0 ? 0.0
                : smoothstep(upperBound - edge, upperBound + edge, axisPosition);
        return entering * (1.0 - leaving);
    }

    private static double smoothstep(double edgeStart, double edgeEnd, double value) {
        if (value <= edgeStart) {
            return 0.0;
        }
        if (value >= edgeEnd) {
            return 1.0;
        }
        double position = (value - edgeStart) / (edgeEnd - edgeStart);
        return position * position * (3.0 - 2.0 * position);
    }
}