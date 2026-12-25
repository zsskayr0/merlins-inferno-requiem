package dev.zsskayr.merlins_inferno.item.wyvern;

import net.minecraft.world.phys.Vec3;

/** The reach of a stroke of the Gale Fan, and what it does to whoever is in it. */
public final class GaleStroke {
    /** Blocks it reaches, and how far off its middle, as a cosine. */
    public static final double REACH = 8;
    private static final double OPEN = Math.cos(Math.toRadians(40));
    /** What throws somebody on level ground eight blocks back: blocks a tick, away and up. */
    static final double AWAY = 1.5, UP = .42;
    private GaleStroke() {}

    /** Whether something that far from the eye, itself {@code half} to each side, is before it. */
    static boolean before(Vec3 to, Vec3 look, double half) {
        double far = to.length();
        return far - half <= REACH && (far <= half + .5 || to.dot(look) / far >= OPEN);
    }
}
