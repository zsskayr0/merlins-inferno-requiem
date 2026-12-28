package dev.zsskayr.merlins_inferno.entity.creature.scene;

/**
 * Something to look at or to bring a head to: a point of the scene ({@code of} is then -1 and {@code off} the point), or a place on one of the two.
 * That is a bone and how far from its joint in blocks, along the bone's own axes, or a part of its head, where {@code side} says which cheek.
 * {@code up}: so far from there, in the world.
 */
public record Aim(int of, String bone, Part part, double side, double[] off, double[] up) {
    private static final double[] NONE = {0, 0, 0};
    /** What of a head is brought to something. */
    public enum Part { TIP, CHIN, BROW, CHEEK }

    static Aim at(double... point) { return new Aim(-1, "", Part.TIP, 1, point, NONE); }
    static Aim bone(int of, String bone, double x, double y, double z) { return new Aim(of, bone, Part.TIP, 1, new double[]{x, y, z}, NONE); }
    static Aim eyes(int of) { return bone(of, "head", 0, 0, 0); }
    static Aim part(int of, Part part, double side) { return new Aim(of, "", part, side, NONE, NONE); }
    Aim up(double[] by) { return new Aim(of, bone, part, side, off, by); }
    /** The same on the other side of it. */
    Aim mirrored() { return of < 0 ? this : new Aim(of, bone, part, -side, new double[]{-off[0], off[1], off[2]}, up); }
    public boolean point() { return of < 0; }
}
