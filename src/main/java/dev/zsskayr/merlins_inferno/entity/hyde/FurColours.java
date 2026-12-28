package dev.zsskayr.merlins_inferno.entity.hyde;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.Part;
import io.netty.buffer.ByteBuf;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

/**
 * The colours a tuft of fur keeps of its Hyde: its coat's four tones, from the deepest shadow to the lightest hair, and that of
 * the tips, which is its belly's where the belly is lighter than the coat. Nothing else, so that alike tufts stack.
 */
public record FurColours(int shadow, int under, int coat, int light, int tips) {
    /** Those of a tuft that keeps none. */
    public static final FurColours PLAIN = own(HydeCoat.of(HydePhenotype.BASALT));
    /** Those of one without its own colours, whatever they would have been. */
    static final FurColours ALBINO = without(Pigment.ALBINO), MELANISTIC = without(Pigment.MELANISTIC);

    public static final Codec<FurColours> CODEC = Codec.INT.listOf().comapFlatMap(
            all -> all.size() == 5 ? DataResult.success(of(all)) : DataResult.error(() -> "A tuft has five colours, not " + all.size()), FurColours::list);
    public static final StreamCodec<ByteBuf, FurColours> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.INT, FurColours::shadow, ByteBufCodecs.INT, FurColours::under,
            ByteBufCodecs.INT, FurColours::coat, ByteBufCodecs.INT, FurColours::light, ByteBufCodecs.INT, FurColours::tips, FurColours::new);

    private static FurColours of(List<Integer> all) { return new FurColours(all.get(0), all.get(1), all.get(2), all.get(3), all.get(4)); }
    public List<Integer> list() { return List.of(shadow, under, coat, light, tips); }

    private static final Map<FurColours, String> NAMES = new ConcurrentHashMap<>();
    /** The name of the coat it is of, whatever its shade, as a translation key. */
    public String name() {
        FurColours hair = new FurColours(shadow, under, coat, light, light);
        if (hair.equals(ALBINO)) return Pigment.ALBINO.translationKey();
        if (hair.equals(MELANISTIC)) return Pigment.MELANISTIC.translationKey();
        if (NAMES.size() > 512) NAMES.clear();
        return NAMES.computeIfAbsent(hair, FurColours::named);
    }
    private static String named(FurColours hair) {
        HydePhenotype nearest = HydePhenotype.BASALT;
        double least = Double.MAX_VALUE;
        for (HydePhenotype kind : HydePhenotype.values()) for (int shade = -100; shade <= 100; shade++) {
            double far = Oklab.apart(shaded(kind.tone(2), shade), hair.coat) + Oklab.apart(shaded(kind.tone(3), shade), hair.light);
            if (far < least) {
                least = far;
                nearest = kind;
            }
        }
        return nearest.translationKey();
    }

    /** As a pelt keeps them: without the belly's, which it does not show, so that alike pelts stack. Null for the plain one. */
    @Nullable public static FurColours pelt(@Nullable FurColours fur) {
        if (fur == null) return null;
        FurColours pelt = new FurColours(fur.shadow, fur.under, fur.coat, fur.light, fur.light);
        return pelt.equals(PLAIN) ? null : pelt;
    }
    /** What a pelt made of these tufts has: what most of them have, null being the plain one's; of as many, what comes first. */
    @Nullable public static FurColours most(List<FurColours> tufts) {
        Map<FurColours, Integer> count = new LinkedHashMap<>();
        for (FurColours tuft : tufts) count.merge(pelt(tuft) instanceof FurColours pelt ? pelt : PLAIN, 1, Integer::sum);
        FurColours most = PLAIN;
        int many = 0;
        for (var each : count.entrySet()) if (each.getValue() > many) {
            most = each.getKey();
            many = each.getValue();
        }
        return pelt(most);
    }

    /** Null for one that is plain: its fur stacks with that which keeps no colours. */
    @Nullable public static FurColours of(HydeCoat coat) {
        return switch (coat.pigment()) {
            case ALBINO -> ALBINO;
            case MELANISTIC -> MELANISTIC;
            case OWN -> own(coat).equals(PLAIN) ? null : own(coat);
        };
    }
    private static FurColours own(HydeCoat coat) {
        int[] hair = new int[4];
        for (int i = 0; i < 4; i++) hair[i] = shaded(coat.coat.tone(i), coat.shade);
        int belly = shaded(coat.tone(Part.BELLY).rgb(), coat.shade);
        return new FurColours(hair[0], hair[1], hair[2], hair[3], Oklab.of(belly)[0] > Oklab.of(hair[3])[0] ? belly : hair[3]);
    }
    private static int shaded(int rgb, int shade) { return shade == 0 ? rgb : packed(HydeCoat.tint(Oklab.of(rgb), shade / 100.0)); }
    private static FurColours without(Pigment pigment) {
        int[] hair = new int[4];
        for (int i = 0; i < 4; i++) hair[i] = packed(pigment.of(Oklab.of(HydePhenotype.BASALT.tone(i)), i / 3.0, Pigment.Part.BODY));
        return new FurColours(hair[0], hair[1], hair[2], hair[3], hair[3]);
    }
    private static int packed(double[] lab) {
        double[] c = Oklab.rgb(lab);
        return (int) (c[0] * 255 + .5) << 16 | (int) (c[1] * 255 + .5) << 8 | (int) (c[2] * 255 + .5);
    }
}
