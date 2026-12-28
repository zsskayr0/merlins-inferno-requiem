package dev.zsskayr.merlins_inferno.entity.hyde;

/** Tick-based prototype physics, independent of Minecraft, rendering and networking. Units: blocks/tick. */
public final class HydeLocomotion {
    public static final double WALK_SPEED = .30; // the trot, 6 blocks a second
    public static final double RUN_SPEED = .75; // 15 blocks a second
    public static final double SPRINT_SPEED = HydeTuning.BASE_SPRINT;
    public static final double SWIM_SPEED = 5.0 / 20;
    public static final double FAST_SWIM_SPEED = 10.0 / 20;
    public static final double GLIDE_BONUS = 5.0 / 20;
    /** What a full dive builds up to, and how fast it drops doing it. */
    public static final double DIVE_SPEED = 65.0 / 20, DIVE_SINK = 24.0 / 20;
    private static final double GLIDE_SINK = .12;
    /**
     * The rider's look steers the glide, in degrees of pitch. It dives from the first to the second looking down, so
     * that only watching the ground go by does not tip it, and pulls up from the third to the fourth looking up.
     */
    private static final float DIVE_FROM = 22, DIVE_FULL = 60, LIFT_FROM = 5, LIFT_FULL = 35;
    /** Pace over the level glide is kept and shed slowly; pulling up spends it faster, for height. */
    private static final double BLEED = .006, LIFT_BLEED = .022, RISE_PER_PACE = .8, MAX_RISE = .6;
    public static final double CLIMB_SPEED = 3.7 / 20;
    public static final double FAST_CLIMB_SPEED = 15.0 / 20; // Ctrl held on a wall
    /** Cosine of 40 degrees: how squarely the Hyde has to face a wall to take hold of it. */
    public static final double CLIMB_FACING = .766;

    /** Only the approach into the wall contributes, not motion parallel to it. */
    public static double climbEntry(double approach) {
        return CLIMB_SPEED + .7 * clamp(approach - WALK_SPEED, 0, .9);
    }

    public static double climbCruise(double previous) {
        return Math.max(CLIMB_SPEED, previous - .035);
    }
    /**
     * One bound, as high as the key was held: from {@value Jump#MIN_HEIGHT} blocks on a tap to {@value Jump#MAX_HEIGHT} after a
     * second. A small one is snappy, a tall one floats. Only the vertical arc varies.
     */
    public record Jump(double launch, double gravity, float charge) {
        public static final double MIN_HEIGHT = 2, MAX_HEIGHT = 8;
        private static final int TAP_TICKS = 2, FULL_TICKS = 20;
        private static final double SNAPPY = .30, FLOATY = .085;
        public static final Jump NONE = new Jump(0, 0, -1);
        public static final Jump SHORT = of(0), LONG = of(1);

        public static Jump of(float charge) { return of(charge, 1); }

        /** A bound with this much more or less power: the height scales, the feel of the arc does not. */
        public static Jump of(float charge, double power) {
            float held = Math.max(0, Math.min(1, charge));
            double height = (MIN_HEIGHT + (MAX_HEIGHT - MIN_HEIGHT) * held) * power;
            double gravity = SNAPPY + (FLOATY - SNAPPY) * held;
            // The launch that peaks at that height when gravity is taken off once a tick.
            return new Jump(gravity * (Math.sqrt(.25 + 2 * height / gravity) - .5), gravity, held);
        }

        public static float chargeFor(long ticks) {
            return Math.max(0, Math.min(1, (ticks - TAP_TICKS) / (float)(FULL_TICKS - TAP_TICKS)));
        }

        public static Jump forTicks(long ticks) { return of(chargeFor(ticks)); }
        public boolean full() { return charge >= 1; }
        /** The same bound for a stronger or weaker pair of legs. */
        public Jump scaled(double power) { return this == NONE || power == 1 ? this : of(charge, power); }
        public double height() { return this == NONE ? 0 : launch * launch / (2 * gravity) + launch / 2; }
    }

