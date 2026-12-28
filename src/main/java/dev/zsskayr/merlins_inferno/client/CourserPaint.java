package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.courser.CourserAge.Stage;
import dev.zsskayr.merlins_inferno.entity.courser.CourserCoat;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye.Part;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import net.minecraft.resources.ResourceLocation;

/**
 * Paints a Courser's texture in its own colours, for its age. The map of its breed and sex, textures/entity/courser/&lt;breed&gt;_&lt;sex&gt;.png,
 * tells for every texel its region (red, 20 each) and its shade (green, 127.5 the colour itself); beside it, {@code _age}: the spots of the
 * smallest (red) and of a half-grown one (green), and how far the muzzle of an old one fades (blue).
 */
public final class CourserPaint {
    private static final int EYES = 5, TEETH = 6, MOUTH = 7;
    /** What each region is without its colours. */
    private static final Pigment.Part[] IS = {Pigment.Part.BODY, Pigment.Part.BELLY, Pigment.Part.MARKS, Pigment.Part.HORN, Pigment.Part.BODY, Pigment.Part.EYES, Pigment.Part.TEETH, Pigment.Part.MOUTH,
            Pigment.Part.MARKS, Pigment.Part.HORN, Pigment.Part.HORN, Pigment.Part.BARE};
    private static final int TOOTH = 0xefe3c4, GUMS = 0x6e2a24, NOSE = 0x2b2622, FADED = 0xd8d4c8, SHANK = 0x5a5148;
    /** What the lights of any colour go towards. */
    private static final double[] WARM = {1, .93, .80};

    private CourserPaint() {}

    /** The three ways that age marks a coat, and none. */
    private enum Marks {
        YOUNG, HALF, NONE, OLD;
        static Marks of(Stage stage) {
            return switch (stage) { case BABY, CHILD -> YOUNG; case TEEN -> HALF; case SENIOR -> OLD; default -> NONE; };
        }
    }

    public static ResourceLocation body(CourserCoat coat, boolean female, Stage stage) {
        Marks marks = Marks.of(stage);
        String of = coat.breed.id() + (female ? "_female" : "_male");
        return CoatPaint.painted("courser/" + coat.look() + (female ? "/f_" : "/m_") + marks.name().toLowerCase(java.util.Locale.ROOT),
                () -> paint(CoatPaint.read("entity/courser/" + of), CoatPaint.read("entity/courser/" + of + "_age"), colours(coat), marks.ordinal(), coat.pigment()));
    }

    // ---- the painting itself, on plain ARGB

    /** The colour of every region. Legs are the coat, darker; the claws and the end of the tail go with the feathers, but on a coat as it was drawn they are of its horns' colour. */
    static double[][] colours(CourserCoat coat) {
        CourserDye feathers = coat.shown(Part.FEATHERS);
        double[] own = unit(coat.shown(Part.COAT).colour(Part.COAT)), shank = unit(SHANK), leg = new double[3];
        for (int i = 0; i < 3; i++) leg[i] = Math.min(1, own[i] * .72 + shank[i] * .10);
        double[] claws = unit(feathers.first == null ? feathers.tips() : feathers.first.colour(Part.HORNS)), horns = unit(coat.shown(Part.HORNS).colour(Part.HORNS));
        return new double[][]{own, unit(coat.shown(Part.BELLY).colour(Part.BELLY)), unit(feathers.colour(Part.FEATHERS)), horns, leg, unit(coat.shown(Part.EYES).colour(Part.EYES)), unit(TOOTH), unit(GUMS),
                unit(feathers.tips()), claws, claws, unit(NOSE)};
    }
    static int[][] paint(int[][] map, int[][] age, double[][] colours, int marks, Pigment pigment) {
        int[][] out = new int[map.length][map[0].length];
        double[] belly = colours[1], faded = unit(FADED);
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x];
            if (m >>> 24 == 0) continue;
            int region = Math.min(IS.length - 1, (m >> 16 & 255) / 20), a = y < age.length && x < age[y].length ? age[y][x] : 0;
            double shade = (m >> 8 & 255) / 127.5;
            double[] c = shade(colours[region], shade);
            boolean spot = marks == 0 ? (a >> 16 & 255) > 127 : marks == 1 && (a >> 8 & 255) > 127;
            double fades = marks == 3 ? (a & 255) / 255.0 * .30 : 0;
            for (int i = 0; i < 3; i++) c[i] = spot ? c[i] * .25 + belly[i] * .7875 : c[i] * (1 - fades) + faded[i] * fades;
            out[y][x] = pigment == Pigment.OWN ? CoatPaint.argb(c[0], c[1], c[2]) : CoatPaint.argb(turned(c, spot ? 1 : region, shade, pigment));
        }
        return out;
    }
    private static double[] shade(double[] c, double s) {
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) out[i] = Math.clamp(s <= 1 ? c[i] * s : c[i] + (c[i] * .45 + WARM[i] * .55 - c[i]) * (s - 1), 0, 1);
        return out;
    }
    private static double[] turned(double[] rgb, int region, double shade, Pigment pigment) {
        double[] c = Oklab.of(CoatPaint.argb(rgb[0], rgb[1], rgb[2]) & 0xffffff);
        double at = Math.min(1, shade / 1.7);
        boolean albino = pigment == Pigment.ALBINO;
        return switch (region) {
            case TEETH -> HydePaint.tooth(c, pigment);
            // the pupil is only the eye at its darkest
            case EYES -> albino ? new double[]{.30 + .50 * at, .150 - .05 * at, .050 - .02 * at} : c;
            case MOUTH -> albino ? new double[]{c[0] * .6 + .42, .055, .020} : new double[]{c[0] * .5 + .02, .010, 0};
            default -> pigment.of(c, at, IS[region]);
        };
    }
    private static double[] unit(int rgb) { return new double[]{(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0}; }
}
