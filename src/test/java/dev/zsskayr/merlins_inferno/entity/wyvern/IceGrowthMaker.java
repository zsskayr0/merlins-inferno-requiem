package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;

/** Growths for tests elsewhere, those of the approved preview: page v06, seed 7. */
public final class IceGrowthMaker {
    private IceGrowthMaker() {}
    public static final IceGrowth.Solid FLAT = (x, y, z) -> y < 0, WALL = (x, y, z) -> y < 0 || z < 0, TREE = (x, y, z) -> y < 0 || z < 0 && z >= -2 && x >= -1 && x < 1;

    public static IceGrowth flat(int seed, double size) { return on(seed, size, FLAT); }
    /** On a ground that is at nothing in the middle. */
    public static IceGrowth on(int seed, double size, IceGrowth.Solid ground) {
        return new IceGrowth.Thicket(new double[3], new double[]{0, 1, 0}, Vec.unit(new double[]{0, 3.1, 11.4}), size, seed, ground, false).grow();
    }
    static IceGrowth.Thicket before(int seed, double size, IceGrowth.Solid what, boolean thin) {
        var out = new IceGrowth.Thicket(new double[]{0, 6.5, 0}, new double[]{0, 0, 1}, Vec.unit(new double[]{0, -3.4, 11.4}), size, seed, what, thin);
        out.room = 8.3;
        out.floor = 0;
        return out;
    }
    public static IceGrowth wall(int seed) { return before(seed, 1, WALL, false).grow(); }
    public static IceGrowth tree(int seed) { return before(seed, 1, TREE, true).grow(); }
    public static IceGrowth cage(int seed) { return IceGrowth.cage(seed, 0, 0, .6, 1.95, (x, z) -> 0); }
}
