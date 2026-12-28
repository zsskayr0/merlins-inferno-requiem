package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * What a body's texture needs to know of the body to grow old on it: where on it every texel lies, and so in what order its colours
 * come and go, which scars cross it and when, and when the edge of its wings gives way there. The right half of the body has the left
 * half of the picture and the left one the right. Worked out once for each body, when one whose age shows is first seen.
 */
final class WyvernHide {
    private static final Map<String, WyvernHide> ALL = new HashMap<>();
    private static final int EYES = 5, MOUTH = 7;
    /** The regions a scar shows on: the scales of the back and its marks. */
    private static final int BACK = 0, BACK_TOO = 1, MARKS = 4;
    private static final double[] SCAR = {.50, .375, .345}, DARK_SCAR = {.27, .27, .28};
    private static final double SCAR_WIDE = .86;

    private final int[][] map;
    private final int wide, high;
    /** For each texel: how early it changes, 0 to 1; how worn it is when its scar comes; and when it is gone. Over 1 is never. */
    private final float[] early, scarred, torn;

    static void clear() { ALL.clear(); }
    static WyvernHide of(WyvernSpecies kind, boolean female, int[][] map) {
        return ALL.computeIfAbsent(kind.id() + (female ? "/female" : "/male"), on -> new WyvernHide(WyvernModels.body(kind, female), map, WyvernPaint.read("entity/" + on + "_wear")));
    }

    WyvernHide(WyvernModel model, int[][] map, int[][] wear) {
        this.map = map;
        high = map.length;
        wide = map[0].length;
        early = new float[2 * wide * high];
        scarred = new float[early.length];
        torn = new float[early.length];
        Arrays.fill(early, .5F);
        Arrays.fill(scarred, 2);
        Arrays.fill(torn, 2);
        if (wear.length == high && wear[0].length == wide) for (int y = 0; y < high; y++) for (int x = 0; x < wide; x++) for (int side = 0; side < 2; side++) {
            int v = wear[y][x] >> (side == 0 ? 16 : 8) & 255;
            if (v < 251) torn[at(x, y, side)] = v / 250F;
        }
        float[] p = model.points, uv = model.uvs;
        for (int q = 0; q < model.owner.length; q++) lay(p, uv, q, model.left(q) ? 1 : 0, model.scars);
    }
    private int at(int x, int y, int side) { return y * 2 * wide + side * wide + x; }

