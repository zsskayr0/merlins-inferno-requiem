package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

/**
 * The Krandal's physics, a tick at a time, independent of Minecraft, rendering and networking. It moves along its own
 * heading and never sideways: on land a heavy body that turns slowly and runs in short bursts, in lava a fast one that
 * glides on its momentum, carves, snaps round and bursts. The entity feeds it one {@link Drive} a tick, whoever is
 * steering (a rider's intent or its own AI), and moves by what comes out.
 */
public final class KrandalLocomotion {
    public enum Medium {
        LAND, SURFACE, DEEP, AIR;
        public boolean lava() { return this == SURFACE || this == DEEP; }
        private static final Medium[] ALL = values();
        public static Medium of(int ordinal) { return ordinal < 0 || ordinal >= ALL.length ? LAND : ALL[ordinal]; }
    }

    /**
     * What is wanted of it: {@code forward} from -1 to 1 (half is the slow pace), {@code heading} the yaw to turn to,
     * and the keys. {@code rise} and {@code dive} only mean something in lava.
     */
    public record Drive(float forward, float heading, boolean sprint, boolean creep, boolean brake, boolean rise, boolean dive,
                        float tilt, boolean sport) {
        public Drive(float forward, float heading, boolean sprint, boolean creep, boolean brake, boolean rise, boolean dive,
                     float tilt) {
            this(forward, heading, sprint, creep, brake, rise, dive, tilt, false);
        }
        /** No tilt: it keeps its depth unless a key says otherwise. */
        public Drive(float forward, float heading, boolean sprint, boolean creep, boolean brake, boolean rise, boolean dive) {
            this(forward, heading, sprint, creep, brake, rise, dive, 0);
        }
        public static Drive idle(float heading) { return new Drive(0, heading, false, false, false, false, false); }
        public boolean moving() { return forward != 0 && !brake; }
    }

    private double pace, lift;
    private float yaw, turned;
    private int burst, snap, snapSide, burstRest;
    private boolean carving, snapped, breached, hard, vertical;

    /** Signed pace along its heading, blocks a tick. */
    public double pace() { return pace; }
    public double lift() { return lift; }
    public float yaw() { return yaw; }
    /** Degrees it turned this tick, positive to its right. */
    public float turned() { return turned; }
    public boolean carving() { return carving; }
    public boolean bursting() { return burst > 0; }
    /** -1 or 1 on the tick a snap turn begins to its left or right, otherwise 0. */
    public int snapStarted() { return snapped ? snapSide : 0; }
    public boolean snapping() { return snap > 0; }
    public boolean breached() { return breached; }
    /** This tick took a hard effort (run, fast swim) or a vertical one (rising or diving at a rush). */
    public boolean hard() { return hard; }
    public boolean vertical() { return vertical; }
    public boolean burstReady() { return burstRest == 0 && burst == 0; }

    public void reset(float heading) {
        pace = lift = 0;
        yaw = heading;
        burst = snap = 0;
    }
    public void yaw(float heading) { yaw = heading; }
    /** What the world allowed after the move: a wall takes the pace with it. */
    public void moved(double actualPace, double actualLift) {
        if (Math.abs(actualPace) < Math.abs(pace)) pace = Math.copySign(Math.abs(actualPace), pace);
        if (Math.abs(actualLift) < Math.abs(lift) - .02) lift = actualLift;
    }
    public void pace(double value) { pace = value; }
    public void lift(double value) { lift = value; }

    /** The burst's rest begins without a burst: the kick that shows it is not to show again at once. */
    public void burstRested() { burstRest = BURST_COOLDOWN; }

    /** The burst: at once to top pace, easing back to a fast swim. Only in lava, and only when it is ready. */
    public boolean burst(Medium medium) {
        if (!medium.lava() || !burstReady()) return false;
        burst = BURST_TICKS;
        burstRest = BURST_COOLDOWN;
        return true;
    }

    public void step(Drive drive, Medium medium, KrandalTuning tuning, boolean winded, double fluidPace) {
        snapped = breached = carving = hard = vertical = false;
        if (burstRest > 0) burstRest--;
        float bend = wrap(drive.heading() - yaw);
        float before = yaw;
        switch (medium) {
            case LAND -> land(drive, tuning, winded, bend);
            case SURFACE, DEEP -> lava(drive, medium, tuning, winded, bend, fluidPace);
            case AIR -> {
                // A leap is ballistic: a little steering, the pace it left with.
                turn(bend, 2);
                lift -= .08;
                pace *= .995;
            }
        }
        turned = wrap(yaw - before);
    }