    /**
     * An individual's handling, as factors on the species' own: how fast it picks up pace, sheds it, turns, and how
     * much of its momentum a slide or a drift keeps. Neutral is exactly the species.
     */
    public record Handling(double acceleration, double braking, double turn, double retention) {
        public static final Handling NEUTRAL = new Handling(1, 1, 1, 1);
        /** A drift or slide's loss per tick, scaled down by a better retention and up by a worse one. */
        public double keep(double retained) { return 1 - (1 - retained) / retention; }
    }
    private static final double DRIFT_MIN = .35; // above the trot, so Shift at a trot only slows to a walk
    /** The top of a charge, held and burning low. */
    public static final double CHARGE_SPEED = 60 / 20.0, LOW_SPEED = 50 / 20.0;
    /** How far that is over the sprint: an individual's own charge is as much over its own. */
    public static final double CHARGE_BOOST = CHARGE_SPEED / SPRINT_SPEED, LOW_BOOST = LOW_SPEED / SPRINT_SPEED;
    /** What a road gives: a faster sprint, a smaller gain on the charge, and more grip to get there and to steer. */
    public static final double ROAD_SPRINT = 1.8, ROAD_CHARGE = 1.45;
    private static final double ROAD_GRIP = 1.25;
    private static final double LOSE_PACE = .045, COAST = .09;
    /** What it gains a tick up to a run; past that a sprint begins at the second of these, and gains so much more with every tick it is held. */
    private static final double GAIN = .045, SPRINT_GAIN = .005, SPRINT_BUILDS = .01625 / 80;

    /**
     * What a sprint gains in a tick, by how far past a run it is already: a touch of the key hardly tells, and the longer it is
     * held the harder it pushes, some four seconds from a run to the top. The pace itself remembers for how long it was held.
     */
    static double sprintGain(double past) { return past <= 0 ? GAIN : Math.min(GAIN, Math.sqrt(SPRINT_GAIN * SPRINT_GAIN + 2 * SPRINT_BUILDS * past)); }
    /** How fast it falls at the most while it is only going down a step, and what it turns by then, in degrees a tick. */
    private static final double STEPPED = .45, STEP_TURN = 8;
    private static final double DRIFT_TURN = 14;
    private static final double DRIFT_RETENTION = .986;
    private HydeLocomotion() {}

    public record Intent(float forward, float strafe, float yaw, boolean sprint, boolean drift,
                         boolean brake, boolean jump, boolean toggleGlide, boolean run, float pitch) {
        public Intent(float forward, float strafe, float yaw, boolean sprint, boolean drift,
                      boolean brake, boolean jump, boolean toggleGlide, boolean run) {
            this(forward, strafe, yaw, sprint, drift, brake, jump, toggleGlide, run, 0);
        }
        public Intent(float forward, float strafe, float yaw, boolean sprint, boolean drift,
                      boolean brake, boolean jump, boolean toggleGlide) {
            this(forward, strafe, yaw, sprint, drift, brake, jump, toggleGlide, false);
        }
        public static Intent idle(float yaw) { return new Intent(0, 0, yaw, false, false, true, false, false); }
        public boolean finite() {
            return Float.isFinite(forward) && Float.isFinite(strafe) && Float.isFinite(yaw) && Float.isFinite(pitch);
        }
        public Intent sanitized() {
            if (!finite()) return idle(0);
            double length = Math.max(1, Math.hypot(forward, strafe));
            return new Intent((float)(clamp(forward, -1, 1) / length),
                    (float)(clamp(strafe, -1, 1) / length), (float)wrap(yaw), sprint, drift, brake, jump, toggleGlide, run,
                    (float)clamp(pitch, -90, 90));
        }
    }
    public record Motion(double x, double y, double z, float yaw, HydeMovementState state,
                         boolean glideRequested, int glideTicks) {}

