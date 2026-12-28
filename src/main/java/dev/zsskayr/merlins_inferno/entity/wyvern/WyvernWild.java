package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.util.RandomSource;

/**
 * The colours one is born with in the wild. The body first, then what suits it: any colour may come on any species, but
 * each has those it is likelier to have. As in the approved preview, merlins_inferno_docs/docs/wyvern/colours/v01.
 */
public final class WyvernWild {
    /** Of a hundred: a colour that is common in its species, any other natural one; the rest are the rare ones. */
    private static final double OWN = 50, NATURAL = 47;
    /** How often a part is chosen to go with the body, and how often it carries nothing but what it shows. */
    private static final double MATCHED = .88, PURE = .35;

    private static final Map<WyvernSpecies, Map<Part, List<WyvernDye>>> COMMON = Map.of(
            WyvernSpecies.SOLSTICE, Map.of(
                    Part.BODY, List.of(CHARCOAL, JET, UMBER, WINE, RUST, ASH, COPPER), Part.BELLY, List.of(BONE, IVORY, ASH, TAWNY),
                    Part.MEMBRANE, List.of(BLOOD, WINE, RUST, UMBER, CHARCOAL), Part.HORN, List.of(CHARCOAL, JET, UMBER, BONE),
                    Part.MARKS, List.of(JET, UMBER, CHESTNUT, RUST), Part.EYES, List.of(AMBER_EYES, EMBER_EYES, GOLD_EYES)),
            WyvernSpecies.TEMPEST, Map.of(
                    Part.BODY, List.of(RUST, CHESTNUT, WINE, BLOOD, UMBER, SLATE), Part.BELLY, List.of(BONE, IVORY, ASH, TAWNY),
                    Part.MEMBRANE, List.of(COPPER, RUST, BLOOD, CHESTNUT), Part.HORN, List.of(UMBER, CHARCOAL, TAWNY, BONE),
                    Part.MARKS, List.of(JET, WINE, UMBER, CHARCOAL), Part.TAIL, List.of(BLOOD, WINE, RUST),
                    Part.EYES, List.of(GOLD_EYES, AMBER_EYES, BLUE_EYES)),
            WyvernSpecies.BOREAL, Map.of(
                    Part.BODY, List.of(SLATE, CHARCOAL, STORM, MIDNIGHT, ASH, SILVER), Part.BELLY, List.of(IVORY, BONE, SILVER, ASH),
                    Part.MEMBRANE, List.of(MIDNIGHT, TEAL, STORM, PLUM), Part.HORN, List.of(BONE, IVORY, CHARCOAL),
                    Part.MARKS, List.of(JET, MIDNIGHT, CHARCOAL), Part.EYES, List.of(BLUE_EYES, SILVER_EYES, GREEN_EYES)),
            WyvernSpecies.VERDANT, Map.of(
                    Part.BODY, List.of(MOSS, PINE, SAGE, OLIVE, TEAL, UMBER), Part.BELLY, List.of(BONE, IVORY, SAGE, TAWNY),
                    Part.MEMBRANE, List.of(ROSEWOOD, PLUM, WINE, MOSS), Part.HORN, List.of(BONE, UMBER, IVORY),
                    Part.MARKS, List.of(MOSS, UMBER, MIDNIGHT), Part.EYES, List.of(GOLD_EYES, AMBER_EYES, GREEN_EYES, SILVER_EYES)));

    private WyvernWild() {}

    public static WyvernCoat roll(WyvernSpecies species, RandomSource random) {
        List<Part> parts = WyvernCoat.parts(species);
        WyvernDye[][] genes = new WyvernDye[parts.size()][];
        for (int i = 0; i < genes.length; i++) {
            WyvernDye body = i == 0 ? null : genes[0][0], top = gene(species, parts.get(i), body, null, random);
            genes[i] = new WyvernDye[]{top, random.nextDouble() < PURE ? top : gene(species, parts.get(i), body, top, random)};
        }
        return new WyvernCoat(species, genes, dev.zsskayr.merlins_inferno.entity.creature.Melanin.wild(random));
    }

