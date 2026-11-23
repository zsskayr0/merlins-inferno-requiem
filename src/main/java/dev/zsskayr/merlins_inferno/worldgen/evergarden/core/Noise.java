package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.SplittableRandom;

/** Seeded 2D gradient noise and the integer hash the Evergarden core uses. Immutable, shared by every thread. */
public final class Noise {
    private final int[] perm = new int[512];

    public Noise(long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        int[] p = new int[256];
        for (int i = 0; i < 256; i++) {
            p[i] = i;
        }
        for (int i = 255; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) {
            perm[i] = p[i & 255];
        }
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double grad(int h, double x, double y) {
        switch (h & 7) {
            case 0: return x + y;
            case 1: return -x + y;
            case 2: return x - y;
            case 3: return -x - y;
            case 4: return x;
            case 5: return -x;
            case 6: return y;
            default: return -y;
        }
    }

    /** One octave, about -1..1. */
    public double noise(double x, double y) {
        double fx = Math.floor(x), fy = Math.floor(y);
        int xi = (int) fx & 255, yi = (int) fy & 255;
        double xf = x - fx, yf = y - fy;
        double u = fade(xf), v = fade(yf);
        int a = perm[xi] + yi, b = perm[xi + 1] + yi;
        int aa = perm[a], ab = perm[a + 1], ba = perm[b], bb = perm[b + 1];
        double x1 = grad(aa, xf, yf) + u * (grad(ba, xf - 1, yf) - grad(aa, xf, yf));
        double x2 = grad(ab, xf, yf - 1) + u * (grad(bb, xf - 1, yf - 1) - grad(ab, xf, yf - 1));
        return 1.4 * (x1 + v * (x2 - x1));
    }

    /** Octave sum (lacunarity 2, gain 0.5) normalised to about -1..1. */
    public double fbm(double x, double y, int octaves) {
        double sum = 0, amp = 1, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x, y);
            norm += amp;
            amp *= 0.5;
            x = x * 2.0 + 17.31;
            y = y * 2.0 - 9.73;
        }
        return sum / norm;
    }

    public static double smoothstep(double a, double b, double x) {
        double t = (x - a) / (b - a);
        t = t < 0 ? 0 : t > 1 ? 1 : t;
        return t * t * (3 - 2 * t);
    }

    public static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    public static long hash(long seed, long a, long b, long salt) {
        long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ Long.rotateLeft(b * 0xC2B2AE3D27D4EB4FL, 31) ^ (salt * 0x165667B19E3779F9L);
        h ^= h >>> 30;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 27;
        h *= 0x94D049BB133111EBL;
        h ^= h >>> 31;
        return h;
    }

    /** 0..1 from a hash. */
    public static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }
}
