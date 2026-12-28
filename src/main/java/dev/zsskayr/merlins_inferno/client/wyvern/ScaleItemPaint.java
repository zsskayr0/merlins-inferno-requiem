package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * The colours of what is made of each wyvern's scales, after the wyvern they came from: the body's runs into the wings',
 * so each texel is a patch of its own. What is of another material keeps its texture. As in the approved previews,
 * merlins_inferno_docs/docs/wyvern/materials/scale_items_final, whose to_mod.py writes the models and the tables below.
 *
 * <p>A patch is {@code y * 16 + x}, plus {@link #STATE} for each state that is not the full, tempered one: {@link #UNLIT},
 * then the {@link #heat} of the flask, or how full the fan and the orb are, from empty to nearly full.
 */
public final class ScaleItemPaint {
    private ScaleItemPaint() {}

    /** How far apart the same texel is in two states. */
    static final int STATE = 256;
    /** What no wyvern has breathed on yet. */
    static final int UNLIT = STATE;

    /** To add to the patch of an Ember Flask whose glass is that hot: 1 warm, 2 hot, 3 incandescent. */
    public static int heat(int stage) { return stage <= 0 ? 0 : (Math.min(stage, 3) + 1) * STATE; }

    /** The orb, row by row: {@code 1} its outline, {@code 2} its rim, a letter the edge of the glass, by its tone in {@link #ICE}. */
    static final String[] ORB = {
            "................",
            "......1111......",
            "....11222211....",
            "...122caaa221...",
            "..12ec....ag21..",
            "..12c......a21..",
            ".12c........g21.",
            ".12a........c21.",
            ".12a........c21.",
            ".12a........e21.",
            "..12a......e21..",
            "..12bc....eh21..",
            "...122chhh221...",
            "....11222211....",
            "......1111......",
            "................"};
    private static final int[] ICE = {0x050B18, 0x0D1D3A, 0x173A6B, 0x2566A3, 0x3C97CC, 0x72D3F0, 0xB4EFFB, 0xFFFFFF};
    /** Its middle and half its width, in texels. */
    private static final double MIDDLE_X = 7.5, MIDDLE_Y = 7.5, HALF = 6.5;

    /** The flask's glass, and what is seen through it where there is no ember, row by row: a letter for its tone in {@link #GLASS}, from its outline to its brightest. */
    static final String[] FLASK = {
            "................",
            "................",
            "................",
            ".....cdcc.......",
            "...ccefebdc.....",
            "..cedfffcbdb....",
            ".cedffffbfbca...",
            ".decffdcffbab...",
            "dfbffffbfffda...",
            "ceffcdffffcda...",
            "bdbbbcffffcea...",
            ".bcbdffffcda....",
            ".bdfffbbfceb....",
            "..addffcefc.....",
            "...aadeebd......",
            ".....aaa........"};
    /** What the glass turns to as it heats. */
    private static final int[] FIRE = {0x5A1A0C, 0xB5300F, 0xF0641C, 0xFFA02E, 0xFFDC73, 0xFFF8DC};
    /** How far up the tones of a scale each is. */
    private static final double[] GLASS = {.15, 1.2, 2.2, 3.2, 3.95, .55};

    /** The fan's scales, row by row: a letter for their tone in {@link #BLADES}. */
    static final String[] FAN = {
            "................",
            "........ccccc...",
            "....c.cchctptc..",
            "....tcttpttpttc.",
            "....tpttptptppc.",
            "....tptphtpphcc.",
            ".....htphpphtpc.",
            ".....hphpphppha.",
            "..b.....phhhha..",
            ".bl.....hhttppc.",
            ".bm......ppphca.",
            "bsdk............",
            "bordieb.........",
            ".bjqbb..........",
            "..bb............",
            "................"};
    /** The same while it is not full, from shut to nearly open. */
    static final String[][] FAN_STEPS = {
            {
                "................",
                "................",
                "...........cc...",
                "..........csc...",
                "..........qc....",
                "..........j.....",
                ".........n......",
                "........g.......",
                "..b....k........",
                ".bl...f.........",
                ".bm.............",
                "bsdk............",
                "bordieb.........",
                ".bjqbb..........",
                "..bb............",
                "................"},
            {
                "................",
                "................",
                "........cccccc..",
                "........hccppc..",
                "........tpphpa..",
                ".......ptthpaa..",
                ".......thhhpc...",
                "......hhht......",
                "..b...hh........",
                ".bl..h..........",
                ".bm.............",
                "bsdk............",
                "bordieb.........",
                ".bjqbb..........",
                "..bb............",
                "................"},
            {
                "................",
                ".......cc..cc...",
                ".......hhccptc..",
                ".......ccptptc..",
                ".......tttpthc..",
                "......pthtphpa..",
                "......hphphpac..",
                "......phphhtpc..",
                "..b...hhhh......",
                ".bl.............",
                ".bm.............",
                "bsdk............",
                "bordieb.........",
                ".bjqbb..........",
                "..bb............",
                "................"},
            {
                "................",
                ".....cccccccc...",
                ".....ccchctptc..",
                ".....tttpttpttc.",
                ".....pttptptppc.",
                ".....ptphtpphcc.",
                ".....htphpphtpc.",
                ".....h.hpphpphc.",
                "..b.....phhhhpc.",
                ".bl....hhhtphca.",
                ".bm.............",
                "bsdk............",
                "bordieb.........",
                ".bjqbb..........",
                "..bb............",
                "................"}};
    private static final double[] BLADES = {.1, .3, .7, 1.3, 1.5, 1.6, 1.7, 1.9, 2, 2.2, 2.3, 2.4, 2.5, 2.6, 2.7, 2.9, 3.1, 3.7, 3.8, 3.9};

    /** The mantle's cloth, row by row: a letter for its tone in {@link #FOLDS}. */
    static final String[] MANTLE = {
            "................",
            "................",
            "................",
            "................",
            "................",
            "...ade.ccc.gb...",
            "...adfe...gfb...",
            "..adfef...fecb..",
            "..adfdf...fefb..",
            "..adedfe.efefb..",
            "..acedef.efeeb..",
            ".abcdbef.dfeecb.",
            ".abbcbdf.dfdecb.",
            "..aacbde.dedaa..",
            "....aaaa.aaa....",
            "................"};
    private static final double[] FOLDS = {.1, .4, 1.2, 1.6, 2.3, 3.2, 3.95};

    private record Key(WyvernSpecies species, ScaleColours colours) {}
    private static final int KEPT = 256;
    private static final Map<Key, int[]> PAINTED = new LinkedHashMap<>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, int[]> eldest) { return size() > KEPT; }
    };

    /** The colour of a patch of what is made of that species, opaque. {@code colours}: null for one that keeps none. */
    public static synchronized int of(WyvernSpecies species, ScaleColours colours, int patch) {
        if (patch < 0) return -1;
        int[] all = PAINTED.computeIfAbsent(new Key(species, colours), k -> paint(k.species, k.colours));
        return patch < all.length ? all[patch] : -1;
    }

    static int[] paint(WyvernSpecies species, ScaleColours colours) {
        int[] tones = ScalePaint.tones(species, colours);
        return switch (species) {
            case BOREAL -> states(dull(orb(tones, 0), .3), orb(tones, 4), i -> orb(tones, i), 4);
            case SOLSTICE -> {
                int[] flask = scales(tones, FLASK, GLASS, (x, y) -> ((x - 6.2) * .9 - (y - 9) * .35) / 6.4 * .75);
                yield states(dull(flask, .3), flask, i -> hot(flask, i), 3);
            }
            case TEMPEST -> states(dull(fan(tones, FAN_STEPS[0]), .3), fan(tones, FAN), i -> fan(tones, FAN_STEPS[i]), 4);
            case VERDANT -> {
                int[] mantle = scales(tones, MANTLE, FOLDS, (x, y) -> (y - 5) / 8.0 - .5); // from the shoulders down
                yield states(dull(mantle, .35), mantle, i -> mantle, 0);
            }
        };
    }
    private static int[] states(int[] unlit, int[] full, IntFunction<int[]> others, int count) {
        int[] out = Arrays.copyOf(full, (2 + count) * STATE);
        System.arraycopy(unlit, 0, out, UNLIT, STATE);
        for (int i = 0; i < count; i++) System.arraycopy(others.apply(i), 0, out, (2 + i) * STATE, STATE);
        return out;
    }
    /** Its colours asleep: flatter and nearly grey. */
    private static int[] dull(int[] colours, double grey) {
        int[] out = colours.clone();
        for (int i = 0; i < out.length; i++) if (out[i] != -1) {
            double[] c = Oklab.of(out[i] & 0xFFFFFF);
            out[i] = 0xFF000000 | ScalePaint.rgb(c[0] > .3 ? .4 + (c[0] - .44) * .72 : c[0] * .95, c[1] * grey, c[2] * grey);
        }
        return out;
    }
    /** The glass heats from the bottom up, until nothing is left of the wyvern's colours. {@code stage}: 0 warm to 2 incandescent. */
    private static int[] hot(int[] flask, int stage) {
        double[][] fire = lab(FIRE);
        int[] out = flask.clone();
        for (int i = 0; i < out.length; i++) if (out[i] != -1) {
            double low = Math.clamp((i / 16 - 3) / 11.0, 0, 1);
            double much = stage == 0 ? .1 + .4 * low : stage == 1 ? .5 + .35 * low : .93;
            double tone = Math.min(4.99, GLASS[FLASK[i / 16].charAt(i % 16) - 'a'] + (stage == 0 ? 0 : stage == 1 ? .3 : 1));
            int k = (int) tone;
            double[] c = mix(Oklab.of(out[i] & 0xFFFFFF), mix(fire[k], fire[k + 1], tone - k), much);
            out[i] = 0xFF000000 | ScalePaint.rgb(c[0], c[1], c[2]);
        }
        return out;
    }
    private static int[] fan(int[] tones, String[] rows) {
        return scales(tones, rows, BLADES, (x, y) -> (Math.hypot(x - 5.5, y - 8.5) - 2.6) / 6 - .5); // from the pin out
    }

    /** {@code cold}: 0 empty, 4 full; the light in the glass goes with it. */
    private static int[] orb(int[] tones, int cold) {
        double[][] metal = new double[tones.length][];
        for (int i = 0; i < tones.length; i++) { // lighter and greyer than the scale, to stand apart from the glass
            double[] c = Oklab.of(tones[i]);
            metal[i] = new double[]{Math.min(.97, c[0] * .86 + (i % 5 == 0 ? 0 : .13) + (i % 5 == 4 ? .04 : 0)), c[1] * .6, c[2] * .6};
        }
        int[] out = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char part = ORB[y].charAt(x);
            out[y * 16 + x] = part == '.' ? -1 : 0xFF000000 | texel(metal, part, cold, (x - MIDDLE_X) / HALF, (y - MIDDLE_Y) / HALF);
        }
        return out;
    }
    /** The scales of an item: each texel the tone its letter stands for, the body's colour run into the wings' by {@code side}. */
    private static int[] scales(int[] tones, String[] rows, double[] levels, Side side) {
        double[][] scale = lab(tones);
        int[] out = new int[256];
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) {
            char part = rows[y].charAt(x);
            if (part == '.') {
                out[y * 16 + x] = -1;
                continue;
            }
            double[] c = blend(scale, levels[part - 'a'], side.of(x, y));
            out[y * 16 + x] = 0xFF000000 | ScalePaint.rgb(c[0], c[1], c[2]);
        }
        return out;
    }
    /** From -.5, all the body's colour, to .5, all the wings'. */
    private interface Side { double of(int x, int y); }
    private static double[][] lab(int[] tones) {
        double[][] out = new double[tones.length][];
        for (int i = 0; i < tones.length; i++) out[i] = Oklab.of(tones[i]);
        return out;
    }
    private static int texel(double[][] metal, char part, int cold, double dx, double dy) {
        double away = (dx + dy) / 1.42, lit = Math.max(0, -away), through = Math.max(0, away - .55) * 2.2; // lit from the upper left; some light comes through the glass
        double tone = part == '1' ? .05 + .3 * lit : 1.6 + 1.7 * lit + through * 1.3 - .5 * Math.max(0, away);
        double[] c = blend(metal, tone, (dx * .9 - dy * .35) * .72);
        if (part >= 'a') {
            double light = Math.min(6.999, (part - 'a') * (.34 + .66 * cold / 4));
            int k = (int) light;
            double[] glass = mix(Oklab.of(ICE[k]), Oklab.of(ICE[k + 1]), light - k);
            c = mix(glass, mix(c, new double[]{glass[0], c[1], c[2]}, .6), .5);
        }
        return ScalePaint.rgb(c[0], c[1], c[2]);
    }
    /** That tone of the body run into the same of the wings: as much of both in the middle, where {@code side} is 0. */
    private static double[] blend(double[][] tones, double tone, double side) {
        double wings = Math.clamp(.5 + side, 0, 1);
        return mix(tone(tones, 0, tone), tone(tones, 5, tone), wings * wings * (3 - 2 * wings));
    }
    private static double[] tone(double[][] tones, int first, double tone) {
        double t = Math.clamp(tone, 0, 3.999);
        int i = (int) t;
        return mix(tones[first + i], tones[first + i + 1], t - i);
    }
    private static double[] mix(double[] a, double[] b, double much) {
        return new double[]{a[0] + (b[0] - a[0]) * much, a[1] + (b[1] - a[1]) * much, a[2] + (b[2] - a[2]) * much};
    }
}
