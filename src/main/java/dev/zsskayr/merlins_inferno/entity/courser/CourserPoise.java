package dev.zsskayr.merlins_inferno.entity.courser;

import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What a Courser does over its clip, kept from tick to tick by whoever draws it: it leans into its turns, lies to the slope it runs on, looks at who comes
 * near, and blinks. Drawing only.
 */
public final class CourserPoise {
    /** Blocks ahead of and behind its middle at which the ground under a run is read. */
    private static final double FRONT = 1.05, BACK = -.35;
    /** Blocks from which it looks at somebody, and the most degrees to a side and up or down. */
    private static final double SEES = 9;
    private static final float ROUND = 95, UP = 34;

    /** One value as it was and as it is. */
    private static final class Eased {
        float now, was;
        void to(float target, float share) {
            was = now;
            now += (target - now) * share;
            if (Math.abs(now) < 1e-4F && target == 0) now = 0;
        }
        float at(float partial) { return was + partial * (now - was); }
    }
    private final Eased bank = new Eased(), slope = new Eased(), yaw = new Eased(), pitch = new Eased(), open = new Eased();
    private final Random random = new Random();
    private LivingEntity seen;
    private int look, blinks = 40, shut;

    /** Degrees it leans, over to its right. */
    public float bank(float partial) { return bank.at(partial); }
    /** Radians its shoulders are higher than its hips. */
    public float slope(float partial) { return slope.at(partial); }
    /** Degrees its head is round to its right, and up. */
    public float yaw(float partial) { return yaw.at(partial); }
    public float pitch(float partial) { return pitch.at(partial); }
    /** Its eyes are shut: it blinks, or a scene has them so. */
    public boolean shut() { return shut > 0; }
    void shuts() { shut = 2; }
    /** 0 to 1: how much of a gallop it is at, which opens the view of a rider. */
    public float rush(float partial) { return open.at(partial); }

    void tick(CourserEntity courser, float turned, boolean off) {
        double pace = Math.abs(courser.pace());
        boolean four = courser.motion().four() && !courser.swims() && !off;
        bank.to((float) Mth.clamp(turned * pace * (four ? 4.2 : 2.6), -14, 14), .3F);
        slope.to(four && !courser.staged() ? ground(courser) : 0, .35F);
        double run = courser.tuning().run(), sprint = courser.tuning().sprint();
        open.to((float) Mth.clamp((pace - run * .9) / (sprint - run * .9), 0, 1), .12F);
        looks(courser, turned, pace);
        if (shut > 0) shut--;
        else if (--blinks <= 0) {
            shut = 2;
            blinks = random.nextInt(4) == 0 ? 6 : 45 + random.nextInt(75);
        }
    }

    private void looks(CourserEntity courser, float turned, double pace) {
        float round = 0, up = 0;
        if (courser.isVehicle()) round = Mth.clamp(turned * 4, -22, 22); // into the turn it is ridden through
        else if (!courser.isDeadOrDying() && !courser.down() && !courser.staged() && free(courser.motion().clip()) && pace < .2) {
            if (--look <= 0 || seen != null && (!seen.isAlive() || seen.distanceToSqr(courser) > SEES * SEES * 1.6)) {
                look = 30 + random.nextInt(60);
                // it does not stare: every other time it goes back to its own
                seen = seen != null && random.nextInt(3) == 0 ? null : nearest(courser);
            }
            if (seen != null) {
                Vec3 from = courser.local(1.4, 0).add(0, 1.9 * courser.getScale(), 0), to = seen.getEyePosition().subtract(from);
                float at = Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - courser.yBodyRot);
                if (Math.abs(at) < ROUND + 25) {
                    round = Mth.clamp(at, -ROUND, ROUND);
                    up = Mth.clamp((float) (Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG), -UP, UP);
                }
            }
        } else seen = null;
        yaw.to(round, .16F);
        pitch.to(up, .16F);
    }
    private static boolean free(CourserClip clip) {
        return switch (clip) { case IDLE, IDLE_ALERT, WALK, WALK_LOADED, SIT, LIE, TIRED, TURN_LEFT, TURN_RIGHT -> true; default -> false; };
    }
    private static LivingEntity nearest(CourserEntity courser) {
        LivingEntity best = null;
        double far = SEES * SEES;
        for (Player player : courser.level().players()) {
            double d = player.distanceToSqr(courser);
            if (d < far && !player.isSpectator() && !player.isInvisible()) {
                best = player;
                far = d;
            }
        }
        return best;
    }

    private static float ground(CourserEntity courser) {
        double size = courser.getScale(), front = under(courser, FRONT), back = under(courser, BACK);
        return (float) Mth.clamp(Math.atan2(front - back, (FRONT - BACK) * size), -.55, .55);
    }
    private static double under(CourserEntity courser, double ahead) {
        Vec3 at = courser.local(ahead, 0);
        var pos = new BlockPos.MutableBlockPos();
        for (int y = Mth.floor(courser.getY() + 1.2); y >= Mth.floor(courser.getY() - 1.6); y--) {
            pos.set(Mth.floor(at.x), y, Mth.floor(at.z));
            var shape = courser.level().getBlockState(pos).getCollisionShape(courser.level(), pos);
            if (!shape.isEmpty()) return y + shape.max(Direction.Axis.Y) - courser.getY();
        }
        return 0; // over an edge it stays level
    }
}