    public static Motion step(Motion old, Intent raw, boolean grounded, double traction, double speedScale) {
        return step(old, raw, grounded, traction, speedScale, raw.jump ? Jump.SHORT : Jump.NONE, SPRINT_SPEED);
    }

    public static Motion step(Motion old, Intent raw, boolean grounded, double traction, double speedScale,
                              Jump arc, double sprintSpeed) {
        return step(old, raw, grounded, traction, speedScale, arc, sprintSpeed, false);
    }

    public static Motion step(Motion old, Intent raw, boolean grounded, double traction, double speedScale,
                              Jump arc, double sprintSpeed, boolean road) {
        return step(old, raw, grounded, traction, speedScale, arc, sprintSpeed, road, Handling.NEUTRAL);
    }

    public static Motion step(Motion old, Intent raw, boolean grounded, double traction, double speedScale,
                              Jump arc, double sprintSpeed, boolean road, Handling handling) {
        Intent in = raw.sanitized();
        traction = clamp(traction, .45, 1.3);
        speedScale = clamp(speedScale, .1, 1.5);
        double speed = Math.hypot(old.x, old.z);
        double facing = Math.toRadians(old.yaw);
        boolean brake = in.brake || (in.forward < 0 && -Math.sin(facing) * old.x + Math.cos(facing) * old.z > .02);
        boolean moving = Math.hypot(in.forward, in.strafe) > .05 && !brake;
        double targetSpeed = (in.forward <= 0 ? WALK_SPEED : in.sprint ? sprintSpeed : in.run ? RUN_SPEED : WALK_SPEED)
                * speedScale * Math.min(1, Math.hypot(in.forward, in.strafe));
        if (in.forward < 0) targetSpeed *= .55;
        else if (road && in.forward > 0 && in.sprint) targetSpeed *= ROAD_SPRINT;
        double grip = road ? ROAD_GRIP : 1;
        double gain = in.sprint && in.forward > 0 ? sprintGain(speed - RUN_SPEED * speedScale) : GAIN;
        // Stopping from road pace takes as long as stopping from a sprint anywhere else.
        double weight = road ? ROAD_SPRINT : 1;
        double heading = Math.toDegrees(Math.atan2(-old.x, old.z));
        double bend = wrap(in.yaw - heading - Math.toDegrees(Math.atan2(in.strafe, Math.max(0, in.forward))));
        boolean drifting = grounded && in.drift && !brake && in.forward >= 0
                && speed >= DRIFT_MIN && Math.abs(bend) > 3;
        float yaw = (float)approachAngle(old.yaw, in.yaw, grounded ? (drifting ? 18 : speed < .35 ? 24 : 9) * handling.turn : 4);
        double x = old.x, z = old.z, y;
        boolean request = grounded ? false : old.glideRequested;
        int used = grounded ? 0 : old.glideTicks;
        if (!grounded && in.toggleGlide) request = !request;
        HydeMovementState state;
        if (grounded) {
            y = -.08;
            double radians = Math.toRadians(yaw);
            double dx = -Math.sin(radians) * in.forward + Math.cos(radians) * in.strafe;
            double dz = Math.cos(radians) * in.forward + Math.sin(radians) * in.strafe;
            if (drifting) {
                // Redirect existing kinetic energy; holding drift never adds energy or a release boost.
                double desired = moving ? Math.atan2(dz, dx) : Math.toRadians(yaw + 90);
                double direction = approachRadians(Math.atan2(z, x), desired, Math.toRadians(DRIFT_TURN * traction * handling.turn));
                speed *= handling.keep(DRIFT_RETENTION);
                x = Math.cos(direction) * speed;
                z = Math.sin(direction) * speed;
                state = bend < 0 ? HydeMovementState.DRIFT_LEFT : HydeMovementState.DRIFT_RIGHT;
            } else if (moving) {
                double target = targetSpeed;
                double desired = Math.atan2(dz, dx);
                double direction = speed < .1 ? desired : approachRadians(Math.atan2(z, x), desired,
                        Math.toRadians((speed < .35 ? 65 : 11) * traction * grip * handling.turn));
                // Sharp reversals dissipate momentum rather than sliding indefinitely at full speed.
                double alignment = Math.cos(desired - direction);
                target *= Math.max(.18, alignment);
                // Shedding pace is slow: the weight carries on.
                speed = approach(speed, target, (target < speed ? LOSE_PACE * weight * handling.braking : gain * grip * handling.acceleration) * traction);
                x = Math.cos(direction) * speed;
                z = Math.sin(direction) * speed;
                state = gait(speed);
            } else {
                speed = Math.max(0, speed - (brake ? .13 : COAST) * weight * traction * handling.braking);
                double previous = Math.hypot(x, z);
                x = previous > 0 ? x * speed / previous : 0;
                z = previous > 0 ? z * speed / previous : 0;
                state = speed > .025 ? HydeMovementState.BRAKE : HydeMovementState.IDLE;
            }
            if (in.jump) {
                // Carry momentum through takeoff without undoing steering or acceleration.
                double incoming = Math.hypot(old.x, old.z);
                if (!brake && incoming > speed) {
                    if (moving && speed > .001) {
                        x *= incoming / speed;
                        z *= incoming / speed;
                    } else { x = old.x; z = old.z; }
                }
                y = arc.launch;
                state = HydeMovementState.JUMP;
            }
        } else {
            if (request) {
                used++;
                double headingRad = Math.toRadians(yaw) + Math.PI / 2;
                double direction = speed > .01 ? Math.atan2(z, x) : headingRad;
                if (moving) direction = approachRadians(direction, headingRad, Math.toRadians(2.2));
                double level = sprintSpeed * speedScale + GLIDE_BONUS, spare = speed - level;
                double dive = brake ? 0 : clamp((in.pitch - DIVE_FROM) / (DIVE_FULL - DIVE_FROM), 0, 1);
                double lift = brake ? 0 : clamp((-in.pitch - LIFT_FROM) / (LIFT_FULL - LIFT_FROM), 0, 1);
                if (lift > 0 && spare > .01) {
                    // Pace for height: quick to answer, and over as soon as the spare pace is.
                    y = approach(old.y, lift * Math.min(MAX_RISE, spare * RISE_PER_PACE), .2);
                } else if (dive > 0) {
                    y = approach(old.y, -(GLIDE_SINK + (DIVE_SINK - GLIDE_SINK) * dive), .08);
                } else {
                    // Open immediately without adding lift or cutting the remaining jump arc.
                    y = old.y > 0 ? (arc == Jump.NONE ? (old.y - .08) * .98 : old.y - arc.gravity)
                            : Math.min(-GLIDE_SINK, old.y + .045);
                }
                double target = level + Math.max(0, DIVE_SPEED - level) * dive;
                if (brake) speed = approach(speed, 0, .075);
                else if (speed < target) {
                    if (moving || speed > .01) speed = approach(speed, target, dive > 0 ? .012 + .028 * dive : .05);
                } else speed = approach(speed, target, BLEED + (LIFT_BLEED - BLEED) * lift);
                x = Math.cos(direction) * speed;
                z = Math.sin(direction) * speed;
                state = HydeMovementState.GLIDE;
            } else {
                y = arc != Jump.NONE && old.y > -arc.launch ? old.y - arc.gravity : (old.y - .08) * .98;
                if (arc != Jump.NONE && (moving || brake)) {
                    double direction = Math.atan2(z, x);
                    if (brake) {
                        speed = approach(speed, 0, .055);
                    } else {
                        double desired = Math.toRadians(yaw + 90) - Math.atan2(in.strafe, in.forward);
                        direction = speed < .05 ? desired : approachRadians(direction, desired, Math.toRadians(5));
                        speed = approach(speed, Math.max(speed, targetSpeed), Math.min(.035, gain));
                    }
                    x = Math.cos(direction) * speed;
                    z = Math.sin(direction) * speed;
                }
                else if (moving && speed > .05 && old.y > -STEPPED) {
                    // Down a step it has not left the ground for good: its paws still turn it.
                    double direction = approachRadians(Math.atan2(z, x), Math.toRadians(yaw + 90) - Math.atan2(in.strafe, in.forward), Math.toRadians(STEP_TURN * handling.turn));
                    x = Math.cos(direction) * speed;
                    z = Math.sin(direction) * speed;
                }
                state = HydeMovementState.JUMP;
            }
        }
        return new Motion(x, y, z, yaw, state, request, used);
    }
    /** A boost over the sprint: it leaps to {@link #CHARGE_BOOST} times the individual's own top speed. */
    public static Motion charge(Motion old, float aim, double sprintSpeed, double scale) {
        return charge(old, aim, sprintSpeed, scale, false);
    }

