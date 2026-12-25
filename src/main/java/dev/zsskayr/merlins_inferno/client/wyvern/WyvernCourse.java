package dev.zsskayr.merlins_inferno.client.wyvern;

/**
 * Where a wyvern on its feet is walked to. A and D turn it as the mouse does, for as long as they are held, and the view goes
 * along with it; while the view is free, or the hands are on something else, they turn the animal alone.
 */
final class WyvernCourse {
    /** Degrees a tick it is brought round at the most, at a walk and at a run, ticks until it is, and how far it may get ahead of the animal. */
    static final float WALKING = 4.6F, RUNNING = 3.7F, AHEAD = 40;
    static final int EASES = 5;

    private float course, turns;
    private boolean apart;

    void end() {
        turns = 0;
        apart = false;
    }
    /** What the view has to be turned by before anything reads it, in the game's degrees; {@code side} is 1 to the left. */
    float turn(float side, boolean running, boolean free, float heading, float look) {
        float most = running ? RUNNING : WALKING, wanted = -side * most;
        turns = side == 0 ? 0 : clamp(turns + clamp(wanted - turns, most / EASES), most);
        if (!free) {
            apart = false;
            // not further than the animal can follow
            float off = wrap(look + turns - heading);
            return Math.abs(off) > AHEAD && Math.abs(off) > Math.abs(wrap(look - heading)) ? 0 : turns;
        }
        if (!apart) course = heading;
        apart = true;
        course = heading + clamp(wrap(course + turns - heading), AHEAD);
        return 0;
    }
    /** Where it is to go: after the view, or on by itself. */
    float yaw(float look) { return apart ? course : look; }

    private static float clamp(float value, float most) { return Math.max(-most, Math.min(most, value)); }
    private static float wrap(float degrees) { return (float) (degrees - 360 * Math.floor((degrees + 180) / 360)); }
}
