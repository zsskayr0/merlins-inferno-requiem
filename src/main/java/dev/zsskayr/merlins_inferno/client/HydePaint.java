package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.Part;
import net.minecraft.resources.ResourceLocation;

/**
 * Paints a Hyde's texture in its own colours, on one of the three it had first. The drawing's map,
 * textures/entity/hyde/&lt;coat&gt;_map.png, tells for every texel its region (red, 16 each), whether that region is there on
 * the first coat too (4) and how much of the coat shows through it (quarters); and its light (green, 31 a level).
 */
public final class HydePaint {
    /** The regions of a map. The skin's, from the paws on, are one pigment in as many tones. */
    private static final int COAT = 0, BELLY = 1, MUZZLE = 2, PAWS = 3, EYES = 8;
    /** The light each of a coat's four tones is at. */
    private static final double[] LIGHT = {0, 2.2, 4.7, 7};

    private HydePaint() {}

    public static ResourceLocation body(HydeCoat coat) {
        if (coat.first()) return drawing(coat);
        return CoatPaint.painted("hyde/" + coat.look(), () -> without(CoatPaint.read("entity/hyde/hyde_glowmask"), paint(map(coat), own(coat), coat)));
    }
    /** The eyes closed: what the lids cover, and nothing else. */
    public static ResourceLocation lids(HydeCoat coat) {
        if (coat.first()) return drawing(coat).withPath(p -> p.replace(".png", "_lids.png"));
        return CoatPaint.painted("hyde_lids/" + coat.look(), () -> lids(map(coat), paint(map(coat), own(coat), coat)));
    }
    /** The first coat whose texture it is painted on. Its eyes, which glow, are the same on all. */
    static ResourceLocation drawing(HydeCoat coat) { return CoatPaint.at("textures/" + file(coat) + ".png"); }
    private static String file(HydeCoat coat) { return "entity/hyde/" + (coat.coat.draw.equals("basalt") ? "hyde" : coat.coat.draw); }
    private static int[][] own(HydeCoat coat) { return CoatPaint.read(file(coat)); }
    private static int[][] map(HydeCoat coat) { return CoatPaint.read("entity/hyde/" + coat.coat.draw + "_map"); }

    // ---- the painting itself, on plain ARGB

