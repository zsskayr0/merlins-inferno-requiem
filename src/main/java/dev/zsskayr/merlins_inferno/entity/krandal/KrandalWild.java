package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye.Part;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * The colours one is born with in the wild: a first coat, whole, or one that comes from it. The hide wanders off that
 * coat's own; every other part keeps the distance it has from the hide there, so that what is a shade darker, paler or
 * warmer on the first coat stays so. As in the approved preview, merlins_inferno_docs/docs/krandal/colours/v02.
 */
public final class KrandalWild {
    /** How often it is a first coat whole, how close the others keep to one, and how often its markings are any. */
    private static final double WHOLE = .2, NEAR = .6, ANY_MARKINGS = .2;
    private static final KrandalVariant[] FIRST = KrandalVariant.values();

    private KrandalWild() {}

    public static KrandalCoat roll(RandomSource random) {
        KrandalVariant base = FIRST[random.nextInt(FIRST.length)];
        KrandalCoat coat = random.nextDouble() < WHOLE ? KrandalCoat.of(base) : from(base, null, random);
        return coat.with(dev.zsskayr.merlins_inferno.entity.creature.Melanin.wild(random));
    }

    /** One with that hide, out of the first coat that is nearest to it. */
    static KrandalCoat with(KrandalDye hide, RandomSource random) {
        KrandalVariant base = FIRST[0];
        double[] colour = hide.lab(Part.HIDE);
        for (KrandalVariant other : FIRST)
            if (apart(colour, KrandalDye.of(other).lab(Part.HIDE)) < apart(colour, KrandalDye.of(base).lab(Part.HIDE))) base = other;
        return from(base, hide, random);
    }

    private static KrandalCoat from(KrandalVariant base, KrandalDye hide, RandomSource random) {
        KrandalDye[][] genes = new KrandalDye[Part.values().length][];
        KrandalVariant a = markings(base, random), b = markings(base, random);
        for (Part part : Part.values()) {
            KrandalDye top = part == Part.HIDE && hide != null ? hide : gene(part, base, hide, null, random);
            if (part == Part.HIDE) hide = top;
            genes[part.ordinal()] = new KrandalDye[]{top, random.nextBoolean() ? top : gene(part, base, hide, top, random)};
        }
        return new KrandalCoat(a, b, genes, dev.zsskayr.merlins_inferno.entity.creature.Melanin.NONE);
    }
    private static KrandalVariant markings(KrandalVariant base, RandomSource random) {
        return random.nextDouble() >= ANY_MARKINGS ? base.markings() : random.nextBoolean() ? KrandalVariant.MIRE : KrandalVariant.TERRACOTTA;
    }

    /** {@code over}: the one it is to be hidden under, or null. */
    private static KrandalDye gene(Part part, KrandalVariant base, KrandalDye hide, KrandalDye over, RandomSource random) {
        KrandalDye own = KrandalDye.of(base);
        List<KrandalDye> all = new ArrayList<>(KrandalDye.of(part));
        all.add(own);
        if (over != null) all.removeIf(dye -> !over.covers(dye, part));
        double[] aim = own.lab(part), weight = new double[all.size()];
        if (part != Part.HIDE) {
            double[] is = hide.lab(Part.HIDE), was = own.lab(Part.HIDE);
            double much = part == Part.CLAWS || part == Part.WEBS ? .5 : .9;
            for (int i = 0; i < 3; i++) aim[i] += (is[i] - was[i]) * much;
        }
        double total = 0;
        for (int i = 0; i < weight.length; i++) total += weight[i] = weight(part, all.get(i), aim);
        double left = random.nextDouble() * total;
        for (int i = 0; i < weight.length - 1; i++) if ((left -= weight[i]) <= 0) return all.get(i);
        return all.getLast();
    }
    private static double weight(Part part, KrandalDye dye, double[] aim) {
        if (part == Part.EYES) return dye.first != null ? 4 : dye.common(part) ? 1 : .3;
        double[] c = dye.lab(part);
        double far = apart(c, aim), wide = .035 + .05 * (1 - NEAR), often = dye.first != null ? 1.6 : dye.rare() ? .05 : 1;
        if (part == Part.HIDE) {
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
