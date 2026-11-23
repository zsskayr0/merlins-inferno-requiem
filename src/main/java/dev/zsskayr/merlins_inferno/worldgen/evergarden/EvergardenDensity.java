package dev.zsskayr.merlins_inferno.worldgen.evergarden;

import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;

/**
 * The Evergarden core as a density function, so the vanilla noise generator (caves, aquifers, ore veins, surface
 * rules) builds on the core's surface. JSON: {@code {"type": "merlins_inferno:evergarden", "mode": "depth"}}.
 *
 * <ul>
 * <li>{@code depth}: blocks below the surface, positive in the ground and negative in the air (0.5 at the top block).</li>
 * <li>{@code seal}: 1 in the bed under a river, lake or crater that stands above the sea, -1 elsewhere, so cave
 * mouths do not open under raised water.</li>
 * </ul>
 */
public record EvergardenDensity(Mode mode) implements DensityFunction.SimpleFunction {
    public enum Mode {
        DEPTH, SEAL;

        static final Codec<Mode> CODEC = Codec.STRING.xmap(s -> Mode.valueOf(s.toUpperCase(Locale.ROOT)), m -> m.name().toLowerCase(Locale.ROOT));
    }

    private static final int SEAL_DEPTH = 10;

    public static final MapCodec<EvergardenDensity> DATA_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Mode.CODEC.fieldOf("mode").forGetter(EvergardenDensity::mode)
    ).apply(instance, EvergardenDensity::new));
    public static final KeyDispatchDataCodec<EvergardenDensity> CODEC = KeyDispatchDataCodec.of(DATA_CODEC);

    @Override
    public double compute(DensityFunction.FunctionContext context) {
        Column column = EvergardenTerrain.column(context.blockX(), context.blockZ());
        int y = context.blockY();
        if (mode == Mode.DEPTH) {
            return column.top + 0.5 - y;
        }
        return column.fluidTop != Column.NO_FLUID && y <= column.top && y > column.top - SEAL_DEPTH ? 1.0 : -1.0;
    }

    @Override
    public double minValue() {
        return mode == Mode.DEPTH ? -512.0 : -1.0;
    }

    @Override
    public double maxValue() {
        return mode == Mode.DEPTH ? 512.0 : 1.0;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return CODEC;
    }
}