    public static Motion charge(Motion old, float aim, double sprintSpeed, double scale, boolean road) {
        return charge(old, aim, sprintSpeed, scale, road, Handling.NEUTRAL);
    }

    /** How far over its sprint anywhere else; burning low on a road it keeps up with a sprint there, no more. */
    static double boost(boolean road, boolean low) { return low ? road ? ROAD_SPRINT : LOW_BOOST : CHARGE_BOOST * (road ? ROAD_CHARGE : 1); }

    public static Motion charge(Motion old, float aim, double sprintSpeed, double scale, boolean road, Handling handling) {
        return charge(old, aim, sprintSpeed, scale, road, handling, false);
    }

    public static Motion charge(Motion old, float aim, double sprintSpeed, double scale, boolean road, Handling handling, boolean low) {
        return charge(old, aim, sprintSpeed, scale, road, handling, low, 1);
    }

    /** {@code share}: how much of what it makes away from any road it goes at, burning low; all of it is the most it makes there. */
    public static Motion charge(Motion old, float aim, double sprintSpeed, double scale, boolean road, Handling handling, boolean low, double share) {
        double top = low && share < .999 ? LOW_BOOST * share : boost(road, low);
        float yaw = (float)approachAngle(old.yaw, aim, 9 * handling.turn);
        double speed = approach(Math.hypot(old.x, old.z), sprintSpeed * top * clamp(scale, .1, 1.5),
                (road ? .12 * ROAD_GRIP : .12) * handling.acceleration);
        double radians = Math.toRadians(yaw);
        return new Motion(-Math.sin(radians) * speed, -.08, Math.cos(radians) * speed, yaw,
                HydeMovementState.CHARGE, false, 0);
    }

