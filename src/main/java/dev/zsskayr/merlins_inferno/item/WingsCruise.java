package dev.zsskayr.merlins_inferno.item;

import java.util.function.Predicate;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The mod's wings held open: a glide that keeps its height and its speed and goes where the view points, up and down left out.
 * What it has over the pair's own cruise, from a dive or a boost, it loses little by little, as in any glide.
 */
public final class WingsCruise {
    /** Blocks a tick under which the air does not carry it, and from which it does altogether. */
    private static final double FALLS = .3, CARRIES = .5;
    /** How soon it comes level, and how fast it may turn, radians a tick. */
    private static final double LEVELS = .15, TURNS = Math.toRadians(4);
    /** Whether this player holds them; only the machine that flies the player knows. */
    public static Predicate<Player> held = player -> false;
    /** What those who fly along can cruise at, blocks a tick. */
    public static double along = Double.MAX_VALUE;

    private WingsCruise() {}

    /** The speed these keep to, blocks a tick: what they come to in a long shallow glide. */
    public static double cruise(double glide) { return .0135 / (1 - glide); }

    /** How it goes on from {@code was}; {@code falling}: how it would if nobody held them; {@code yaw}: where they look, in the game's degrees. */
    public static Vec3 fly(Vec3 was, Vec3 falling, float yaw, double glide, double along) {
        double speed = was.length(), carried = Mth.clamp((speed - FALLS) / (CARRIES - FALLS), 0, 1);
        if (carried <= 0) return falling;
        double most = Math.min(cruise(glide), along);
        if (speed > most) speed = Math.max(most, speed * glide);
        double up = was.y * (1 - LEVELS), flat = Math.sqrt(Math.max(0, speed * speed - up * up)), to = Math.toRadians(yaw);
        // straight up or down there is no way it is going yet but that of the view
        double from = was.horizontalDistanceSqr() < 1e-4 ? to : Math.atan2(-was.x, was.z);
        double way = from + Mth.clamp(Math.IEEEremainder(to - from, 2 * Math.PI) * .12, -TURNS, TURNS);
        return falling.lerp(new Vec3(-Math.sin(way) * flat, up, Math.cos(way) * flat), carried);
    }
}
