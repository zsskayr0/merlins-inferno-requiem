package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.FastColor;
import net.minecraft.world.phys.Vec3;

/**
 * The lightning on a wyvern that takes up a storm's charge, and what it draws out of the sky: only where it runs, so that it
 * can be drawn on the body, among the particles or in a picture. A shower leaves a spark here and there; in a thunderstorm it
 * runs out along the wings, coils about the neck and the tail and leaps off into the air. All in blocks.
 */
final class WyvernStorm {
    /** One stretch of it. */
    interface Strip { void put(Vec3 a, Vec3 b, double wide, int argb); }
    /** Lightning from its first place to its last, and how wide it is. */
    record Path(Vec3[] at, double wide) {}

    /** What it runs along, from the body outwards, and how far off the bones it coils. */
    private static final String[][] LIMBS = {
            {"chest", "wing_arm_R", "wing_forearm_R", "wing_hand_R", "finger_1a_R", "finger_1b_R"}, {"chest", "wing_arm_L", "wing_forearm_L", "wing_hand_L", "finger_1a_L", "finger_1b_L"},
            {"wing_forearm_R", "wing_hand_R", "finger_3a_R", "finger_3b_R"}, {"wing_forearm_L", "wing_hand_L", "finger_3a_L", "finger_3b_L"},
            {"chest", "neck_1", "neck_2", "neck_3", "neck_4", "neck_5", "head"}, {"body", "pelvis", "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6", "tail_7"}};
    private static final double[] OFF = {.26, .26, .2, .2, .62, .5};
    /** Ticks a run takes from one end to the other. */
    private static final float RUN = 7;

    /** The corner of each digit and of each blade of the tail's fan that is farthest from its joint, and the joints of the limbs. */
    record Anchors(int[] tips, int[] owners, int[][] limbs) {}
    private static final Map<WyvernModel, Anchors> ANCHORS = new WeakHashMap<>();
    static Anchors anchors(WyvernModel model) {
        return ANCHORS.computeIfAbsent(model, m -> {
            int[] tips = new int[16], owners = new int[16];
            for (int i = 0; i < 16; i++) {
                int bone = owners[i] = m.bone((i < 8 ? "finger_" : "fin_") + (i % 4 + 1) + "b_" + (i / 4 % 2 == 0 ? "R" : "L"));
                double most = -1;
                for (int q = 0; q < m.owner.length; q++) if (m.owner[q] == bone) for (int p = q * 12; p < q * 12 + 12; p += 3) {
                    double far = Vec.len(new double[]{m.points[p] - m.pivot[bone][0], m.points[p + 1] - m.pivot[bone][1], m.points[p + 2] - m.pivot[bone][2]});
                    if (far <= most) continue;
                    most = far;
                    tips[i] = p;
                }
            }
            int[][] limbs = new int[LIMBS.length][];
            for (int i = 0; i < limbs.length; i++) {
                limbs[i] = new int[LIMBS[i].length];
                for (int k = 0; k < limbs[i].length; k++) limbs[i][k] = m.bone(LIMBS[i][k]);
            }
            return new Anchors(tips, owners, limbs);
        });
    }

    private WyvernStorm() {}

    /**
     * On its body at {@code now}, in ticks. {@code tips} and {@code limbs} as {@link #anchors} has them, wherever the eye is at
     * nought; {@code how} 0 to 1 as it comes and goes, {@code surge} 0 to 1 while a strike or a bolt runs through it.
     */
    static void body(Vec3[] tips, Vec3[][] limbs, int id, float now, int storm, double how, double surge, int neon, double size, Strip out) {
        boolean thunder = storm == 2;
        double wide = size * (thunder ? 1.65 + .75 * surge : 1 + .5 * surge);
        int turn = (int) (now / 4), shape = (int) (now / 1.5F);
        double left = 1 - now / 4 % 1;
        // from one tip to the next
        double often = thunder ? .8 + .2 * surge : .22 + .4 * surge;
        for (int i = 0; i < 16; i++) {
            if (i % 4 == 3 || hash(i, id, turn) > often) continue;
            Vec3 way = tips[i + 1].subtract(tips[i]);
            double far = way.length();
            if (far < .25 || far > 6 * size) continue;
            int own = i * 31 + shape * 7 + id;
            Vec3[] p = jagged(tips[i], tips[i + 1], 9, .16 * far, own), across = WyvernGale.across(way.scale(1 / far));
            double strong = how * (.45 + .55 * left);
            line(p, wide, strong, neon, out);
            line(new Vec3[]{p[4], p[4].add(way.scale(.16)).add(across[0].scale((hash(9, own, 2) - .5) * far * .5))}, wide * .7, strong, neon, out);
        }
        // running out along a limb, about its bones
        for (int i = 0; i < limbs.length; i++) for (int lane = 0; lane < (thunder ? 3 : 1); lane++) {
            float at = now / RUN + (float) hash(i, id, 50 + lane);
            int round = (int) at, own = i * 57 + lane * 911 + id + round * 13;
            if (hash(own, round, 3) > (thunder ? .72 + .28 * surge : .14 + .3 * surge)) continue;
            double done = at % 1, long_ = (thunder ? .55 : .42) + .3 * surge, from = done * (1 + long_) - long_;
            Vec3[] p = coil(limbs[i], Math.max(0, from), Math.min(1, from + long_), OFF[i] * size, own, shape);
            if (p != null) line(p, wide * (i < 4 ? 1 : .85), how * Math.min(1, 1.6 - done), neon, out);
        }
        // and off the tips into the air
        int leap = (int) (now / 3);
        for (int i = 0; i < 16; i++) {
            if (hash(i, id + 7, leap) > (thunder ? .22 + .32 * surge : .3 * surge * surge)) continue;
            Vec3[] limb = limbs[i < 4 ? 0 : i < 8 ? 1 : 5];
            Vec3 away = tips[i].subtract(limb[limb.length - (i < 8 ? 3 : 2)]).normalize();
            Vec3[] across = WyvernGale.across(away);
            Vec3 end = tips[i].add(away.scale(size * (.9 + 1.5 * hash(i, leap, 1) + surge))).add(across[0].scale((hash(i, leap, 2) - .5) * 1.8 * size)).add(across[1].scale((hash(i, leap, 4) - .5) * 1.8 * size));
            line(jagged(tips[i], end, 6, .32 * size, i * 77 + shape + id), wide * .8, how * .9, neon, out);
        }
    }
    /** How bright the veins are at a place, that far from the chest: in a thunderstorm the charge goes out through them in waves. */
    static double veins(double far, double size, float now, int storm, double how, double surge) {
        if (storm < 2) return how;
        double wave = .5 + .5 * Math.sin(far / size * 1.35 - now * .85);
        return how * Math.min(1, .72 + .4 * wave * wave * wave + .3 * surge);
    }
    /** A second light on them, for as long as a thunderstorm holds it and brighter while a strike runs through it. */
    static double again(int storm, double how, double surge) { return Math.max(storm == 2 ? .34 * how : 0, surge * .8); }
    /** How much of a strike is left in it, that many ticks later. */
    static double surge(double since) { return since < 0 || since > 40 ? 0 : Math.exp(-since / 9) * (since < 7 && hash((int) since, 5, 1) < .3 ? .55 : 1); }