    private void land(Drive drive, KrandalTuning tuning, boolean winded, float bend) {
        burst = snap = 0;
        boolean run = drive.sprint() && !winded && drive.forward() > 0 && !drive.brake();
        double target = drive.brake() ? 0 : drive.forward() < 0 ? -BACKPEDAL
                : drive.forward() == 0 ? 0 : run ? LAND_SPRINT * tuning.speed()
                : drive.creep() || drive.forward() <= .5F ? CREEP : WALK;
        target *= tuning.landPace();
        // It cannot run across its own length: a sharp bend is walked round first.
        if (target > CREEP && Math.abs(bend) > 60) target = CREEP;
        double rate = target > pace ? (run ? LAND_BURST : LAND_ACCELERATION) * tuning.acceleration()
                : (drive.brake() ? LAND_BRAKE : LAND_COAST) * tuning.braking();
        pace = approach(pace, target, rate);
        double ease = Math.abs(pace) < .02 ? LAND_PIVOT : pace > WALK * 1.5 ? LAND_SPRINT_TURN : LAND_TURN;
        turn(bend, ease * tuning.turn());
        hard = run && pace > WALK * 1.3;
        lift = 0;
    }

    private void lava(Drive drive, Medium medium, KrandalTuning tuning, boolean winded, float bend, double fluidPace) {
        boolean fast = drive.sprint() && !winded && drive.forward() > 0 && !drive.brake();
        double target = drive.brake() ? 0 : drive.forward() < 0 ? -SWIM_SLOW * .5
                : fast ? SWIM_FAST * tuning.speed() : drive.forward() <= .5F || drive.creep() && medium == Medium.SURFACE
                ? SWIM_SLOW : SWIM;
        target *= fluidPace;
        if (burst > 0) {
            // From the burst's peak back down to a fast swim over its length.
            double peak = SWIM_FAST + (BURST - SWIM_FAST) * burst / (double) BURST_TICKS;
            pace = Math.max(pace, peak * tuning.speed() * fluidPace);
            burst--;
        }
        if (drive.forward() == 0 && !drive.brake()) {
            // Nothing asked: it glides on what it has.
            pace *= tuning.keep(GLIDE_KEEP);
            if (Math.abs(pace) < .004) pace = 0;
        } else {
            double rate = target > pace ? (fast ? SWIM_SURGE : SWIM_ACCELERATION) * tuning.acceleration()
                    : (drive.brake() ? SWIM_BRAKE : SWIM_EASE) * tuning.braking();
            pace = approach(pace, target, rate);
        }
        if (snap == 0 && Math.abs(bend) > SNAP_BEND && pace > SNAP_MIN_PACE && drive.forward() > 0 && !drive.brake()) {
            snap = SNAP_TICKS;
            snapSide = bend < 0 ? -1 : 1;
            snapped = true;
        }
        if (snap > 0) {
            // Round in one whip of the body, keeping most of the pace.
            snap--;
            turn(bend, 180.0 / SNAP_TICKS * tuning.turn());
            pace *= tuning.keep(SNAP_KEEP);
            if (Math.abs(wrap(drive.heading() - yaw)) < 2) snap = 0;
        } else {
            carving = Math.abs(bend) > CARVE_BEND && pace > SWIM * .9;
            double ease = carving ? CARVE_TURN : Math.abs(pace) < .1 ? SWIM_PIVOT : pace > SWIM_FAST * .8 ? SWIM_FAST_TURN : SWIM_TURN;
            turn(bend, ease * tuning.turn() * (drive.sport() ? SPORT_TURN : 1));
        }
        hard = fast && pace > SWIM * 1.2;
        // Up and down: held keys, at a rush with the sprint. Nothing held, it keeps its depth.
        boolean rush = drive.sprint() && !winded;
        double wanted = drive.rise() ? ASCEND * (rush ? VERTICAL_RUSH : 1) : drive.dive() ? -DIVE * (rush ? VERTICAL_RUSH : 1) : 0;
        // Where the rider looks, it goes: the view's tilt climbs and dives it, by as much as it is moving.
        boolean tilted = wanted == 0 && drive.tilt() != 0 && pace > 0;
        // The line it swims is the line of the view: at this pace, that many degrees up or down.
        if (tilted) lift = approach(lift, pace * Math.sin(Math.toRadians(drive.tilt() * (drive.sport() ? SPORT_CLIMB : TILT_CLIMB))),
                TILT_EASE * (drive.sport() ? 1.5 : 1));
        else lift = approach(lift, wanted * fluidPace, VERTICAL_EASE);
        vertical = rush && (drive.rise() || drive.dive() || tilted && Math.abs(drive.tilt()) > .5);
        if (medium == Medium.SURFACE && drive.rise() && pace >= BREACH_PACE * fluidPace && !winded) {
            lift = BREACH_LIFT * tuning.breach();
            breached = true;
        }
    }

    private void turn(float bend, double most) {
        yaw = wrap(yaw + (float) Math.max(-most, Math.min(most, bend)));
    }

    private static double approach(double from, double to, double step) {
        return from + Math.max(-step, Math.min(step, to - from));
    }

    public static float wrap(double degrees) {
        return (float) (((degrees + 180) % 360 + 360) % 360 - 180);
    }
}
