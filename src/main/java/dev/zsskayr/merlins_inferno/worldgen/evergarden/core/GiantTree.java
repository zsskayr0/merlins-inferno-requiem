package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * The shape of one monumental tree of the Evergarden, 40 to 85 blocks tall: a tapered trunk with a root flare, limbs
 * and a crown, as a set of voxels around the foot of the trunk. A pure function of a seed and a {@link Kind}, so
 * every chunk the tree spans rebuilds the same tree and places only its own part.
 */
public final class GiantTree {
    public static final byte LOG_Y = 1, LOG_X = 2, LOG_Z = 3, LEAVES = 4;

    /** The families that grow monumental. Same logs as the common trees; no new timber. */
    public enum Kind {
        OAK(42, 60, 3.4, 22, false),
        DARK_OAK(44, 62, 4.0, 24, false),
        ASHWOOD(40, 54, 3.0, 19, false),
        BIRCH(40, 56, 2.4, 14, false),
        SPRUCE(60, 85, 3.6, 13, true);

        final int minHeight, maxHeight;
        final double trunk, crown;
        final boolean conifer;

        Kind(int minHeight, int maxHeight, double trunk, double crown, boolean conifer) {
            this.minHeight = minHeight;
            this.maxHeight = maxHeight;
            this.trunk = trunk;
            this.crown = crown;
            this.conifer = conifer;
        }

        /** Every tree of this kind fits in this radius around its foot and under this height. */
        public int reach() {
            return (int) Math.ceil(crown + 9);
        }

        public int maxHeight() {
            return maxHeight + 8;
        }
    }

    /** How far the trunk and roots reach below the foot, to anchor the tree on a slope. */
    public static final int ROOT_DEPTH = 8;
    private static final int BIAS = 512;

    /** Offsets from the foot of the trunk, packed by {@link #pack}, with the voxel kind of each. */
    public final int[] positions;
    public final byte[] kinds;

    private final Map<Integer, Byte> voxels = new HashMap<>();
    private final SplittableRandom random;

    public GiantTree(Kind kind, long seed) {
        random = new SplittableRandom(seed ^ kind.ordinal() * 0x9E3779B97F4A7C15L);
        int height = kind.minHeight + random.nextInt(kind.maxHeight - kind.minHeight + 1);
        if (kind.conifer) {
            conifer(kind, height);
        } else {
            broadleaf(kind, height);
        }
        positions = new int[voxels.size()];
        kinds = new byte[voxels.size()];
        int i = 0;
        for (Map.Entry<Integer, Byte> e : voxels.entrySet()) {
            positions[i] = e.getKey();
            kinds[i++] = e.getValue();
        }
    }

    public static int pack(int x, int y, int z) {
        return (x + BIAS) << 20 | (y + BIAS) << 10 | (z + BIAS);
    }

    public static int x(int packed) {
        return (packed >>> 20) - BIAS;
    }

    public static int y(int packed) {
        return ((packed >>> 10) & 1023) - BIAS;
    }

    public static int z(int packed) {
        return (packed & 1023) - BIAS;
    }

    private void log(int x, int y, int z, byte axis) {
        voxels.put(pack(x, y, z), axis);
    }

    private void leaf(int x, int y, int z) {
        voxels.putIfAbsent(pack(x, y, z), LEAVES);
    }

    /** The trunk: a tapered column that sways a little, flaring into roots at the foot. Returns the top centre. */
    private double[] trunk(Kind kind, int top, double topRadius) {
        double phaseX = random.nextDouble() * 6.283, phaseZ = random.nextDouble() * 6.283, sway = 1.0 + random.nextDouble() * 1.4;
        double cx = 0, cz = 0;
        for (int y = -ROOT_DEPTH; y <= top; y++) {
            double t = Math.max(0, y) / (double) top;
            cx = sway * Math.sin(phaseX + t * 3.1) * t;
            cz = sway * Math.sin(phaseZ + t * 2.6) * t;
            double r = kind.trunk + (topRadius - kind.trunk) * t + (y < 7 ? (7 - Math.max(y, 0)) * 0.32 : 0);
            disc(cx, y, cz, r, LOG_Y);
        }
        int roots = 5 + random.nextInt(3);
        for (int i = 0; i < roots; i++) {
            double a = i * 6.283 / roots + random.nextDouble() * 0.5;
            double length = kind.trunk * (2.0 + random.nextDouble() * 1.4);
            line(Math.cos(a) * kind.trunk * 0.7, 3 + random.nextInt(3), Math.sin(a) * kind.trunk * 0.7,
                    Math.cos(a) * (kind.trunk + length), -3, Math.sin(a) * (kind.trunk + length), 1.5, 0.9);
        }
        return new double[] {cx, cz};
    }

    private void disc(double cx, int y, double cz, double r, byte kind) {
        int lo = (int) Math.floor(-r), hi = (int) Math.ceil(r);
        for (int dx = lo; dx <= hi; dx++) {
            for (int dz = lo; dz <= hi; dz++) {
                int x = (int) Math.round(cx) + dx, z = (int) Math.round(cz) + dz;
                double ox = x - cx, oz = z - cz;
                if (ox * ox + oz * oz <= r * r) {
                    if (kind == LEAVES) {
                        leaf(x, y, z);
                    } else {
                        log(x, y, z, kind);
                    }
                }
            }
        }
    }