    /** Out of the sky onto a place: the bolt itself, and the branches it lets go on its way. A new way every third tick. */
    static List<Path> strike(Vec3 to, int seed, int tick) {
        int own = seed + tick / 3 * 101;
        Vec3 from = to.add((hash(1, seed, 0) - .5) * 26, 58, (hash(2, seed, 0) - .5) * 26);
        List<Path> all = new ArrayList<>();
        Vec3[] p = jagged(from, to, 26, 4.2, own);
        all.add(new Path(p, .52));
        for (int i = 0; i < 5; i++) {
            int k = 4 + (int) (hash(i, own, 6) * 18);
            double g = hash(i, own, 7) * Math.PI * 2, far = 6 + 9 * hash(i, own, 8);
            all.add(new Path(jagged(p[k], p[k].add(Math.cos(g) * far, -far * (.5 + .6 * hash(i, own, 9)), Math.sin(g) * far), 9, 1.6, own + i * 7 + 3), .26));
        }
        return all;
    }

    /** A broken way between two places, straying up to half of {@code out} to each side. */
    static Vec3[] jagged(Vec3 a, Vec3 b, int parts, double out, int seed) {
        Vec3 way = b.subtract(a);
        Vec3[] across = WyvernGale.across(way.normalize()), p = new Vec3[parts + 1];
        for (int k = 0; k <= parts; k++) {
            double o = k == 0 || k == parts ? 0 : out;
            p[k] = a.add(way.scale(k / (double) parts)).add(across[0].scale((hash(k, seed, 0) - .5) * o)).add(across[1].scale((hash(k, seed, 1) - .5) * o));
        }
        return p;
    }
    /** From one share of a limb's length to another, round and round its bones. */
    private static Vec3[] coil(Vec3[] limb, double from, double to, double off, int seed, int shape) {
        double[] sum = new double[limb.length];
        for (int k = 1; k < limb.length; k++) sum[k] = sum[k - 1] + limb[k].distanceTo(limb[k - 1]);
        double all = sum[limb.length - 1], far = (to - from) * all;
        if (far < .2) return null;
        int parts = Math.max(3, (int) Math.ceil(far / .38));
        double turn = hash(seed, 1, 1) * 6.28, spin = (hash(seed, 2, 1) < .5 ? -1 : 1) * (1.3 + hash(seed, 3, 1));
        Vec3[] p = new Vec3[parts + 1];
        for (int i = 0; i <= parts; i++) {
            double s = from * all + far * i / parts;
            int k = 1;
            while (k < limb.length - 1 && sum[k] < s) k++;
            Vec3 a = limb[k - 1], b = limb[k];
            double long_ = sum[k] - sum[k - 1];
            if (long_ < 1e-4) return null;
            Vec3[] across = WyvernGale.across(b.subtract(a).scale(1 / long_));
            double g = turn + spin * s, o = off * (.75 + .7 * hash(i, seed, shape));
            p[i] = a.lerp(b, (s - sum[k - 1]) / long_).add(across[0].scale(Math.cos(g) * o)).add(across[1].scale(Math.sin(g) * o));
        }
        return p;
    }
    /** Its light about it, its colour, and what burns in the middle. */
    private static void line(Vec3[] p, double wide, double much, int neon, Strip out) {
        for (int pass = 0; pass < 3; pass++) {
            int alpha = (int) (Math.min(1, much) * (pass == 0 ? 46 : pass == 1 ? 120 : 255));
            int colour = alpha << 24 | (pass == 2 ? FastColor.ARGB32.lerp(.6F, 0xFF000000 | neon, -1) : neon) & 0xFFFFFF;
            for (int k = 1; k < p.length; k++) if (p[k].lengthSqr() > 1.5) out.put(p[k - 1], p[k], wide * (pass == 0 ? .16 : pass == 1 ? .07 : .026), colour);
        }
    }
    private static double hash(int a, int b, int c) { return WyvernGale.hash(a, b, c); }
}
