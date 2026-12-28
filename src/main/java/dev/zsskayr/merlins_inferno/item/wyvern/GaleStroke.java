package dev.zsskayr.merlins_inferno.item.wyvern;

import net.minecraft.world.phys.Vec3;

/** The reach of a stroke of the Gale Fan, and what it does to whoever is in it. */
public final class GaleStroke {
    /** Blocks it reaches, and how far off its middle, as a cosine. */
    public static final double REACH = 8;
    private static final double OPEN = Math.cos(Math.toRadians(40));
    /** What throws somebody on level ground eight blocks back: blocks a tick, away and up. */
    static final double AWAY = 1.5, UP = .42;
    /** Blocks a tick past which the fan adds no speed to its bearer: that of a rocket under an elytra. */
    static final double FASTEST = 1.7;
    private GaleStroke() {}

    /** Where the fan would take them, {@code to} from {@code was}: turned as asked, but no faster than they were once past the most. */
    static Vec3 held(Vec3 was, Vec3 to) {
        double most = Math.max(was.length(), FASTEST), now = to.length();
        return now <= most ? to : to.scale(most / now);
    }

    /** Whether something that far from the eye, itself {@code half} to each side, is before it. */
    static boolean before(Vec3 to, Vec3 look, double half) {
        double far = to.length();
        return far - half <= REACH && (far <= half + .5 || to.dot(look) / far >= OPEN);
    }
}
