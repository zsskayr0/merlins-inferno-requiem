package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The colours of a scale in the hand, after the wyvern that shed it. Its model (models/item/&lt;species&gt;_scale.json) is
 * built of patches of one colour each, numbered as in {@link #PATCHES}; this gives each patch its colour. As in the approved
 * preview, merlins_inferno_docs/docs/wyvern/materials/scales_final, whose to_mod.py writes the models and the patches.
 */
public final class ScalePaint {
    private ScalePaint() {}

    /** The ten tones: outline, groove, dark, middle and light of the plate; outline, dark, middle, light and brightest of the stain. How many texels each has. */
    private static final int[] TEXELS = {16, 3, 6, 11, 8, 13, 2, 17, 9, 2};
    /** Those of a scale that keeps no colours. */
    private static final Map<WyvernSpecies, int[]> PLAIN = Map.of(
            WyvernSpecies.SOLSTICE, new int[]{0x0D0B0E, 0x171317, 0x2B272C, 0x3B373D, 0x4B464D, 0x2C0C10, 0x571A1B, 0x8A231D, 0xB63A22, 0xEC7A2C},
            WyvernSpecies.TEMPEST, new int[]{0x1F0C0E, 0x33130F, 0x5C2618, 0x7A3420, 0x94462A, 0x431C10, 0x86491F, 0xB8682E, 0xD98F48, 0xF6C884},
            WyvernSpecies.VERDANT, new int[]{0x0B1614, 0x12231F, 0x213C33, 0x2D4F41, 0x3D6350, 0x32161C, 0x653638, 0x8B4D4B, 0xAB6C66, 0xD9A294},
            WyvernSpecies.BOREAL, new int[]{0x0C1220, 0x141D33, 0x26344F, 0x34476A, 0x465D82, 0x28405A, 0x5D86A3, 0x8FB4C8, 0xBCD6E0, 0xEEF7F8});
    /**
     * A tone, then how it is lit ({@code .} as it is, {@code d} in a fold, {@code n} beside one), then what of its kind lies on it,
     * {@code -} for nothing: the Solstice's embers sink into the scale, any other mark covers it.
     */
    private static final Map<WyvernSpecies, String[]> PATCHES = Map.of(
            WyvernSpecies.SOLSTICE, ("0.- 0d- 0n- 1d- 1n- 2.- 2d- 3d- 3n- 4d- 4dR 4n- 5.- 5n- 6d- 6n- 7.- 7.O "
                    + "7.Y 7d- 7n- 8.- 8.Y 8d- 8n- 8nO 9.-").split(" "),
            WyvernSpecies.TEMPEST, ("0.- 0.S 0.T 0.W 0d- 1.- 2.- 2d- 3.- 3d- 4.- 4d- 5.- 5d- 6.- 6d- 7.- 7d- "
                    + "8.- 8d- 9.-").split(" "),
            WyvernSpecies.VERDANT, ("0.- 0.D 0.F 0.L 0.M 2.- 3.- 4.- 5.- 6.- 7.- 8.- 9.-").split(" "),
            WyvernSpecies.BOREAL, ("0.- 0.I 0.J 0.K 1.- 2.- 3.- 4.- 5.- 6.- 7.- 8.- 9.-").split(" "));
    private static final Map<Character, Integer> INK = Map.ofEntries(
            Map.entry('D', 0x47611F), Map.entry('F', 0xFFE9B8), Map.entry('I', 0xF2FBFD), Map.entry('J', 0xB9E2F0), Map.entry('K', 0x7FBCD8),
            Map.entry('L', 0xB4CC5C), Map.entry('M', 0x7D9C38), Map.entry('O', 0xFF9426), Map.entry('R', 0xE0481A), Map.entry('S', 0x7FE0FF),
            Map.entry('T', 0x2F8CF0), Map.entry('W', 0xFFFFFF), Map.entry('Y', 0xFFD766));
    /** How much of an ember's own colour is seen. */
    private static final double EMBER = .91;

    private record Key(WyvernSpecies species, ScaleColours colours) {}
    private static final int KEPT = 256;
    private static final Map<Key, int[]> PAINTED = new LinkedHashMap<>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, int[]> eldest) { return size() > KEPT; }
    };

    /** The colour of a patch, opaque. {@code colours}: null for a scale that keeps none. */
    public static synchronized int of(WyvernSpecies species, ScaleColours colours, int patch) {
        int[] all = PAINTED.computeIfAbsent(new Key(species, colours), k -> paint(k.species, k.colours));
        return patch >= 0 && patch < all.length ? all[patch] : -1;
    }

    static int[] paint(WyvernSpecies species, ScaleColours colours) {
        int[] tones = tones(species, colours);
        String[] patches = PATCHES.get(species);
        double middle = 0;
        int texels = 0;
        for (int i = 0; i < tones.length; i++) {
            middle += Oklab.of(tones[i])[0] * TEXELS[i];
            texels += TEXELS[i];
        }
        middle /= texels;
        int[] out = new int[patches.length];
        for (int i = 0; i < out.length; i++) {
            int tone = tones[patches[i].charAt(0) - '0'];
            char lit = patches[i].charAt(1), ink = patches[i].charAt(2);
            if (species == WyvernSpecies.SOLSTICE) tone = lit(tone, middle, 1.15, 1.08, lit == 'd' ? .6 : lit == 'n' ? .96 : 1, lit == 'd' ? .92 : 1);
            if (species == WyvernSpecies.TEMPEST) tone = lit(tone, middle, 1.2, 1.1, lit == 'd' ? .5 : 1, lit == 'd' ? .8 : 1);
            if (ink != '-') tone = species == WyvernSpecies.SOLSTICE ? mix(tone, INK.get(ink), EMBER) : INK.get(ink);
            out[i] = 0xFF000000 | tone;
        }
        return out;
    }

    /** The ten tones of a scale; {@code colours}: null for one that keeps none. */
    static int[] tones(WyvernSpecies species, ScaleColours colours) {
        return colours == null ? PLAIN.get(species) : tones(Oklab.of(colours.body()), Oklab.of(colours.wings()));
    }
    /** Ten tones out of two colours. */
    private static int[] tones(double[] plate, double[] stain) {
        double p = Math.clamp(plate[0], .27, .80), a = plate[1], b = plate[2], s = Math.clamp(stain[0], .29, .76), u = stain[1], v = stain[2];
        // the stain is never lost against the plate
        if (Math.sqrt((s - p) * (s - p) + (u - a) * (u - a) + (v - b) * (v - b)) < .12) s = p > .62 || p > .42 && s < p - .02 ? p - .13 : p + .10;
        double warm = u > 0 ? Math.min(1, Math.hypot(u, v) / .08) : 0; // reds burn towards orange as they lighten
        return new int[]{rgb(p * .43, a * .6, b * .6), rgb(p * .58, a * .75, b * .75), rgb(p * .82, a * .9, b * .9), rgb(p, a, b), rgb(p + .07, a * 1.05, b * 1.05),
                rgb(s * .52, u * .5, v * .5), rgb(s * .78, u * .8, v * .8), rgb(s * 1.04, u * 1.05, v * 1.05),
                rgb(s + .13, u * 1.1, v * 1.1 + .02 * warm), rgb(Math.min(.97, s + .27), u * .95, v * .95 + .05 * warm)};
    }
    /** That tone drawn away from the middle of its scale, and what a fold leaves of its light and of its colour. */
    private static int lit(int tone, double middle, double contrast, double strong, double light, double colour) {
        double[] c = Oklab.of(tone);
        return rgb(Math.clamp(middle + (c[0] - middle) * contrast, .08, .98) * light, c[1] * strong * colour, c[2] * strong * colour);
    }
    private static int mix(int under, int over, double much) {
        double[] a = Oklab.of(under), b = Oklab.of(over);
        return rgb(a[0] + (b[0] - a[0]) * much, a[1] + (b[1] - a[1]) * much, a[2] + (b[2] - a[2]) * much);
    }
    static int rgb(double light, double a, double b) {
        double[] c = Oklab.rgb(new double[]{light, a, b});
        return (int) Math.round(c[0] * 255) << 16 | (int) Math.round(c[1] * 255) << 8 | (int) Math.round(c[2] * 255);
    }
}
