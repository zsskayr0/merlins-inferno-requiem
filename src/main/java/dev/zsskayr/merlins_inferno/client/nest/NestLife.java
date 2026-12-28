package dev.zsskayr.merlins_inferno.client.nest;

import static java.lang.Math.*;

import dev.zsskayr.merlins_inferno.client.nest.Air.Picture;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Nest block at work, moment by moment: what is handed over flies into it, every block comes to its place in the manner of its kind,
 * the last one is a moment of its own, and then there is only a quiet air about it. The same moment always gives the same picture.
 * Places are counted from the corner of the Nest block. After the drawing in merlins_inferno_docs/docs/wyvern/nest/v03/source/nest.js.
 */
final class NestLife {
    private static final double TAU = 2 * PI;
    private static final double[][] HOT = {{1, .78, .30}, {1, .52, .12}, {.95, .30, .06}}, FALL = {{.86, .28, .12}, {.96, .56, .16}, {.70, .22, .10}, {.98, .70, .24}},
            BLOOM = {{1, .62, .80}, {.82, .62, 1}, {1, .96, .90}, {1, .80, .90}}, NORTH = {{.30, 1, .62}, {.28, .86, .95}, {.55, .45, 1}};
    private static final double[] WHITE = {1, 1, 1}, HEATED = {1, .46, .12};
    /** Of the middle of its bed. */
    private static final double MIDDLE = .5, BED = .35;

    /** A block on its way: its middle, its size, how it is turned, and how hot it is. Without a state it is a thing that is no block. */
    record Moving(BlockState state, ItemStack item, double x, double y, double z, double wide, double high, double turn, double tip, double heat) {}
    /** One of its places: from the corner of the Nest block, which of its sides nothing stands against, and what grows there if it is a flower. */
    record Place(int x, int y, int z, int open, BlockState flower) {
        double off() { return hypot(x, z); }
    }

    final Air solid = new Air(), light = new Air();
    final List<Moving> moving = new ArrayList<>();
    private final WyvernSpecies kind;
    private final double r;
    private double t;

    NestLife(WyvernSpecies kind, double wide) {
        this.kind = kind;
        r = wide;
    }
    /** Which way whoever looks has their right and their up, and the time by the nest's own clock. */
    void begin(double clock, double[] right, double[] up) {
        solid.clear();
        light.clear();
        moving.clear();
        solid.x = light.x = right;
        solid.y = light.y = up;
        t = clock;
    }

    // ---- chance, the same for the same two numbers

    private static double rnd(double i, double j) {
        double v = sin(i * 127.1 + j * 311.7 + 13.7) * 43758.5453;
        return v - floor(v);
    }
    private static double[] pick(double[][] of, int i) { return of[(int) (rnd(i, 5) * of.length) % of.length]; }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double unit(double u) { return Math.clamp(u, 0, 1); }
    private static double ease(double u) {
        u = unit(u);
        return u * u * (3 - 2 * u);
    }
    private static double bump(double u) { return u <= 0 || u >= 1 ? 0 : sin(PI * u); }
    /** Up to its size and a little over it. */
    private static double back(double u, double s) {
        u = unit(u) - 1;
        return u * u * ((s + 1) * u + s) + 1;
    }
    private void leaf(double x, double y, double z, double size, Picture what, double[] colour, double shown, double yaw, double tip) {
        // it cannot fade, so it grows smaller
        if (shown > .02) solid.flat(x, y, z, size * sqrt(unit(shown)), what, colour, yaw, tip);
    }

    // ---- handing over