    /** Tells every texel of a quad where on the body it is. */
    private void lay(float[] p, float[] uv, int q, int side, double[][] scars) {
        int o = q * 12, k = q * 8;
        double u0 = uv[k] * wide, v0 = uv[k + 1] * high, au = uv[k + 2] * wide - u0, av = uv[k + 3] * high - v0, bu = uv[k + 6] * wide - u0, bv = uv[k + 7] * high - v0, det = au * bv - av * bu;
        if (Math.abs(det) < 1e-9) return;
        int x0 = (int) Math.max(0, Math.floor(u0 + Math.min(0, au) + Math.min(0, bu) + .01)), x1 = (int) Math.min(wide, Math.ceil(u0 + Math.max(0, au) + Math.max(0, bu) - .01)),
                y0 = (int) Math.max(0, Math.floor(v0 + Math.min(0, av) + Math.min(0, bv) + .01)), y1 = (int) Math.min(high, Math.ceil(v0 + Math.max(0, av) + Math.max(0, bv) - .01));
        double[] r = new double[3];
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            if (map[y][x] >>> 24 == 0) continue;
            double u = x + .5 - u0, v = y + .5 - v0, s = Math.clamp((u * bv - v * bu) / det, 0, 1), t = Math.clamp((v * au - u * av) / det, 0, 1);
            for (int a = 0; a < 3; a++) r[a] = Math.floor((p[o + a] + s * (p[o + 3 + a] - p[o + a]) + t * (p[o + 9 + a] - p[o + a])) * 1.4 + .01) / 1.4;
            int i = at(x, y, side);
            early[i] = (float) (noise(r[0] * .17 + 3, r[1] * .17 + 3, r[2] * .17 + 3) * .65 + noise(r[0] * .5, r[1] * .5, r[2] * .5) * .35);
            int region = WyvernPaint.region(map[y][x]);
            if (region != BACK && region != BACK_TOO && region != MARKS) continue;
            for (double[] scar : scars) if (scar[3] < scarred[i] && on(scar, r)) scarred[i] = (float) scar[3];
        }
    }
    private static boolean on(double[] scar, double[] r) {
        double along = 0, all = 0, off = 0;
        for (int a = 0; a < 3; a++) {
            double v = scar[4 + a] - scar[a];
            along += (r[a] - scar[a]) * v;
            all += v * v;
        }
        double h = Math.clamp(along / all, 0, 1);
        for (int a = 0; a < 3; a++) {
            double d = r[a] - scar[a] - (scar[4 + a] - scar[a]) * h;
            off += d * d;
        }
        return Math.sqrt(off) < SCAR_WIDE * (1 - .6 * Math.abs(h * 2 - 1));
    }

    int[][] paint(WyvernCoat coat, double[][] colours, double days) {
        double dark = WyvernShape.dark(days), pale = WyvernShape.pale(days), worn = WyvernShape.worn(days), gone = worn * 1.01 - .005;
        Pigment pigment = coat.pigment();
        double[] light = WyvernPaint.light(coat), mark = pigment == Pigment.MELANISTIC ? DARK_SCAR : SCAR;
        double[][] night = new double[colours.length][], faint = new double[colours.length][];
        for (int r = 0; r < colours.length; r++) {
            boolean keeps = r >= EYES && r <= MOUTH;
            double[] l = lab(colours[r]);
            if (pigment != Pigment.OWN && !keeps) {
                boolean ice = pigment == Pigment.MELANISTIC && WyvernPaint.part(coat.species, r) == Pigment.Part.ICE;
                night[r] = ice ? colours[r] : Oklab.rgb(pigment.born(l));
                faint[r] = ice ? colours[r] : Oklab.rgb(pigment.old(l));
                continue;
            }
            double end = r == 1 || r == 3 || r > 8 ? .72 : .60;
            night[r] = keeps ? colours[r] : rgb(.13 + .20 * l[0], l[1] * .5 + .004, l[2] * .5 + .002);
            faint[r] = keeps ? colours[r] : rgb(l[0] + (end - l[0]) * .55, l[1] * .20, l[2] * .20 + .004);
        }
        int[][] out = new int[high][2 * wide];
        double[] c = new double[3];
        for (int y = 0; y < high; y++) for (int x = 0; x < 2 * wide; x++) {
            int m = map[y][x % wide], i = y * 2 * wide + x;
            if (m >>> 24 == 0 || torn[i] * 1.02 < gone) continue;
            int r = WyvernPaint.region(m);
            boolean keeps = r >= EYES && r <= MOUTH;
            double shade = (m >> 8 & 255) / 127.5, n = early[i];
            double d = dark >= .999 ? 1 : dark <= .001 ? 0 : WyvernShape.smooth((dark * 1.5 - .25 + (LAST[r] - .5) * .5 - (n - .5) * .9 - .02 + .16) / .32);
            d = Math.max(d, WyvernShape.smooth((dark - .55) / .45));
            double f = Math.clamp(pale * (.72 + .62 * n), 0, 1);
            for (int a = 0; a < 3; a++) {
                c[a] = colours[r][a] + (night[r][a] - colours[r][a]) * d;
                c[a] += (faint[r][a] - c[a]) * f;
            }
            if (!keeps) { // it loses its shine with its colour
                shade += (.93 + (shade - 1) * .55 - shade) * pale * .75;
                if (shade > 1) shade = 1 + (shade - 1) * (1 - .85 * pale);
            }
            if (scarred[i] < worn) {
                double[] on = new double[3];
                for (int a = 0; a < 3; a++) {
                    on[a] = shade <= 1 ? c[a] * shade : c[a] + (c[a] * .45 + light[a] * .55 - c[a]) * (shade - 1);
                    on[a] += (mark[a] * (.7 + .3 * shade) - on[a]) * .66;
                }
                out[y][x] = WyvernPaint.argb(on[0], on[1], on[2]);
            } else out[y][x] = WyvernPaint.shaded(c, shade, light);
        }
        return out;
    }
    /** Which regions keep the dark longest: its back, its marks and the skin of its wings before its belly. */
    private static final double[] LAST = new double[12];
    static {
        Arrays.fill(LAST, 180 / 255.0);
        LAST[1] = 0;
        LAST[2] = 70 / 255.0;
        LAST[3] = LAST[9] = LAST[10] = LAST[11] = 120 / 255.0;
        LAST[4] = 230 / 255.0;
    }

    /** A picture laid out as the map is, once for each side, without what has been torn out. */
    int[][] worn(int[][] picture, double worn) {
        double gone = worn * 1.01 - .005;
        int[][] out = new int[high][2 * wide];
        for (int y = 0; y < high; y++) for (int x = 0; x < 2 * wide; x++) if (torn[y * 2 * wide + x] * 1.02 >= gone) out[y][x] = picture[y][x % wide];
        return out;
    }

    // ---- noise, and colours as the eye has them

    private static double noise(double x, double y, double z) {
        double i = Math.floor(x), j = Math.floor(y), k = Math.floor(z), a = x - i, b = y - j, c = z - k;
        a = a * a * (3 - 2 * a);
        b = b * b * (3 - 2 * b);
        c = c * c * (3 - 2 * c);
        double o = 0;
        for (int n = 0; n < 8; n++) o += ((n & 1) == 0 ? 1 - a : a) * ((n & 2) == 0 ? 1 - b : b) * ((n & 4) == 0 ? 1 - c : c) * chance(i + (n & 1), j + (n >> 1 & 1), k + (n >> 2));
        return o;
    }
    private static double chance(double x, double y, double z) {
        double v = Math.sin(x * 12.9898 + y * 78.233 + z * 37.719) * 43758.5453;
        return v - Math.floor(v);
    }
    private static double[] lab(double[] c) {
        double r = linear(c[0]), g = linear(c[1]), b = linear(c[2]);
        double l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b), m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b), s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        return new double[]{.2104542553 * l + .793617785 * m - .0040720468 * s, 1.9779984951 * l - 2.428592205 * m + .4505937099 * s, .0259040371 * l + .7827717662 * m - .808675766 * s};
    }
    private static double[] rgb(double L, double a, double b) {
        double l = Math.pow(L + .3963377774 * a + .2158037573 * b, 3), m = Math.pow(L - .1055613458 * a - .0638541728 * b, 3), s = Math.pow(L - .0894841775 * a - 1.291485548 * b, 3);
        return new double[]{shown(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s), shown(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s), shown(-.0041960863 * l - .7034186147 * m + 1.707614701 * s)};
    }
    private static double linear(double v) { return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4); }
    private static double shown(double v) { return Math.clamp(v <= .0031308 ? v * 12.92 : 1.055 * Math.pow(v, 1 / 2.4) - .055, 0, 1); }
}