    /** Any that one of them may have there, its body being that. */
    static WyvernDye any(WyvernSpecies species, Part part, WyvernDye body, RandomSource random) { return gene(species, part, body, null, random); }
    /** {@code over}: the one it is to be hidden under, or null. */
    private static WyvernDye gene(WyvernSpecies species, Part part, WyvernDye body, WyvernDye over, RandomSource random) {
        List<WyvernDye> usual = COMMON.get(species).get(part), all = of(part).stream().filter(d -> over == null || over.covers(d)).toList();
        double tier = random.nextDouble() * 100;
        List<WyvernDye> from = all.stream().filter(d -> tier < OWN ? !d.rare() && usual.contains(d) : tier < OWN + NATURAL ? !d.rare() && !usual.contains(d) : d.rare()).toList();
        if (from.isEmpty()) from = all;
        if (from.isEmpty()) return over;
        if (body == null || part == Part.EYES || random.nextDouble() >= MATCHED) return from.get(random.nextInt(from.size()));
        // when nothing of that group suits the body, it is looked for in the whole table
        ToDoubleFunction<WyvernDye> fit = d -> suits(part, d, body);
        if (from.stream().noneMatch(d -> fit.applyAsDouble(d) > .3)) {
            List<WyvernDye> natural = all.stream().filter(d -> !d.rare()).toList();
            from = natural.stream().anyMatch(d -> fit.applyAsDouble(d) > .3) ? natural : all;
        }
        double[] weight = from.stream().mapToDouble(d -> Math.pow(fit.applyAsDouble(d), 1.5) + 1e-6).toArray();
        double left = random.nextDouble() * Arrays.stream(weight).sum();
        for (int i = 0; i < weight.length; i++) if ((left -= weight[i]) <= 0) return from.get(i);
        return from.getLast();
    }

    /** How well a colour goes there with that body, 0 to 1. */
    static double suits(Part part, WyvernDye dye, WyvernDye body) {
        double[] c = LAB[dye.ordinal()], o = LAB[body.ordinal()];
        double much = Math.hypot(c[1], c[2]), own = Math.hypot(o[1], o[2]), far = Math.hypot(c[1] - o[1], c[2] - o[2]), over = c[0] - o[0];
        return switch (part) {
            case BELLY -> bell(over, .22, .17) * bell(far, 0, .075);
            case MARKS -> Math.max(bell(over, -.18, .12) * bell(far, 0, .08), o[0] < .36 ? bell(over, .14, .1) * bell(far, 0, .07) : 0);
            case HORN -> bell(much, 0, .06) * (Math.abs(over) > .1 ? 1 : .35);
            case MEMBRANE -> Math.max(bell(far, 0, .09) * (Math.abs(over) > .05 ? 1 : .5), own < .035 ? .8 * bell(c[0], .42, .16) : 0);
            case TAIL -> bell(c[0], .4, .15) * (.3 + .7 * Math.min(1, much / .1));
            default -> 1;
        };
    }
    private static double bell(double value, double middle, double wide) { return Math.exp(-(value - middle) * (value - middle) / (wide * wide)); }

    /** Every colour in OKLab, where as far is as different to the eye. */
    private static final double[][] LAB = Arrays.stream(WyvernDye.values()).map(d -> lab(d.colour(Part.BODY))).toArray(double[][]::new);
    private static double[] lab(int rgb) {
        double r = linear(rgb >> 16), g = linear(rgb >> 8 & 255), b = linear(rgb & 255);
        double l = Math.cbrt(.4122 * r + .5363 * g + .0515 * b), m = Math.cbrt(.2119 * r + .6807 * g + .1074 * b), s = Math.cbrt(.0883 * r + .2817 * g + .63 * b);
        return new double[]{.2105 * l + .7936 * m - .0041 * s, 1.978 * l - 2.4286 * m + .4506 * s, .0259 * l + .7828 * m - .8087 * s};
    }
    private static double linear(int part) {
        double c = part / 255.0;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }
}