    /**
     * The charge laid over what it would do without one. Only the run underneath is boosted: a leap looks like the leap it is, and
     * a glide goes its own way. {@code runs}: it is on the ground and stays there. {@code leapt}: it is off it by a bound of its own,
     * not over a ledge.
     */
    public static Motion alight(Motion step, Motion boost, boolean runs, boolean leapt) {
        if (step.glideRequested) return step;
        return new Motion(boost.x, runs ? boost.y : step.y, boost.z, boost.yaw, runs || !leapt ? HydeMovementState.CHARGE : step.state, false, 0);
    }

    public static HydeMovementState gait(double speed) {
        return speed < .017 ? HydeMovementState.IDLE : speed < .22 ? HydeMovementState.WALK
                : speed < .45 ? HydeMovementState.TROT : speed < .85 ? HydeMovementState.RUN : HydeMovementState.SPRINT;
    }

    private static double approach(double from, double to, double max) { return from + clamp(to - from, -max, max); }
    private static double approachAngle(double from, double to, double max) { return wrap(from + clamp(wrap(to - from), -max, max)); }
    private static double approachRadians(double from, double to, double max) { return from + Math.toRadians(clamp(wrap(Math.toDegrees(to - from)), -Math.toDegrees(max), Math.toDegrees(max))); }
    public static double wrap(double angle) { return ((angle + 180) % 360 + 360) % 360 - 180; }
    private static double clamp(double n, double min, double max) { return Math.max(min, Math.min(max, n)); }
}