    /** What was handed over, so many seconds ago, out of that hand and into the nest. */
    void given(List<ItemStack> of, double[] hand, double age) {
        int most = of.size() == 1 ? Math.clamp(2 + of.getFirst().getCount() / 3, 1, 12) : 12;
        for (int i = 0; i < most; i++) {
            double u = (age - i * .13) / .75, v = (age - .75 - i * .13) / .5;
            if (v > 0 && v < 1) light.dot(MIDDLE, BED + .1, MIDDLE, 1.1 + v * 1.6, Picture.GLOW, tone(), .30 * (1 - v));
            if (u <= 0 || u >= 1) continue;
            double e = u * u * (1.6 - .6 * u), size = .34 * (1 - .55 * e);
            ItemStack stack = of.get(i % of.size());
            moving.add(new Moving(stack.getItem() instanceof net.minecraft.world.item.BlockItem block ? block.getBlock().defaultBlockState() : null, stack,
                    lerp(hand[0], MIDDLE, e) + .5 * sin(i * 2) * (1 - e), lerp(hand[1], BED, e) + 1.5 * sin(PI * e), lerp(hand[2], MIDDLE, e), size, size, t * 6 + i, t * 3, 0));
        }
    }
    double[] tone() {
        return switch (kind) {
            case SOLSTICE -> new double[]{1, .5, .15};
            case TEMPEST -> new double[]{.5, .75, 1};
            case VERDANT -> new double[]{.65, 1, .35};
            case BOREAL -> new double[]{.4, .9, 1};
        };
    }
    /** The block itself while it is at work. */
    void works(double k) { if (k > 0) light.dot(MIDDLE, BED, MIDDLE, 2.2, Picture.GLOW, tone(), k * (.16 + .10 * sin(t * 3))); }

    // ---- each block on its way

