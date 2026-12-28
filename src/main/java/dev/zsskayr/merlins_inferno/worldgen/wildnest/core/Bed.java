package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

import java.util.ArrayList;
import java.util.List;

/** The nest of one pair: where it lies, how wide it is, where it looks, and how old those are who sleep in it. */
public final class Bed {
    /** The middle of it; {@code y} is the floor they lie on. */
    public int x, y, z;
    /** From the middle to the rim, in blocks. */
    public double wide;
    /** Where it opens to: 0 is east, a quarter turn is south. */
    public double facing = Shapes.FRONT;
    public final int days, eggs;
    /** On which side of her he lies: 1 or -1. */
    public final int side;
    /** From nose to tail, in blocks. */
    double length;
    final List<double[]> doors = new ArrayList<>();

    Bed(double x, double y, double z, int days, int eggs, int side) {
        this.x = Shapes.round(x); this.y = Shapes.round(y); this.z = Shapes.round(z);
        this.days = days; this.eggs = eggs; this.side = side;
    }
    Bed looking(double facing) { this.facing = facing; return this; }
    double from(double x, double z) { return Shapes.hypot(x - this.x, z - this.z); }
    /** Which way it lies from the middle of the mountain, the back of it being 0. */
    double turn() { return Shapes.atan2(x, -(z + 2)); }
    double out() { return Shapes.hypot(x, z + 2); }
}
