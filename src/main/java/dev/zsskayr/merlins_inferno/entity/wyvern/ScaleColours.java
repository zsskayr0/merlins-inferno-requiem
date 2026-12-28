package dev.zsskayr.merlins_inferno.entity.wyvern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.jetbrains.annotations.Nullable;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The two colours a shed scale keeps of its wyvern: that of its body, for the plate, and that of its wings, for the stain.
 * Nothing else, so that the scales of two that look the same there still stack.
 */
public record ScaleColours(int body, int wings) {
    /** Those of one without its own colours, whatever they would have been. */
    static final ScaleColours ALBINO = new ScaleColours(0xD7D3D0, 0xD5C4C1), MELANISTIC = new ScaleColours(0x212224, 0x343539);

    public static final Codec<ScaleColours> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("body").forGetter(ScaleColours::body),
            Codec.INT.fieldOf("wings").forGetter(ScaleColours::wings)).apply(i, ScaleColours::new));
    public static final StreamCodec<ByteBuf, ScaleColours> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ScaleColours::body, ByteBufCodecs.INT, ScaleColours::wings, ScaleColours::new);

    public static ScaleColours of(WyvernCoat coat) {
        return switch (coat.pigment()) {
            case ALBINO -> ALBINO;
            case MELANISTIC -> MELANISTIC;
            case OWN -> new ScaleColours(coat.shown(Part.BODY).colour(Part.BODY), coat.shown(Part.MEMBRANE).colour(Part.MEMBRANE));
        };
    }

    /** The names of its colours, body and wings, as translation keys. */
    public List<String> names() {
        if (equals(ALBINO)) return List.of(Pigment.ALBINO.translationKey());
        if (equals(MELANISTIC)) return List.of(Pigment.MELANISTIC.translationKey());
        return Stream.of(name(Part.BODY, body), name(Part.MEMBRANE, wings)).distinct().toList();
    }
    private static String name(Part part, int rgb) {
        return Arrays.stream(WyvernDye.values()).filter(dye -> dye.fits(part)).min(Comparator.comparingDouble(dye -> Oklab.apart(dye.colour(part), rgb))).orElseThrow().translationKey();
    }

    /** What most of them have, null being a scale that keeps none; of as many, what comes first. */
    @Nullable public static ScaleColours most(List<ScaleColours> scales) {
        Map<ScaleColours, Integer> count = new LinkedHashMap<>();
        for (ScaleColours scale : scales) count.merge(scale, 1, Integer::sum);
        ScaleColours most = null;
        int many = 0;
        for (var each : count.entrySet()) if (each.getValue() > many) {
            most = each.getKey();
            many = each.getValue();
        }
        return most;
    }
}