    void comes(Place at, BlockState state, double u, int i) {
        switch (kind) {
            case SOLSTICE -> drops(at, state, u, i);
            case TEMPEST -> blows(at, state, u, i);
            case VERDANT -> grows(at, state, u, i);
            case BOREAL -> rises(at, state, u, i);
        }
    }
    /** A drop of lava leaps to it, and sets. */
    private void drops(Place c, BlockState state, double u, int i) {
        double x = c.x + .5, y = c.y + .5, z = c.z + .5, fly = unit(u / .42), d = hypot(c.x, c.z);
        if (fly < 1) {
            for (int k = 0; k < 6; k++) {
                double v = max(0, fly - k * .055), qx = lerp(MIDDLE, x, v), qy = lerp(BED, y, v) + (1.6 + d * .30) * sin(PI * v), qz = lerp(MIDDLE, z, v);
                if (k == 0) {
                    double s = .30 + .08 * sin(t * 20);
                    moving.add(new Moving(Blocks.MAGMA_BLOCK.defaultBlockState(), ItemStack.EMPTY, qx, qy, qz, s, s, t * 7, t * 5, 1));
                } else light.dot(qx, qy, qz, .17 - k * .022, Picture.SQUARE, HOT[min(2, k >> 1)], .8 - k * .12);
            }
            return;
        }
        double v = (u - .42) / .58, s = .55 + .45 * back(v * 2.2, 1.7);
        moving.add(new Moving(state, ItemStack.EMPTY, x, y, z, s, s, 0, 0, 1));
        if (v < .5) for (int k = 0; k < 6; k++) {
            double a = rnd(i, k) * TAU, o = .55 + v * 1.5;
            light.dot(x + cos(a) * o, y + .5 + v * 3.2 * rnd(i, k + 9) - v * v * 5, z + sin(a) * o, .11, Picture.SQUARE, pick(HOT, k), 1 - v * 2);
        }
    }
    /** The wind brings it round. */
    private void blows(Place c, BlockState state, double u, int i) {
        double y = c.y + .5, e = ease(u), d = hypot(c.x, c.z), o = lerp(r + 4.5, d, e), a = atan2(c.z, c.x) - (1 - e) * 4.2, land = unit((u - .82) / .18);
        double at = lerp(1.2 + 2.6 * rnd(i, 2), y, ease(u / .8)) + 1.5 * sin(PI * u) * (1 - land), s = .45 + .55 * e;
        moving.add(new Moving(state, ItemStack.EMPTY, .5 + cos(a) * o, at, .5 + sin(a) * o, s, s, (1 - e) * 9 * (i % 2 == 0 ? -1 : 1), (1 - e) * 5, 0));
        if (u < 1) for (int k = 1; k < 4; k++) {
            double b = a - k * .16 * (1 - e * .7);
            leaf(.5 + cos(b) * o, at - .1 * k + .2 * sin(t * 6 + k), .5 + sin(b) * o, .26, k % 2 == 0 ? Picture.LEAF2 : Picture.LEAF, pick(FALL, i + k), 1, t * 5 + k, t * 6 + k);
        }
        if (u > .88 && i % 3 == 0) bolt(c.x + .5, y + .5, c.z + .5, .9, i, 1 - (u - .88) / .12, .10);
    }
    /** A root runs to its place, and it grows where that stops. */
    private void grows(Place c, BlockState state, double u, int i) {
        double px = c.x + .5, py = c.y, pz = c.z + .5, run = unit(u / .45), d = max(.01, hypot(c.x, c.z));
        double sx = -c.z / d, sz = c.x / d;
        int n = (int) ceil(d * 5);
        for (int k = 0; k < n; k++) {
            double v = (double) k / n;
            if (v > run) break;
            double s = .28 * sin(v * d * 1.7 + i) * sin(PI * v), y = max(.06, lerp(.06, py, ease((v - .75) * 4))), f = min(1, (run - v) * 6) * (1 - ease((u - .72) * 4));
            if (f <= 0) continue;
            double x = .5 + c.x * v, z = .5 + c.z * v;
            solid.dot(x + sx * s, y, z + sz * s, .17 * sqrt(f), Picture.SQUARE, k % 3 == 0 ? new double[]{.52, .78, .28} : new double[]{.36, .60, .20}, 1);
            if (k % 4 == 0) leaf(x + sx * (s + .15), y + .12, z + sz * (s + .15), .24, Picture.LEAF, new double[]{.44, .72, .26}, f, k, .5);
            if (v > run - .12 && run < 1) light.dot(x + sx * s, y + .1, z + sz * s, .5, Picture.GLOW, new double[]{.6, 1, .3}, .5);
        }
        double g = unit((u - .42) / .58);
        if (g <= 0) return;
        boolean flower = c.flower != null;
        double s = back(g, flower ? 2.6 : 1.3), wide = flower ? s : .25 + .75 * s;
        moving.add(new Moving(state, ItemStack.EMPTY, px, py + s / 2, pz, wide, s, 0, 0, 0));
        for (int k = 0; k < (flower ? 5 : 2); k++) {
            double a = rnd(i, k) * TAU, o = .3 + g * .8;
            leaf(px + cos(a) * o, py + .5 + 1.1 * sin(PI * g * .8) * (.6 + rnd(i, k + 4)), pz + sin(a) * o, .22, flower ? Picture.PETAL : Picture.LEAF,
                    flower ? pick(BLOOM, k + i) : new double[]{.50, .76, .30}, bump(g), t * 3 + k, t * 4 + k);
        }
    }
    /** Rime runs to it, and it rises out of what is below, its tip first. */
    private void rises(Place c, BlockState state, double u, int i) {
        double px = c.x + .5, py = c.y, pz = c.z + .5, run = unit(u / .35);
        if (run < 1) for (int k = 0; k < 7; k++) {
            double v = unit(run - k * .05), x = .5 + c.x * v + .25 * (rnd(i, k) - .5), y = max(.08, lerp(.08, py, ease((v - .7) * 3.4))), z = .5 + c.z * v + .25 * (rnd(i, k + 9) - .5);
            (k % 2 == 0 ? light : solid).dot(x, y, z, .20 - k * .015, k % 3 == 0 ? Picture.GLINT : Picture.SQUARE, k % 2 == 0 ? new double[]{.6, .85, 1} : new double[]{.90, .97, 1}, k % 2 == 0 ? .9 : 1);
        }
        double g = unit((u - .28) / .72);
        if (g <= 0) return;
        boolean snow = state.is(Blocks.SNOW_BLOCK);
        double s = ease(g), wide = (snow || c.y < 0 ? 1 : .35 + .65 * ease(g * 1.25)) * .998;
        moving.add(new Moving(state, ItemStack.EMPTY, px, py + s - .5 + .002, pz, wide, 1, 0, 0, 0));
        if (g < .8) for (int k = 0; k < 4; k++) {
            double a = rnd(i, k + 3) * TAU, o = .5 + g * .7;
            solid.dot(px + cos(a) * o, py + .1 + .7 * bump(g) * rnd(i, k), pz + sin(a) * o, .13 * sqrt(1 - g), Picture.SQUARE, WHITE, 1);
        }
        if (u > .80 && !snow) light.dot(px + .35, py + 1, pz + .35, .7 * bump((u - .8) / .2), Picture.GLINT, new double[]{.85, .96, 1}, 1);
    }
    /** What still shows on one so many seconds after it has come to stand: the glass goes on glowing a while. */
    void lately(Place c, double stood) { if (kind == WyvernSpecies.SOLSTICE && stood < 2.6) glows(c, .98 * pow(1 - stood / 2.6, 1.3)); }
    /** The sides of it that are to be seen, glowing. */
    void glows(Place c, double heat) {
        double k = heat * .62, a = -.003, b = 1.003;
        double[][] q = new double[8][];
        for (int i = 0; i < 8; i++) q[i] = new double[]{c.x + ((i & 1) == 0 ? a : b), c.y + ((i & 2) == 0 ? a : b), c.z + ((i & 4) == 0 ? a : b)};
        // in the order of the game's sides: down, up, north, south, west, east
        int[][] sides = {{0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}, {0, 4, 6, 2}, {1, 3, 7, 5}};
        for (int i = 0; i < 6; i++) if ((c.open >> i & 1) != 0) light.side(q[sides[i][0]], q[sides[i][1]], q[sides[i][2]], q[sides[i][3]], HEATED, k);
    }

