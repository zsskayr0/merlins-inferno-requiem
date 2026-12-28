package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.courser.CourserDye.Part;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * The colours one is born with in the wild: a first coat, whole, or one that comes from it. The coat wanders off that
 * coat's own; every other part keeps the distance it has from the coat there, so that what is a shade darker, paler or
 * warmer on the first coat stays so.
 */
public final class CourserWild {
    /** How often it is a first coat whole, how close the others keep to one, and how often it carries another breed. */
    private static final double WHOLE = .2, NEAR = .6, STRAY = .12;
    private static final CourserKind[] FIRST = CourserKind.values();

    private CourserWild() {}

    public static CourserCoat roll(RandomSource random) { return roll(FIRST[random.nextInt(FIRST.length)], random); }
    /** One of a breed; what it carries may be of another. */
    public static CourserCoat roll(CourserKind base, RandomSource random) {
        CourserCoat coat = random.nextDouble() < WHOLE ? CourserCoat.of(base) : from(base, null, random);
        return coat.with(dev.zsskayr.merlins_inferno.entity.creature.Melanin.wild(random));
    }

    /** One with that hide, out of the first coat that is nearest to it. */
    static CourserCoat with(CourserDye hide, RandomSource random) {
        CourserKind base = FIRST[0];
        double[] colour = hide.lab(Part.COAT);
        for (CourserKind other : FIRST)
            if (apart(colour, CourserDye.of(other).lab(Part.COAT)) < apart(colour, CourserDye.of(base).lab(Part.COAT))) base = other;
        return from(base, hide, random);
    }

    private static CourserCoat from(CourserKind base, CourserDye hide, RandomSource random) {
        CourserDye[][] genes = new CourserDye[Part.values().length][];
        CourserKind other = random.nextDouble() < STRAY ? FIRST[random.nextInt(FIRST.length)] : base;
        for (Part part : Part.values()) {
            CourserDye top = part == Part.COAT && hide != null ? hide : gene(part, base, hide, null, random);
            if (part == Part.COAT) hide = top;
            genes[part.ordinal()] = new CourserDye[]{top, random.nextBoolean() ? top : gene(part, base, hide, top, random)};
        }
        return new CourserCoat(base, other, genes, dev.zsskayr.merlins_inferno.entity.creature.Melanin.NONE);
    }
    /** {@code over}: the one it is to be hidden under, or null. */
    private static CourserDye gene(Part part, CourserKind base, CourserDye hide, CourserDye over, RandomSource random) {
        CourserDye own = CourserDye.of(base);
        List<CourserDye> all = new ArrayList<>(CourserDye.of(part));
        all.add(own);
        if (over != null) all.removeIf(dye -> !over.covers(dye, part));
        double[] aim = own.lab(part), weight = new double[all.size()];
        if (part != Part.COAT) {
            double[] is = hide.lab(Part.COAT), was = own.lab(Part.COAT);
            double much = part == Part.HORNS ? .3 : .8;
            for (int i = 0; i < 3; i++) aim[i] += (is[i] - was[i]) * much;
        }
        double total = 0;
        for (int i = 0; i < weight.length; i++) total += weight[i] = weight(part, all.get(i), aim);
        double left = random.nextDouble() * total;
        for (int i = 0; i < weight.length - 1; i++) if ((left -= weight[i]) <= 0) return all.get(i);
        return all.getLast();
    }
    private static double weight(Part part, CourserDye dye, double[] aim) {
        if (part == Part.EYES) return dye.first != null ? 4 : dye.common(part) ? 1 : .3;
        double[] c = dye.lab(part);
        double far = apart(c, aim), wide = .035 + .05 * (1 - NEAR), often = dye.first != null ? 1.6 : dye.rare() ? .05 : 1;
        if (part == Part.COAT) {
            // another hue tells more on it than another lightness
            far *= 1 + .6 * Math.min(1, Math.hypot(c[1] - aim[1], c[2] - aim[2]) / .05);
            wide = .04 + .11 * (1 - NEAR);
            if (dye.first != null) often = .5 + NEAR;
        }
        return Math.exp(-(far / wide) * (far / wide)) * often + 1e-9;
    }
    private static double apart(double[] a, double[] b) {
        double light = (a[0] - b[0]) * .8, red = (a[1] - b[1]) * 1.25, yellow = (a[2] - b[2]) * 1.25;
        return Math.sqrt(light * light + red * red + yellow * yellow);
    }
}