    /** A limb of logs from one point to another, thinning along the way. */
    private void line(double x0, double y0, double z0, double x1, double y1, double z1, double r0, double r1) {
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        byte axis = Math.abs(dy) >= Math.abs(dx) && Math.abs(dy) >= Math.abs(dz) ? LOG_Y : Math.abs(dx) >= Math.abs(dz) ? LOG_X : LOG_Z;
        int steps = Math.max(1, (int) Math.ceil(length * 2));
        for (int s = 0; s <= steps; s++) {
            double t = s / (double) steps, r = r0 + (r1 - r0) * t;
            double px = x0 + dx * t, py = y0 + dy * t, pz = z0 + dz * t;
            int reach = (int) Math.ceil(r);
            for (int ax = -reach; ax <= reach; ax++) {
                for (int ay = -reach; ay <= reach; ay++) {
                    for (int az = -reach; az <= reach; az++) {
                        if (ax * ax + ay * ay + az * az <= r * r) {
                            log((int) Math.round(px) + ax, (int) Math.round(py) + ay, (int) Math.round(pz) + az, axis);
                        }
                    }
                }
            }
        }
    }

    /** A cloud of leaves, flattened, with a ragged edge. */
    private void blob(double cx, double cy, double cz, double r) {
        double ry = r * 0.62;
        int reach = (int) Math.ceil(r);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = (int) -Math.ceil(ry); dy <= Math.ceil(ry); dy++) {
                    double d = (dx * dx + dz * dz) / (r * r) + (dy * dy) / (ry * ry);
                    if (d <= 1.0 && (d < 0.72 || random.nextInt(3) != 0)) {
                        leaf((int) Math.round(cx) + dx, (int) Math.round(cy) + dy, (int) Math.round(cz) + dz);
                    }
                }
            }
        }
    }

    private void broadleaf(Kind kind, int height) {
        int crownBase = (int) (height * (0.42 + random.nextDouble() * 0.1));
        int top = (int) (height * 0.82);
        double[] centre = trunk(kind, top, kind.trunk * 0.45);
        int limbs = 8 + random.nextInt(5);
        double turn = random.nextDouble() * 6.283;
        for (int i = 0; i < limbs; i++) {
            double t = i / (double) (limbs - 1);
            double y0 = crownBase + (top - crownBase) * t;
            double a = turn + i * 2.39996 + (random.nextDouble() - 0.5) * 0.6;
            // low limbs reach far and nearly level, high ones climb
            double length = kind.crown * (0.95 - 0.5 * t) * (0.8 + random.nextDouble() * 0.3);
            double rise = length * (0.18 + 0.6 * t + random.nextDouble() * 0.15);
            double trunkT = y0 / top;
            double sx = centre[0] * trunkT, sz = centre[1] * trunkT;
            double ex = sx + Math.cos(a) * length, ey = y0 + rise, ez = sz + Math.sin(a) * length;
            double mx = sx + Math.cos(a) * length * 0.55, my = y0 + rise * 0.3, mz = sz + Math.sin(a) * length * 0.55;
            double thick = 1.9 - 0.8 * t;
            line(sx, y0, sz, mx, my, mz, thick, thick * 0.7);
            line(mx, my, mz, ex, ey, ez, thick * 0.7, 0.7);
            blob(ex, ey + 1, ez, 5.0 + random.nextDouble() * 2.5);
            blob(mx, my + 2, mz, 4.0 + random.nextDouble() * 2.0);
            // a fork off the middle of the limb
            double fa = a + (random.nextBoolean() ? 0.8 : -0.8), fl = length * 0.5;
            double fx = mx + Math.cos(fa) * fl, fy = my + rise * 0.5, fz = mz + Math.sin(fa) * fl;
            line(mx, my, mz, fx, fy, fz, thick * 0.55, 0.6);
            blob(fx, fy + 1, fz, 4.5 + random.nextDouble() * 2.0);
        }
        blob(centre[0], top + 3, centre[1], 7.0 + random.nextDouble() * 2.0);
        blob(centre[0], height - 3.0, centre[1], 5.0);
    }

    private void conifer(Kind kind, int height) {
        double[] centre = trunk(kind, height - 4, 0.8);
        int skirt = (int) (height * (0.2 + random.nextDouble() * 0.08));
        for (int y = skirt; y < height; y++) {
            double t = (y - skirt) / (double) (height - skirt), trunkT = y / (double) (height - 4);
            double cx = centre[0] * Math.min(1, trunkT), cz = centre[1] * Math.min(1, trunkT);
            // tiers: the boughs swell and thin every few blocks on the way up
            double tier = 0.72 + 0.28 * Math.abs(Math.sin(y * 0.9));
            double r = (kind.crown * Math.pow(1.0 - t, 0.85) + 1.2) * tier;
            ragged(cx, y, cz, r);
            if (y % 4 == 0 && r > 4) {
                int boughs = 5 + random.nextInt(3);
                for (int b = 0; b < boughs; b++) {
                    double a = b * 6.283 / boughs + random.nextDouble();
                    line(cx, y, cz, cx + Math.cos(a) * r * 0.6, y - 1, cz + Math.sin(a) * r * 0.6, 0.9, 0.5);
                }
            }
        }
        for (int y = height; y < height + 3; y++) {
            leaf((int) Math.round(centre[0]), y, (int) Math.round(centre[1]));
        }
    }

    private void ragged(double cx, int y, double cz, double r) {
        int reach = (int) Math.ceil(r);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= r && (d < r - 1.5 || random.nextInt(3) != 0)) {
                    leaf((int) Math.round(cx) + dx, y, (int) Math.round(cz) + dz);
                }
            }
        }
    }
}