    // ---- the moment it is whole

    /** So many seconds after the last one of its places was filled. */
    void ends(double f, List<Place> places) {
        switch (kind) {
            case SOLSTICE -> {
                double v = f / 1.5;
                if (v < 1.4) for (Place c : places) {
                    double h = 1 - abs(v * 1.25 - c.off() / (r + 1)) * 3.4;
                    if (h > 0) glows(c, h * .9);
                }
                for (int i = 0; i < 90; i++) {
                    double u = (f - .3 - rnd(i, 1) * .7) / (1.6 + rnd(i, 2));
                    if (u <= 0 || u >= 1) continue;
                    double a = rnd(i, 3) * TAU + u * 1.4, o = r * (.12 + .55 * rnd(i, 4)) * (.4 + u);
                    light.dot(MIDDLE + cos(a) * o, .1 + u * (5 + r * .7) * (1.3 - .5 * u), MIDDLE + sin(a) * o, .20 * (1 - u * .6), Picture.SQUARE, HOT[min(2, (int) (u * 3))], sqrt(1 - u));
                }
                light.dot(MIDDLE, 1.1, MIDDLE, r * 4, Picture.GLOW, new double[]{1, .45, .12}, .55 * bump(f / 2.4));
            }
            case TEMPEST -> {
                double u = f / 3.2;
                for (int i = 0; i < 120; i++) {
                    double v = rnd(i, 1), up = ease(u * 2) * (2 + 5 * v), fall = ease((u - .45) * 1.8), a = i * 2.4 + t * 1.2 + 5.5 * ease(u * 1.3);
                    double o = r * (.75 + .4 * v) * (1 + ease((u - .35) * 1.6) * (.4 + 1.2 * rnd(i, 3)));
                    leaf(.5 + cos(a) * o, lerp(.6 + up, .05, fall), .5 + sin(a) * o, .32 * (.8 + .4 * rnd(i, 5)), i % 2 == 0 ? Picture.LEAF2 : Picture.LEAF, pick(FALL, i),
                            min(1, u * 5) * (1 - ease((u - 1.25) * 3)), a + i, fall >= 1 ? .15 : t * 4 + i);
                }
                for (int i = 0; i < 7; i++) {
                    double s = (f - i * .13) / .35, a = i * 2.2;
                    if (s > 0 && s < 1) bolt(.5 + cos(a) * r * .8, .6 + 1.6 * rnd(i, 1), .5 + sin(a) * r * .8, 2.2, i * 9 + (int) (s * 3), 1 - s, .17);
                }
            }
            case VERDANT -> {
                for (Place c : places) {
                    double u = (f - .15 - c.off() / r * .8) / .8;
                    if (c.flower == null || u <= 0 || u >= 1) continue;
                    double s = 1 + .55 * bump(u);
                    moving.add(new Moving(c.flower, ItemStack.EMPTY, c.x + .5, c.y + s / 2, c.z + .5, s, s, 0, 0, 0));
                }
                for (int i = 0; i < 130; i++) {
                    double u = (f - rnd(i, 1) * .9) / (2.8 + rnd(i, 2));
                    if (u <= 0 || u >= 1) continue;
                    double a = rnd(i, 3) * TAU + u * 1.1, o = r * (.10 + 1.15 * ease(u * 1.5) * (.35 + .65 * rnd(i, 4))), y = .2 + (3 + r * .35) * rnd(i, 5) * bump(min(1, u * .55 + .03)) * 1.5 * (1 - u * .8);
                    leaf(.5 + cos(a) * o, y, .5 + sin(a) * o, .27, i % 5 == 0 ? Picture.LEAF : Picture.PETAL, i % 5 == 0 ? new double[]{.52, .80, .32} : pick(BLOOM, i), min(min(1, u * 9), (1 - u) * 5), t * 1.6 + i, t * 2.4 + i);
                    if (i % 3 == 0) light.dot(.5 + cos(a + .4) * o * .8, y + .5, .5 + sin(a + .4) * o * .8, .11, Picture.SQUARE, new double[]{.9, 1, .5}, bump(u));
                }
                light.dot(.5, 1, .5, r * 3.2, Picture.GLOW, new double[]{.7, 1, .35}, .34 * bump(f / 2.2));
            }
            case BOREAL -> {
                for (int i = 0; i < 80; i++) {
                    double u = (f - rnd(i, 1) * .8) / (1.6 + rnd(i, 2));
                    if (u <= 0 || u >= 1) continue;
                    double a = rnd(i, 3) * TAU + u, o = r * (.3 + .8 * rnd(i, 4)) * (.7 + .5 * u), x = .5 + cos(a) * o, y = .2 + 5 * u * rnd(i, 5), z = .5 + sin(a) * o;
                    if (i % 3 == 0) light.dot(x, y, z, .42 * bump(u), Picture.GLINT, new double[]{.75, .95, 1}, 1 - u);
                    else solid.dot(x, y, z, .15 * sqrt(1 - u), Picture.SQUARE, WHITE, 1);
                }
                light.dot(.5, 1, .5, r * 3.2, Picture.GLOW, new double[]{.35, .85, 1}, .36 * bump(f / 2.2));
            }
        }
    }

