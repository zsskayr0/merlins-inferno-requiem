package dev.zsskayr.merlins_inferno.client;

/**
 * Where to look at a Box that stands in the world from, so that it fills a given place in the window: in front of it,
 * {@code away} blocks from its front rim, {@code above} degrees over it.
 *
 * @param pitch how far the look goes down, in degrees
 * @param focal the lens: how many units of the window one block takes at a distance of one block
 */
record PandoraLens(double away, double above, double pitch, double focal) {
    /** Of the Box in the world, in blocks: how high its rim is, and how far its front and its back are from the middle. */
    static final double RIM = 20 / 32D, HALF_DEEP = 14 / 32D;

    /** The rim comes to lie {@code below} units under the middle of the window, and the open lid is {@code unit} units a block. */
    static PandoraLens fit(double away, double above, double below, double unit) {
        double pitch = above, focal = unit * away;
        for (int i = 0; i < 24; i++) {
            pitch = above - Math.toDegrees(Math.atan(below / focal));
            focal = unit * depth(away, above, pitch, 2 * HALF_DEEP);
        }
        return new PandoraLens(away, above, pitch, focal);
    }

    private static double depth(double away, double above, double pitch, double behind) {
        return away * Math.cos(Math.toRadians(above - pitch)) + behind * Math.cos(Math.toRadians(pitch));
    }
    /** Units a block takes that far behind the front rim. */
    double unit(double behind) { return focal / depth(away, above, pitch, behind); }
    /** Half the window's height, as the tangent of the angle it is seen at. */
    double tan(double height) { return height / 2 / focal; }
}
