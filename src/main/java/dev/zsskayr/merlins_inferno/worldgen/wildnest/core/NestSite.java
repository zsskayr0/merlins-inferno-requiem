package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

/** Where a nest is: which, the column its middle stands in, how high its lowest layer lies, and by how many quarters it is turned. */
public record NestSite(WildNests.Kind kind, int size, int seed, int x, int y, int z, int turn) {
    private static final int[] COS = {1, 0, -1, 0}, SIN = {0, 1, 0, -1};

    int worldX(int i, int k) { return x + i * COS[turn] - k * SIN[turn]; }
    int worldZ(int i, int k) { return z + i * SIN[turn] + k * COS[turn]; }
    int localX(int wx, int wz) { return (wx - x) * COS[turn] + (wz - z) * SIN[turn]; }
    int localZ(int wx, int wz) { return (wz - z) * COS[turn] - (wx - x) * SIN[turn]; }
    /** The same for a point, whole numbers being the corners of blocks: turned about the middle of its column. */
    double[] world(double i, double k) {
        double a = i - .5, b = k - .5;
        return new double[]{x + .5 + a * COS[turn] - b * SIN[turn], z + .5 + a * SIN[turn] + b * COS[turn]};
    }
    public int reach() { return NestSites.reach(kind, size); }
    /** Whether all that lies so far about that column is the nest's own, and nothing else is to grow there. */
    public boolean holds(int wx, int wz, double about) { return Shapes.hypot(wx - x, wz - z) + about < reach() - (kind == WildNests.Kind.BOREAL ? 20 : 12); }
    /** Which way in the world a way in the nest leads. */
    public double facing(double angle) { return angle + turn * Math.PI / 2; }
}