    // ---- the air about it

    /**
     * {@code k}: how much of it, {@code far}: how much of the nest there is, {@code ended}: seconds since it became whole or -1, {@code whole}: whether it is,
     * {@code dark}: how dark the sky is, from 0 to 1.
     */
    void air(double k, double far, double ended, boolean whole, double dark) {
        double wide = r * (.45 + .55 * sqrt(far));
        if (k > 0) switch (kind) {
            case SOLSTICE -> heat(wide, k);
            // the storm that has just lifted is not there for a while
            case TEMPEST -> storm(wide * 1.12, ended >= 0 && ended < 4 ? k * unit((ended - 2.6) / 1.4) : k);
            case VERDANT -> spring(wide * 1.1, k);
            case BOREAL -> frost(wide * 1.1, k);
        }
        if (kind != WyvernSpecies.BOREAL) return;
        double open = whole ? ended < 0 ? 1 : ease((ended - .2) / 2.4) : 0;
        if (far > 0) aurora(1.4 + 2.6 * sqrt(far) + r * .10 + 1.5 * open, wide * .92, min(1, .25 + far) * min(1, k * 2) * (1 - open) * lerp(1, 1.2, dark), open * 1.3, 1.25);
        if (whole && dark > 0) aurora(2.5 + r * .42, r * .8, .6 * dark * (ended < 0 ? 1 : ease((ended - 3) / 3)), 0, 1.1);
    }
    /** Embers off the heat below, some with a tail, and its glow. */
    private void heat(double wide, double k) {
        double big = .15;
        for (int i = 0, n = (int) round(38 * k); i < n; i++) {
            double l = 2.4 + 2.2 * rnd(i, 1), run = t / l + rnd(i, 2), g = floor(run), u = run - g, a = rnd(i, g) * TAU, o = wide * sqrt(rnd(i, g + 3)) * .72;
            double up = u * (3 + 3.4 * rnd(i, 4)) * (.7 + wide / 14), w = .35 * sin(t * 1.7 + i) * u, x = .5 + cos(a + u * .9) * (o + w), z = .5 + sin(a + u * .9) * (o + w);
            double f = min(1, u * 8) * pow(1 - u, .6) * (.7 + .3 * sin(t * 9 + i * 7));
            light.dot(x, .1 + up, z, big * (1 - .5 * u), Picture.SQUARE, HOT[min(2, (int) (u * 3))], f);
            if (i % 4 == 0) light.dot(x, .1 + up - big * 1.6, z, big * .6, Picture.SQUARE, HOT[2], f * .5);
        }
        light.dot(.5, wide * .10, .5, wide * 2.5, Picture.GLOW, new double[]{1, .42, .10}, (.15 + .035 * sin(t * 1.3)) * min(1, k * 1.4));
    }
    /** The slow storm of leaves, in three arms, and pale sparks in it. */
    private void storm(double wide, double k) {
        double big = .30;
        for (int i = 0, n = (int) round(66 * k); i < n; i++) {
            double v = rnd(i, 1), a = i % 3 * TAU / 3 + v * 1.9 + t * (.62 - .16 * v), o = wide * (.86 + .42 * v) + .5 * sin(t * .7 + i);
            leaf(.5 + cos(a) * o, .4 + (1 - v) * wide * .20 + v * wide * .62 + .3 * sin(t * 1.1 + i * 2), .5 + sin(a) * o, big * (.75 + .5 * rnd(i, 4)), i % 2 == 0 ? Picture.LEAF2 : Picture.LEAF, pick(FALL, i), 1,
                    a + t + i, t * 2.1 + i * 1.7);
        }
        for (int i = 0; i < ceil(3 * k); i++) {
            double l = 1.7 + i * .6, g = floor(t / l), u = (t / l - g) * 6, a = rnd(i, g) * TAU;
            if (u < 1) bolt(.5 + cos(a) * wide * .8, .3 + rnd(i, g + 2) * wide * .3, .5 + sin(a) * wide * .8, wide * .16, i * 31 + g, 1 - u, big * .3);
        }
    }
    /** A spark that jumps, in square steps. */
    private void bolt(double x, double y, double z, double l, double seed, double a, double big) {
        double dx = rnd(seed, 1) - .5, dy = rnd(seed, 2) - .3, dz = rnd(seed, 3) - .5, px = x, py = y, pz = z;
        for (int i = 0; i < 9; i++) {
            px += (dx * .6 + (rnd(seed + i, 4) - .5) * .9) * l / 4;
            py += (dy * .6 + (rnd(seed + i, 5) - .5) * .9) * l / 4;
            pz += (dz * .6 + (rnd(seed + i, 6) - .5) * .9) * l / 4;
            light.dot(px, py, pz, big * (1.3 - i * .08), Picture.SQUARE, i % 3 == 0 ? new double[]{.92, .98, 1} : new double[]{.55, .82, 1}, a);
        }
        light.dot(x, y, z, l * 1.1, Picture.GLOW, new double[]{.35, .60, 1}, a * .4);
    }
    /** Pollen that glows a little, and petals that come down through it. */
    private void spring(double wide, double k) {
        double big = .24;
        for (int i = 0, n = (int) round(26 * k); i < n; i++) {
            double l = 5 + 3 * rnd(i, 1), run = t / l + rnd(i, 2), g = floor(run), u = run - g, a = rnd(i, g) * TAU + u * .8, o = wide * (.25 + .85 * rnd(i, g + 3));
            leaf(.5 + cos(a) * o + .5 * sin(t * 1.2 + i), wide * (.95 + .3 * rnd(i, 5)) * (1 - u) + .15, .5 + sin(a) * o, big * (.8 + .5 * rnd(i, 6)), Picture.PETAL, pick(BLOOM, i), min(min(1, u * 6), (1 - u) * 8), t * .9 + i, t * 1.8 + i * 2);
        }
        for (int i = 0, n = (int) round(30 * k); i < n; i++) {
            double a = rnd(i, 8) * TAU + .15 * t * (rnd(i, 9) - .5), o = wide * (.2 + rnd(i, 10)), f = .35 + .65 * pow(max(0, sin(t * 1.4 + i * 5)), 2);
            double x = .5 + cos(a) * o + .3 * sin(t * .6 + i), y = .3 + wide * .55 * rnd(i, 11) + .35 * sin(t * .8 + i * 3), z = .5 + sin(a) * o;
            light.dot(x, y, z, big * .32, Picture.SQUARE, i % 3 == 0 ? new double[]{1, .92, .55} : new double[]{.86, 1, .42}, f * .9);
            if (i % 5 == 0) light.dot(x, y, z, big * 2.2, Picture.GLOW, new double[]{.6, .9, .25}, f * .22);
        }
    }
    /** Snow that turns about it, and glints in the ice. */
    private void frost(double wide, double k) {
        double big = .15;
        for (int i = 0, n = (int) round(46 * k); i < n; i++) {
            double l = 4.5 + 3 * rnd(i, 1), run = t / l + rnd(i, 2), g = floor(run), u = run - g, a = rnd(i, g) * TAU + u * 1.5, o = wide * (.25 + .9 * rnd(i, g + 3));
            solid.dot(.5 + cos(a) * o, wide * .9 * (1 - u) + .1, .5 + sin(a) * o, big * (.6 + .8 * rnd(i, 6)) * sqrt(unit(min(u * 6, (1 - u) * 8))), i % 3 == 0 ? Picture.FLAKE : Picture.SQUARE, WHITE, 1, i % 3 == 0 ? t * .4 + i : 0);
        }
        for (int i = 0, n = (int) round(10 * k); i < n; i++) {
            double l = 1.6 + rnd(i, 12), run = t / l + rnd(i, 13), g = floor(run), u = run - g, a = PI + rnd(i, g) * PI, o = wide * (.7 + .2 * rnd(i, g + 4));
            light.dot(.5 + cos(a) * o, .4 + rnd(i, g + 6) * wide * .55, .5 + sin(a) * o, big * 2.4 * bump(u * 2.5), Picture.GLINT, new double[]{.80, .94, 1}, .9);
        }
    }
    /** The ring of northern lights: thick here, thin there, slowly round; {@code open}: how far it has gone outward. */
    private void aurora(double high, double wide, double k, double open, double tall) {
        if (k <= .01) return;
        int n = 72;
        double[][] p = new double[n + 1][];
        for (int i = 0; i <= n; i++) {
            double a = i * TAU / n, q = a + t * .13, wave = sin(q * 3 + t * .5) * .5 + sin(q * 5 - t * .37) * .3, o = wide * (1 + open) + wide * .06 * wave;
            p[i] = new double[]{cos(a) * o, high + .075 * wide * wave, sin(a) * o, .30 + .7 * pow(.5 + .5 * sin(q * 2 + 1.3 * sin(t * .21)), 1.4), .5 + .5 * sin(q + t * .3), .75 + .35 * sin(q * 9 + t)};
        }
        double u = (Picture.CURTAIN.ordinal() + .5) / 16;
        for (int s = 0; s < 2; s++) for (int j = 0; j < n; j++) {
            double in = s == 0 ? 1 : .94, w = s == 0 ? 1 : .5;
            veil(p[j], in, w, k, wide, tall, u, true);
            veil(p[j], in, w, k, wide, tall, u, false);
            veil(p[j + 1], in, w, k, wide, tall, u, false);
            veil(p[j + 1], in, w, k, wide, tall, u, true);
        }
    }
    private void veil(double[] p, double in, double w, double k, double wide, double tall, double u, boolean top) {
        double[] c = new double[3];
        for (int i = 0; i < 3; i++) c[i] = lerp(lerp(NORTH[0][i], NORTH[1][i], p[4]), NORTH[2][i], top ? .7 : 0);
        double h = wide * .36 * tall * p[5] * (w < 1 ? .7 : 1);
        light.corner(.5 + p[0] * in, p[1] + (top ? h : 0), .5 + p[2] * in, u, (top ? .03 : .97) / 8, c, p[3] * k * .55 * w);
    }
}
