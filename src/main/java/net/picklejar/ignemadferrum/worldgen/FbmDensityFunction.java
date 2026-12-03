package net.picklejar.ignemadferrum.worldgen;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.picklejar.ignemadferrum.common.worldgen.NoiseKinds;

public record FbmDensityFunction(Kind kind, Input octaves, Input frequency, Input lacunarity,
                                 Input persistence, Input sharpness) implements DensityFunction.SimpleFunction {
    private static final Codec<Kind> KIND_CODEC = StringRepresentable.fromEnum(Kind::values);
    private static final Codec<Input> INPUT_CODEC = Codec.either(Codec.DOUBLE,
            DensityFunction.HOLDER_HELPER_CODEC).xmap(
            value -> value.map(Input::constant, Input::density),
            input -> input.densityFunction() == null
                    ? Either.left(input.constant()) : Either.right(input.densityFunction()));
    public static final KeyDispatchDataCodec<FbmDensityFunction> CODEC = KeyDispatchDataCodec.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    KIND_CODEC.fieldOf("kind").forGetter(FbmDensityFunction::kind),
                    INPUT_CODEC.fieldOf("octaves").forGetter(FbmDensityFunction::octaves),
                    INPUT_CODEC.fieldOf("frequency").forGetter(FbmDensityFunction::frequency),
                    INPUT_CODEC.fieldOf("lacunarity").forGetter(FbmDensityFunction::lacunarity),
                    INPUT_CODEC.fieldOf("persistence").forGetter(FbmDensityFunction::persistence),
                    INPUT_CODEC.fieldOf("sharpness").forGetter(FbmDensityFunction::sharpness)
            ).apply(instance, FbmDensityFunction::new)));

    @Override
    public double compute(FunctionContext context) {
        TerrumbraMapRuntime.RuntimeData runtime = TerrumbraMapRuntime.current();
        return NoiseKinds.sample(kind.noiseKind(), runtime.seed(), context.blockX(), context.blockZ(),
                frequency.sample(context), octaves.sample(context), lacunarity.sample(context),
                persistence.sample(context), sharpness.sample(context));
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new FbmDensityFunction(kind, octaves.mapAll(visitor), frequency.mapAll(visitor),
                lacunarity.mapAll(visitor), persistence.mapAll(visitor), sharpness.mapAll(visitor)));
    }

    @Override
    public double minValue() {
        return -1.0;
    }

    @Override
    public double maxValue() {
        return 1.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }

    public enum Kind implements StringRepresentable {
        FBM("fbm", NoiseKinds.Kind.FBM),
        RIDGED("ridged", NoiseKinds.Kind.RIDGED),
        BILLOW("billow", NoiseKinds.Kind.BILLOW),
        CELLULAR("cellular", NoiseKinds.Kind.CELLULAR),
        CUESTA("cuesta", NoiseKinds.Kind.CUESTA),
        CANYON("canyon", NoiseKinds.Kind.CANYON),
        FOLDS("folds", NoiseKinds.Kind.FOLDS),
        FJORDS("fjords", NoiseKinds.Kind.FJORDS);

        private final String serializedName;
        private final NoiseKinds.Kind noiseKind;

        Kind(String serializedName, NoiseKinds.Kind noiseKind) {
            this.serializedName = serializedName;
            this.noiseKind = noiseKind;
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }

        private NoiseKinds.Kind noiseKind() {
            return noiseKind;
        }
    }

    public record Input(Double constant, DensityFunction densityFunction) {
        public Input {
            if ((constant == null) == (densityFunction == null)
                    || constant != null && !Double.isFinite(constant)) {
                throw new IllegalArgumentException("An FBM input must be either a finite number or a density function");
            }
        }

        private static Input constant(double value) {
            return new Input(value, null);
        }

        private static Input density(DensityFunction value) {
            return new Input(null, value);
        }

        private double sample(FunctionContext context) {
            return densityFunction == null ? constant : densityFunction.compute(context);
        }

        private Input mapAll(Visitor visitor) {
            return densityFunction == null ? this : density(densityFunction.mapAll(visitor));
        }
    }
}