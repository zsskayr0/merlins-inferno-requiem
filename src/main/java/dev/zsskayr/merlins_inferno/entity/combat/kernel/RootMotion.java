package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * How a move carries the body, ticks {@code from}..{@code to} included. The clips are authored in place: every block the
 * body travels is integrated here, on the server, against the world's collision.
 */
public sealed interface RootMotion {
    int from();

    int to();

    default boolean runs(int tick) {
        return tick >= from() && tick <= to();
    }

    default int ticks() {
        return to() - from() + 1;
    }

    /**
     * A step in the body's own frame: {@code forward} and {@code strafe} blocks in all. A {@code sided} step goes to the
     * side chosen when the move began ({@code strafe} is then its length). A step forward stops once the gap to the
     * target is down to {@code keepGap}: the body closes in, it does not walk through whoever it strikes.
     */
    record Step(int from, int to, double forward, double strafe, boolean sided, double keepGap) implements RootMotion {
        public static Step forward(int from, int to, double blocks, double keepGap) {
            return new Step(from, to, blocks, 0, false, keepGap);
        }

        public static Step back(int from, int to, double blocks) {
            return new Step(from, to, -blocks, 0, false, 0);
        }

        public static Step aside(int from, int to, double blocks) {
            return new Step(from, to, 0, blocks, true, 0);
        }
    }

    /**
     * A committed charge along the direction frozen at the lock: {@code speed} blocks a tick, past the aim point by
     * {@code overshoot}, never farther than {@code max}. It does not steer.
     */
    record Dash(int from, int to, double speed, double overshoot, double max) implements RootMotion {
    }

    /** Straight up by {@code height} blocks, or as far as the ceiling allows. */
    record Rise(int from, int to, double height) implements RootMotion {
    }

    /** Down onto aim point 1, arriving on the last tick. */
    record Dive(int from, int to) implements RootMotion {
    }
}
