package dev.zsskayr.merlins_inferno.entity.krandal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye.Part;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/** The two colours a scute keeps of its Krandal, its hide's and its plates', and a shield of the scutes it is made of. */
public record ScuteColours(int hide, int plates) {
    /** Those of one without its own colours, whatever they would have been. */
    static final ScuteColours ALBINO = new ScuteColours(0xD4D0CC, 0xC2BDB9), MELANISTIC = new ScuteColours(0x131415, 0x0E0E10);
    /** Those of a scute or a shield that keeps none. */
    public static final ScuteColours PLAIN = own(KrandalCoat.of(KrandalVariant.BLIGHT));

    public static final Codec<ScuteColours> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("hide").forGetter(ScuteColours::hide),
            Codec.INT.fieldOf("plates").forGetter(ScuteColours::plates)).apply(i, ScuteColours::new));
    public static final StreamCodec<ByteBuf, ScuteColours> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ScuteColours::hide, ByteBufCodecs.INT, ScuteColours::plates, ScuteColours::new);

    /** Null for one in the Blight's: its scutes stack with those that keep no colours. */
    @Nullable public static ScuteColours of(KrandalCoat coat) {
        return switch (coat.pigment()) {
            case ALBINO -> ALBINO;
            case MELANISTIC -> MELANISTIC;
            case OWN -> own(coat).equals(PLAIN) ? null : own(coat);
        };
    }
    private static ScuteColours own(KrandalCoat coat) {
        return new ScuteColours(coat.shown(Part.HIDE).colour(Part.HIDE), coat.shown(Part.PLATES).colour(Part.PLATES));
    }

    /** The names of its colours, hide and plates, as translation keys. */
    public List<String> names() {
        if (equals(ALBINO)) return List.of(Pigment.ALBINO.translationKey());
        if (equals(MELANISTIC)) return List.of(Pigment.MELANISTIC.translationKey());
        return Stream.of(name(Part.HIDE, hide), name(Part.PLATES, plates)).distinct().toList();
    }
    private static String name(Part part, int rgb) {
        return Stream.concat(KrandalDye.of(part).stream(), Arrays.stream(KrandalVariant.values()).map(KrandalDye::of))
                .min(Comparator.comparingDouble(dye -> Oklab.apart(dye.colour(part), rgb))).orElseThrow().translationKey();
    }

    /** What most of them have, null being the Blight's; of as many, what comes first. */
    @Nullable public static ScuteColours most(List<ScuteColours> scutes) {
        Map<ScuteColours, Integer> count = new LinkedHashMap<>();
        for (ScuteColours scute : scutes) count.merge(scute == null ? PLAIN : scute, 1, Integer::sum);
        ScuteColours most = PLAIN;
        int many = 0;
        for (var each : count.entrySet()) if (each.getValue() > many) {
            most = each.getKey();
            many = each.getValue();
        }
        return most.equals(PLAIN) ? null : most;
    }
}