    static int[][] paint(int[][] map, int[][] own, HydeCoat coat) {
        double[][][] ramps = ramps(coat);
        double shade = coat.shade / 100.0;
        boolean first = coat.first();
        int[][] out = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x], red = m >> 16 & 255, region = red >> 4;
            if (m >>> 24 == 0) continue;
            if (first || region >= EYES) out[y][x] = 0xff000000 | own[y][x];
            // a part as it is on the first coat keeps that one's own texels
            else if ((red & 4) != 0 && asFirst(coat, region)) out[y][x] = 0xff000000 | (shade == 0 ? own[y][x] : tinted(own[y][x], shade));
            else {
                double coatShows = (red & 3) / 4.0;
                double[] a = ramps[region][m >> 8 & 255], b = ramps[COAT][m >> 8 & 255];
                out[y][x] = CoatPaint.argb(a[0] * (1 - coatShows) + b[0] * coatShows, a[1] * (1 - coatShows) + b[1] * coatShows, a[2] * (1 - coatShows) + b[2] * coatShows);
            }
        }
        return out;
    }
    private static boolean asFirst(HydeCoat coat, int region) {
        return region == COAT ? coat.coat.isFirst() : coat.asFirst(region == BELLY ? Part.BELLY : region == MUZZLE ? Part.MUZZLE : Part.PAWS);
    }
    private static int tinted(int rgb, double shade) {
        double[] c = Oklab.rgb(tint(Oklab.of(rgb), shade));
        return CoatPaint.argb(c[0], c[1], c[2]);
    }
    /** Lighter and a little warmer, or darker and colder. */
    private static double[] tint(double[] c, double shade) {
        double by = shade * .05;
        return new double[]{Math.clamp(c[0] + by * (.4 + c[0]), 0, .97), c[1], c[2] + by * .12};
    }

    /** What each region is painted with, by its light. */
    private static double[][][] ramps(HydeCoat coat) {
        double shade = coat.shade / 100.0;
        double[][] hair = new double[4][];
        for (int i = 0; i < 4; i++) hair[i] = tint(Oklab.of(coat.coat.tone(i)), shade);
        double[] skin = tint(Oklab.of(coat.tone(Part.PAWS).rgb()), shade);
        double l = skin[0], a = skin[1], b = skin[2];
        return new double[][][]{ramp(hair), ramp(tones(tint(Oklab.of(coat.tone(Part.BELLY).rgb()), shade))), ramp(tones(tint(Oklab.of(coat.tone(Part.MUZZLE).rgb()), shade))),
                ramp(tones(skin)), ramp(tones(l * .86, a, b)), ramp(tones(l + .1, a * 1.15, b * 1.05)),
                ramp(tones(l + .035, a * 1.1 + (Math.hypot(a, b) < .02 ? .012 : .004), b * .9 - .004)), ramp(tones(.33 + l * .15, a * .3, b * .3))};
    }
    /** Four tones from one, as the first coats run: shadows sink into a cold violet black, lights rise a little warmer. */
    private static double[][] tones(double... c) {
        double l = c[0], a = c[1], b = c[2];
        return new double[][]{{Math.min(.19, l * .5), a * .3 + .006, b * .3 - .014}, {l * (.62 + .1 * l), a * .95 + .003, b * (.8 + .2 * l) - .009 * (1 - l)},
                {l, a, b}, {l + (.97 - l) * .3, a * .92 + .002, b * .92 + .008}};
    }
    private static double[][] ramp(double[][] tones) {
        double[][] ramp = new double[256][];
        for (int g = 0; g < 256; g++) {
            double light = g / 31.0;
            int i = light > LIGHT[2] ? 2 : light > LIGHT[1] ? 1 : 0;
            double up = Math.min(1.25, (light - LIGHT[i]) / (LIGHT[i + 1] - LIGHT[i]));
            double[] c = new double[3];
            for (int j = 0; j < 3; j++) c[j] = tones[i][j] + (tones[i + 1][j] - tones[i][j]) * up;
            ramp[g] = Oklab.rgb(c);
        }
        return ramp;
    }

    /** The eyes are left out of the body, as they are of the first three: what glows is drawn in their place. */
    static int[][] without(int[][] glow, int[][] body) {
        for (int y = 0; y < Math.min(glow.length, body.length); y++) for (int x = 0; x < glow[y].length; x++) if (glow[y][x] >>> 24 != 0) body[y][x] = 0;
        return body;
    }
    /** As scripts/hyde/life_lids.py closes them: the skin of the brow, rounded over the eyeball, down to a dark line. */
    static int[][] lids(int[][] map, int[][] body) {
        double[] rounded = {.68, .8, .66, .56};
        int[][] out = new int[map.length][map[0].length];
        for (int x = 0; x < map[0].length; x++) {
            int first = -1, last = -1, brow = 0;
            for (int y = 0; y < map.length; y++) if (eye(map[y][x])) {
                if (first < 0) first = y;
                last = y;
            }
            for (int y = Math.max(0, first - 6); y < first; y++) if (body[y][x] >>> 24 != 0 && sum(body[y][x]) > sum(brow)) brow = body[y][x];
            for (int y = first, row = 0; first >= 0 && y <= last; y++) if (eye(map[y][x])) {
                double lit = (y == last ? .3 : rounded[Math.min(row, 3)]) / 255;
                out[y][x] = CoatPaint.argb((brow >> 16 & 255) * lit, (brow >> 8 & 255) * lit, (brow & 255) * lit);
                row++;
            }
        }
        return out;
    }
    private static boolean eye(int m) { return m >>> 24 != 0 && (m >> 16 & 255) >> 4 == EYES; }
    private static int sum(int c) { return (c >> 16 & 255) + (c >> 8 & 255) + (c & 255); }
}
