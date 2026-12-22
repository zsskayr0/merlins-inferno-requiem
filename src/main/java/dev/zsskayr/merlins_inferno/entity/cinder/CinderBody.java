package dev.zsskayr.merlins_inferno.entity.cinder;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

/**
 * The Cinder's locomotion as a procedural chain. The head lays a path; every vertebra follows that path
 * at its own distance behind, so a turn, a dive or a breach starts at the head and travels down the
 * spine like a chain being pulled. On land the path lies on the ground; a vertebra never bends more than
 * {@link CinderTuning#BEND_LIMIT} against its neighbour.
 *
 * <p>Locomotion layers, each weight a critically damped drive: the authored height profile of the rig;
 * a lateral swimming or crawling wave that grows toward the tail (the head stays steady); slow vertical
 * humps that lift arches of the spine through the lava surface; the writhing of a stranded body. What it
 * <em>does</em> (rearing up, striking, the jaw, a hit, dying) is not decided here: {@link CinderGestures}
 * plays those as clips, and this class only turns their channels into a bend of the spine it lays.
 * The first three neck vertebrae then bend toward where the head looks, so the head turns first.
 *
 * <p>Both sides run one: the server for the hurtboxes, each client for the render. Both see the same
 * positions and the same synced state, so they agree to within the client's interpolation.
 */
public final class CinderBody {
    /** Chain bones neck_00..spine_30 are rig bones 1..31; joint 31 is the tail tip. */
    public static final int BONES = 31, JOINTS = BONES + 1;
    private static final int FIRST = 1;
    private static final int HEAD = CinderRig.bone("head_32"), JAW = CinderRig.bone("jaw_46");
    private static final double K = CinderRig.scale() / 16.0;
    private static final double TAU = Math.PI * 2;
    /** Joint j to j + 1, in blocks; the elevation of that segment in the rest pose. */
    static final double[] LENGTH = new double[BONES];
    private static final double[] REST_PITCH = new double[BONES];
    /** Distance along the spine from the head, and the authored height above the neck, in blocks. */
    static final double[] ARC = new double[JOINTS];
    private static final double[] RISE = new double[JOINTS];
    static final double BODY_LENGTH;
    /** The neck joint (the path's anchor) in the model frame, pixels. */
    private static final double NECK_Y, NECK_Z;
    static {
        var bones = CinderRig.bones();
        float[] neck = bones[FIRST].pivot();
        NECK_Y = neck[1];
        NECK_Z = neck[2];
        double dy = 0, dz = 1;
        for (int j = 0; j < BONES; j++) {
            var bone = bones[FIRST + j];
            if (bone.parent() != (j == 0 ? 0 : FIRST + j - 1) || bone.pivot()[0] != 0)
                throw new IllegalStateException("Cinder spine is not a straight chain at " + bone.name());
            if (j + 1 < BONES) {
                dy = bones[FIRST + j + 1].pivot()[1] - bone.pivot()[1];
                dz = bones[FIRST + j + 1].pivot()[2] - bone.pivot()[2];
            }
            LENGTH[j] = Math.hypot(dy, dz) * K;
            REST_PITCH[j] = Math.atan2(dy, dz);
            ARC[j + 1] = ARC[j] + LENGTH[j];
            RISE[j] = (bone.pivot()[1] - neck[1]) * K;
        }
        RISE[BONES] = RISE[BONES - 1];
        BODY_LENGTH = ARC[BONES];
    }

    private static final double BEND_MAX = Math.toRadians(CinderTuning.BEND_LIMIT), BEND_COS = Math.cos(BEND_MAX);

    private final Trail trail = new Trail();
    /**
     * {@code chill} eases the cold's toll on the gestures, so warming up in lava never snaps the neck up;
     * {@code drag} is how hard it is hauling itself over the ground, which keeps the head lower.
     */
    private final Drive swim = new Drive(0), hump = new Drive(0), chill = new Drive(0), drag = new Drive(0);
    private final CinderGestures gestures = new CinderGestures();
    private double phase, phaseO, humpPhase, humpPhaseO, speed;
    private boolean started;
    private double lastX, lastY, lastZ;

    private final double[] target = new double[JOINTS * 3], joint = new double[JOINTS * 3], dir = new double[BONES * 3];
    private final double[] lateral = new double[JOINTS * 2], world = new double[BONES * 9], headWorld = new double[9];

    /** What the body needs to know about its owner for one tick or one frame. */
    public record State(CinderAction action, double age, double gameTime, boolean onLand, double cold, boolean alert) {
        public State(CinderAction action, double age, double gameTime, boolean onLand, double cold) {
            this(action, age, gameTime, onLand, cold, true);
        }
    }

    /** Top of the solid ground at or below y within {@link CinderTuning#GROUND_PROBE}, or NaN if it hangs over nothing. */
    @FunctionalInterface
    public interface Ground {
        double surface(double x, double y, double z);
    }

    private Ground ground;
    private final Drive grounded = new Drive(0);

    /** On land the spine lies on this ground instead of the head's path; without one the path alone shapes it. */
    public void ground(Ground ground) { this.ground = ground; }

    // Tick.

    /**
     * Records where the head went this tick and steps every layer weight toward the state's targets.
     * The path's anchor is the neck joint, held over the root whatever the yaw: turning the head
     * in place swings the skull about the neck, never drags the body sideways.
     */
    public void tick(double x, double y, double z, float yaw, State state) {
        double ax = x, ay = y + NECK_Y * K, az = z;
        if (!started) {
            started = true;
            trail.reset(ax, ay, az, yaw);
            lastX = ax; lastY = ay; lastZ = az;
        }
        double moved = Math.sqrt(sq(ax - lastX) + sq(ay - lastY) + sq(az - lastZ));
        lastX = ax; lastY = ay; lastZ = az;
        speed += (Math.min(moved, 2) - speed) * .3;
        trail.record(ax, ay, az, yaw);
        // A sudden shove (a hit's recoil, a bump) lays a corner the spine cannot bend around: round it
        // off before the body gets there. Not during a strike, whose path is shaped on purpose.
        if (!state.action.attacking()) trail.round();
        // Not during a strike: the lunge's own path is raised on purpose and must stay the path it pulls back down.
        if (ground != null && state.onLand && grounded.value > .05 && !state.action.attacking())
            trail.settle(ground, GROUND_FALL, NECK_Y * K);

        CinderAction action = state.action;
        double cold = Math.min(1, state.cold / CinderVitals.COLD_LIMIT);
        double moving = Math.min(1, speed / SWIM_SPEED);
        boolean crawling = speed > .01;
        // The gait: how the body moves for the medium and the speed. Actions are CinderGestures'.
        double amp = swim.target, hmp = 0;
        switch (action) {
            case SWIM -> { amp = SWIM_AMPLITUDE * (.4 + .6 * moving); hmp = HUMP_HEIGHT; }
            case FAST -> { amp = FAST_AMPLITUDE * (.4 + .6 * moving); hmp = FAST_HUMP_HEIGHT; }
            case LEAP, DASH, LAND_ATTACK -> amp = STRIKE_AMPLITUDE;
            case HURT -> hmp = hump.target;
            case RISE, LAND_IDLE, COOLING -> amp = (crawling ? CRAWL_AMPLITUDE : REST_AMPLITUDE) * (1 - .8 * cold);
            case DEATH -> amp = 0;
        }
        boolean writhing = state.onLand && !crawling && !state.alert
                && (action == CinderAction.LAND_IDLE || action == CinderAction.COOLING);
        if (writhing) amp = WRITHE_AMPLITUDE * (1 - .7 * cold);
        if (state.onLand) hmp = 0;
        grounded.tick(state.onLand && action != CinderAction.LEAP && action != CinderAction.DASH ? 1 : 0, GROUND_DRIVE_RATE);
        swim.tick(amp, DRIVE_RATE);
        hump.tick(hmp, DRIVE_RATE);
        chill.tick(cold, DRIVE_RATE);
        drag.tick(state.onLand ? Math.min(1, speed / CRAWL_SPEED) : 0, DRIVE_RATE);
        gestures.tick(state);

        phaseO = phase;
        phase += (WAVE_SPEED_IDLE + (writhing ? WRITHE_SPEED : 0) + WAVE_SPEED_GAIN * speed) * TAU / WAVE_LENGTH;
        humpPhaseO = humpPhase;
        humpPhase += (HUMP_SPEED_IDLE + HUMP_SPEED_GAIN * speed) * TAU / HUMP_LENGTH;
        if (phase > 64 * TAU) { phase -= 64 * TAU; phaseO -= 64 * TAU; }
        if (humpPhase > 64 * TAU) { humpPhase -= 64 * TAU; humpPhaseO -= 64 * TAU; }
    }

    /**
     * The heading of the body just behind the neck (Minecraft yaw), from the last {@code reach} blocks
     * of path; {@code fallback} while the path is too short to tell.
     */
    public float courseYaw(float fallback) {
        int n = trail.size();
        if (n < 2) return fallback;
        double fx = trail.x(0), fz = trail.z(0), length = 0, bx = fx, bz = fz;
        for (int i = 1; i < n && length < COURSE_REACH; i++) {
            length += Math.hypot(trail.x(i) - trail.x(i - 1), trail.z(i) - trail.z(i - 1));
            bx = trail.x(i); bz = trail.z(i);
        }
        if (Math.hypot(fx - bx, fz - bz) < .3) return fallback;
        return (float)Math.toDegrees(Math.atan2(-(fx - bx), fz - bz));
    }

    /** Teleports and loads restart the path straight behind the head. */
    public void restart() { started = false; gestures.restart(); }

    /** Head to tail, in blocks. */
    public static double length() { return BODY_LENGTH; }

    /** The action layer playing over this body. */
    public CinderGestures gestures() { return gestures; }

    // Pose.

    /**
     * The rig pose for the owner at ({@code x, y, z}) facing {@code yaw}, its head pitched {@code pitch}
     * (Minecraft xRot, positive down). For a render frame, pass the interpolated position, yaw and pitch,
     * and the state's age and game time including the partial tick.
     */
    public float[] pose(double x, double y, double z, float yaw, float pitch, float partial, State state) {
        float[] pose = new float[CinderRig.bones().length * 6];
        if (!started) tick(x, y, z, yaw, state);
        double ax = x, ay = y + NECK_Y * K, az = z;
        trail.sample(ax, ay, az, target);
        layer(partial, state);
        double headYaw = Math.toRadians(yaw);
        double headPitch = Math.toRadians(pitch + gestures.value(CinderGestures.Channel.HEAD_PITCH, state.gameTime));
        // Back along the head, opposite to where it looks.
        double hx = Math.sin(headYaw) * Math.cos(headPitch), hy = Math.sin(headPitch), hz = -Math.cos(headYaw) * Math.cos(headPitch);
        solve(hx, hy, hz);
        rotations(yaw, hx, hy, hz, partial, state, pose);
        // The rig's neck sits behind the root; the root carries it onto the anchor, plus whatever
        // the layers and the gestures did to it (a rearing lift, sway, a jolt).
        double r = Math.toRadians(180 - yaw), ca = Math.cos(r), sa = Math.sin(r);
        double dx = joint[0] - anchorX(x, yaw), dy = joint[1] - ay, dz = joint[2] - anchorZ(z, yaw);
        pose[0] = (float)((dx * ca - dz * sa) / K);
        pose[1] = (float)(dy / K);
        pose[2] = (float)((dx * sa + dz * ca) / K);
        return pose;
    }

    private void layer(float partial, State state) {
        double amp = swim.at(partial), hmp = hump.at(partial);
        double ph = phaseO + (phase - phaseO) * partial, hph = humpPhaseO + (humpPhase - humpPhaseO) * partial;
        double t = state.gameTime, cold = chill.at(partial);
        // A cold body rears less high, and so does one dragging itself along.
        double lift = gestures.value(CinderGestures.Channel.LIFT, t) * (1 - .7 * cold) * (1 - CRAWL_LIFT_LOSS * drag.at(partial));
        double coil = gestures.value(CinderGestures.Channel.COIL, t);
        double lx = 1, lz = 0;
        for (int j = 0; j < JOINTS; j++) {
            int a = Math.max(0, j - 1) * 3, b = Math.min(JOINTS - 1, j + 1) * 3;
            double tx = target[a] - target[b], tz = target[a + 2] - target[b + 2], h = Math.hypot(tx, tz);
            if (h > 1e-4) { lx = tz / h; lz = -tx / h; }
            lateral[j * 2] = lx;
            lateral[j * 2 + 1] = lz;
        }
        for (int j = 0; j < JOINTS; j++) {
            double s = ARC[j], reach = s / BODY_LENGTH;
            double side1 = amp * (HEAD_AMPLITUDE + (1 - HEAD_AMPLITUDE) * Math.pow(reach, 1.2)) * Math.sin(ph - TAU * s / WAVE_LENGTH);
            // Gestures: a jolt that runs down from the head, an S drawn into the neck, a sag that spreads.
            double late = t - s / RIPPLE_SPEED;
            side1 += gestures.value(CinderGestures.Channel.RIPPLE, late);
            if (s < COIL_REACH) side1 += coil * Math.sin(TAU * s / COIL_REACH);
            double up = RISE[j] + lift * liftProfile(s)
                    + hmp * smooth(s / 2.5) * (1 - .3 * reach) * Math.sin(hph - TAU * s / HUMP_LENGTH)
                    - gestures.value(CinderGestures.Channel.DROOP, t - s / ROLL_WAVE);
            target[j * 3] += lateral[j * 2] * side1;
            target[j * 3 + 1] += up;
            target[j * 3 + 2] += lateral[j * 2 + 1] * side1;
        }
    }

    /** Forward kinematics from the head: every vertebra aims at its target, keeping its exact length. */
    private void solve(double hx, double hy, double hz) {
        joint[0] = target[0]; joint[1] = target[1]; joint[2] = target[2];
        for (int j = 0; j < BONES; j++) {
            int p = j * 3, n = p + 3;
            double dx = target[n] - joint[p], dy = target[n + 1] - joint[p + 1], dz = target[n + 2] - joint[p + 2];
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-6) { dx = j == 0 ? hx : dir[p - 3]; dy = j == 0 ? hy : dir[p - 2]; dz = j == 0 ? hz : dir[p - 1]; len = 1; }
            dx /= len; dy /= len; dz /= len;
            if (j < NECK_FOLLOW.length) {
                double w = NECK_FOLLOW[j];
                dx += (hx - dx) * w; dy += (hy - dy) * w; dz += (hz - dz) * w;
                len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                dx /= len; dy /= len; dz /= len;
            }
            // A spine bends only so far between two vertebrae: a sharp turn spreads over several of them
            // and curls the body, never folds it into a hairpin.
            double px = j == 0 ? hx : dir[p - 3], py = j == 0 ? hy : dir[p - 2], pz = j == 0 ? hz : dir[p - 1];
            double cos = dx * px + dy * py + dz * pz;
            if (cos < BEND_COS) {
                double angle = Math.acos(Math.max(-1, cos)), sin = Math.sin(angle);
                if (sin < 1e-4) { dx = px; dy = py; dz = pz; }
                else {
                    double a = Math.sin(angle - BEND_MAX) / sin, b = Math.sin(BEND_MAX) / sin;
                    dx = px * a + dx * b; dy = py * a + dy * b; dz = pz * a + dz * b;
                    double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    dx /= l; dy /= l; dz /= l;
                }
            }
            dir[p] = dx; dir[p + 1] = dy; dir[p + 2] = dz;
            joint[n] = joint[p] + dx * LENGTH[j];
            joint[n + 1] = joint[p + 1] + dy * LENGTH[j];
            joint[n + 2] = joint[p + 2] + dz * LENGTH[j];
        }
    }

    private void rotations(float yaw, double hx, double hy, double hz, float partial, State state, float[] pose) {
        double a = Math.toRadians(180 - yaw), ca = Math.cos(a), sa = Math.sin(a);
        double bank = Math.min(1, speed / SWIM_SPEED);
        double[] w = new double[9];
        for (int j = 0; j < BONES; j++) {
            int p = j * 3;
            // Lean into the turn: compare the courses of the neighbouring vertebrae.
            int before = Math.max(0, j - 1) * 3, after = Math.min(BONES - 1, j + 1) * 3;
            double turn = Math.atan2(dir[before], dir[before + 2]) - Math.atan2(dir[after], dir[after + 2]);
            turn = Math.atan2(Math.sin(turn), Math.cos(turn)) / (LENGTH[j] * 2);
            double roll = clamp(turn * BANK_GAIN * bank, -BANK_MAX, BANK_MAX);
            roll += gestures.value(CinderGestures.Channel.ROLL, state.gameTime - ARC[j] / ROLL_WAVE);
            orientation(dir[p], dir[p + 1], dir[p + 2], ca, sa, REST_PITCH[j], Math.toRadians(roll), w);
            System.arraycopy(w, 0, world, j * 9, 9);
        }
        orientation(hx, hy, hz, ca, sa, 0, 0, headWorld);
        // neck_00's parent is the root, which stays at identity.
        euler(world, 0, pose, FIRST);
        double[] local = new double[9];
        for (int j = 1; j < BONES; j++) {
            relative(world, (j - 1) * 9, world, j * 9, local);
            euler(local, 0, pose, FIRST + j);
        }
        relative(world, 0, headWorld, 0, local);
        euler(local, 0, pose, HEAD);
        double breath = Math.sin((state.gameTime) * .07) * JAW_BREATH;
        pose[JAW * 6 + 3] = (float)(JAW_REST + gestures.value(CinderGestures.Channel.JAW, state.gameTime) + breath);
    }

    /**
     * World rotation (in the model frame) that turns a bone's rest direction, pitched {@code restPitch}
     * toward the tail, onto the world direction {@code d}, rolled about its own axis by {@code roll}.
     */
    private static void orientation(double dx, double dy, double dz, double ca, double sa, double restPitch, double roll, double[] out) {
        // World to model frame: the inverse of the renderer's rotation by 180 - yaw.
        double mx = dx * ca - dz * sa, my = dy, mz = dx * sa + dz * ca;
        double yaw = Math.atan2(mx, mz), pitch = Math.atan2(my, Math.hypot(mx, mz));
        double[] m = rotY(yaw);
        m = mul(m, rotX(restPitch - pitch));
        if (roll != 0) m = mul(m, mul(rotX(-restPitch), mul(rotZ(roll), rotX(restPitch))));
        System.arraycopy(m, 0, out, 0, 9);
    }

    // The trail.

    /** The head's path, newest point first, kept a little longer than the body. */
    static final class Trail {
        private static final int CAPACITY = 1024;
        private final double[] xs = new double[CAPACITY], ys = new double[CAPACITY], zs = new double[CAPACITY];
        private int start, count;

        int size() { return count; }
        private int index(int i) { return Math.floorMod(start + count - 1 - i, CAPACITY); }
        double x(int i) { return xs[index(i)]; }
        double y(int i) { return ys[index(i)]; }
        double z(int i) { return zs[index(i)]; }
        private void push(double x, double y, double z) {
            if (count == CAPACITY) { start = (start + 1) % CAPACITY; count--; }
            int k = (start + count) % CAPACITY;
            xs[k] = x; ys[k] = y; zs[k] = z;
            count++;
        }
        private void setFront(double x, double y, double z) {
            int k = index(0);
            xs[k] = x; ys[k] = y; zs[k] = z;
        }
        /**
         * Eases every corner sharper than {@link CinderTuning#CORNER_LIMIT} in the recent path halfway
         * toward its neighbours; done once a tick, a corner becomes an arc within a few ticks.
         */
        void round() {
            double arc = 0;
            for (int i = 1; i + 1 < count && arc < CORNER_REACH; i++) {
                double ax = x(i) - x(i + 1), ay = y(i) - y(i + 1), az = z(i) - z(i + 1);
                double bx = x(i - 1) - x(i), by = y(i - 1) - y(i), bz = z(i - 1) - z(i);
                double la = Math.sqrt(ax * ax + ay * ay + az * az), lb = Math.sqrt(bx * bx + by * by + bz * bz);
                arc += lb;
                if (la < 1e-6 || lb < 1e-6 || (ax * bx + ay * by + az * bz) / (la * lb) >= CORNER_COS) continue;
                int k = index(i);
                xs[k] += ((x(i - 1) + x(i + 1)) * .5 - xs[k]) * .5;
                ys[k] += ((y(i - 1) + y(i + 1)) * .5 - ys[k]) * .5;
                zs[k] += ((z(i - 1) + z(i + 1)) * .5 - zs[k]) * .5;
            }
        }
        private double gap(int i) { return Math.sqrt(sq(x(i) - x(i + 1)) + sq(y(i) - y(i + 1)) + sq(z(i) - z(i + 1))); }

        /** A straight path behind the head, as a body that was lying still. */
        void reset(double x, double y, double z, float yaw) {
            count = 0;
            start = 0;
            double r = Math.toRadians(yaw), bx = Math.sin(r), bz = -Math.cos(r);
            int n = (int)Math.ceil((BODY_LENGTH + TRAIL_SLACK) / TRAIL_SPACING);
            for (int i = n; i >= 0; i--) push(x + bx * i * TRAIL_SPACING, y, z + bz * i * TRAIL_SPACING);
        }

        void record(double x, double y, double z, float yaw) {
            if (count < 2 || sq(x - x(0)) + sq(y - y(0)) + sq(z - z(0)) > TRAIL_TELEPORT * TRAIL_TELEPORT) {
                reset(x, y, z, yaw);
                return;
            }
            // Standing still adds nothing.
            if (sq(x - x(0)) + sq(y - y(0)) + sq(z - z(0)) < 1e-8) return;
            // Moving back over the path already laid (a strike pulling back, a recoil): the body slides
            // back down its own track. Found by projecting onto the recent path, so pauses, doubled
            // points or a curved path cannot fool it into folding the trail over itself.
            double reach = 0, best = Double.MAX_VALUE, bestT = 0;
            int bestSegment = -1;
            for (int i = 0; i + 1 < count && reach < BACKTRACK_REACH; i++) {
                double ax = x(i), ay = y(i), az = z(i), bx = x(i + 1) - ax, by = y(i + 1) - ay, bz = z(i + 1) - az;
                double l2 = bx * bx + by * by + bz * bz;
                reach += Math.sqrt(l2);
                if (l2 < 1e-12) continue;
                double t = Math.max(0, Math.min(1, ((x - ax) * bx + (y - ay) * by + (z - az) * bz) / l2));
                double d = sq(ax + bx * t - x) + sq(ay + by * t - y) + sq(az + bz * t - z);
                if (d < best) { best = d; bestSegment = i; bestT = t; }
            }
            boolean behind = bestSegment > 0 || bestSegment == 0 && bestT > 1e-3;
            // Thrown backwards off the path (the recoil of a hit): it still slides back down its track,
            // taking the sideways part as a bend at the front, never as a hairpin laid into the path.
            double mx = x - x(0), my = y - y(0), mz = z - z(0), fx = x(0) - x(1), fy = y(0) - y(1), fz = z(0) - z(1);
            boolean thrownBack = mx * fx + my * fy + mz * fz < -RECOIL_COS * Math.sqrt((mx * mx + my * my + mz * mz) * (fx * fx + fy * fy + fz * fz));
            if (behind && (best < BACKTRACK_SNAP * BACKTRACK_SNAP || thrownBack)) {
                count -= bestSegment; // Drop the points ahead of the segment it is back on.
                setFront(x, y, z);
                if (count >= 2 && gap(0) < 1e-4) count--;
                setFront(x, y, z);
            } else if (count >= 2 && sq(x - x(1)) + sq(y - y(1)) + sq(z - z(1)) < TRAIL_SPACING * TRAIL_SPACING) setFront(x, y, z);
            else extend(x, y, z);
            trim();
        }

        /** Appends a point; long steps (a breach at speed) are filled with a curve that leaves the old course smoothly. */
        private void extend(double x, double y, double z) {
            double fx = x(0), fy = y(0), fz = z(0);
            double step = Math.sqrt(sq(x - fx) + sq(y - fy) + sq(z - fz));
            int pieces = (int)Math.ceil(step / TRAIL_MAX_STEP);
            if (pieces <= 1 || count < 2) { push(x, y, z); return; }
            double tx = fx - x(1), ty = fy - y(1), tz = fz - z(1), tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (tl < 1e-6) { push(x, y, z); return; }
            tx *= step / tl; ty *= step / tl; tz *= step / tl;
            double ex = x - fx, ey = y - fy, ez = z - fz;
            for (int i = 1; i <= pieces; i++) {
                double u = (double)i / pieces, u2 = u * u, u3 = u2 * u;
                double h10 = u3 - 2 * u2 + u, h01 = -2 * u3 + 3 * u2, h11 = u3 - u2;
                // Hermite from the front (old tangent) to the new point (chord tangent).
                push(fx + h10 * tx + h01 * ex + h11 * ex, fy + h10 * ty + h01 * ey + h11 * ey, fz + h10 * tz + h01 * ez + h11 * ez);
            }
        }

        /**
         * On land the path itself lies down: points left in the air (a fall, a lunge, a ledge) drop toward
         * the ground under them at {@code fall} blocks a tick, points sunk into a step rise onto it, and
         * points that come to rest on top of each other merge. Over nothing they keep falling, so a
         * stretch of body hangs from the edge, down to at most a body's length under the head.
         */
        void settle(Ground ground, double fall, double rest) {
            if (count < 3) return;
            double lowest = y(0) - BODY_LENGTH;
            for (int i = 1; i < count; i++) {
                int k = index(i);
                double surface = ground.surface(xs[k], ys[k] + 1, zs[k]);
                double y = Double.isNaN(surface) ? Math.max(lowest, ys[k] - fall) : surface + rest;
                ys[k] = y > ys[k] ? y : Math.max(y, ys[k] - fall);
            }
            // Over an edge the body drapes: it reaches out a little before it bends down, both ways
            // along the path, so a ledge is a curve the spine can follow rather than a corner.
            for (int i = 1; i < count; i++) drape(index(i), index(i - 1));
            for (int i = count - 2; i >= 1; i--) drape(index(i), index(i + 1));
            // Merge points the fall stacked together (a drop's vertical stretch), newest kept.
            int write = 1;
            for (int read = 1; read < count; read++) {
                int from = index(read), last = index(write - 1);
                if (sq(xs[from] - xs[last]) + sq(ys[from] - ys[last]) + sq(zs[from] - zs[last]) < .0025 && read < count - 1) continue;
                int to = index(write);
                xs[to] = xs[from]; ys[to] = ys[from]; zs[to] = zs[from];
                write++;
            }
            if (write < count) {
                // index() counts from the newest; shifting the newest-first view means rebuilding the ring.
                double[] bx = new double[write], by = new double[write], bz = new double[write];
                for (int i = 0; i < write; i++) { int k = index(i); bx[i] = xs[k]; by[i] = ys[k]; bz[i] = zs[k]; }
                start = 0; count = 0;
                for (int i = write - 1; i >= 0; i--) push(bx[i], by[i], bz[i]);
            }
        }

        private void drape(int k, int neighbour) {
            double reach = Math.sqrt(sq(xs[k] - xs[neighbour]) + sq(zs[k] - zs[neighbour]));
            ys[k] = Math.max(ys[k], ys[neighbour] - reach * DRAPE_SLOPE);
        }

        private void trim() {
            double length = 0, limit = BODY_LENGTH + TRAIL_SLACK;
            for (int i = 0; i + 1 < count; i++) {
                length += gap(i);
                if (length > limit) {
                    int drop = count - (i + 2);
                    start = (start + drop) % CAPACITY;
                    count -= drop;
                    return;
                }
            }
        }

        /**
         * Places the joints on the path: joint 0 at the head ({@code ax, ay, az}, which may run a fraction
         * of a tick behind the newest point when rendering) and each next one on the path at exactly its
         * bone length from the last.
         */
        void sample(double ax, double ay, double az, double[] out) {
            // Where the head sits on the path: skip the part of the newest step it has not reached yet.
            int k = 0;
            double tx = x(0) - x(1), ty = y(0) - y(1), tz = z(0) - z(1), tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
            double skip = tl < 1e-6 ? 0 : ((x(0) - ax) * tx + (y(0) - ay) * ty + (z(0) - az) * tz) / tl;
            skip = Math.max(0, Math.min(skip, 3));
            while (k + 1 < count - 1 && skip > gap(k)) { skip -= gap(k); k++; }
            // The polyline is the head, then path points k + 1, k + 2, ...
            int vertices = count - k;
            double cx = ax, cy = ay, cz = az;
            out[0] = cx; out[1] = cy; out[2] = cz;
            int segment = 0;
            double ex = x(count - 2) - x(count - 1), ey = y(count - 2) - y(count - 1), ez = z(count - 2) - z(count - 1);
            double el = Math.sqrt(ex * ex + ey * ey + ez * ez);
            if (el < 1e-6) { ex = 0; ey = 0; ez = 1; el = 1; }
            ex = -ex / el; ey = -ey / el; ez = -ez / el;
            for (int j = 0; j < BONES; j++) {
                double length = LENGTH[j];
                boolean found = false;
                while (segment < vertices - 1) {
                    double px = segment == 0 ? ax : x(k + segment), py = segment == 0 ? ay : y(k + segment), pz = segment == 0 ? az : z(k + segment);
                    double qx = x(k + segment + 1), qy = y(k + segment + 1), qz = z(k + segment + 1);
                    if (sq(qx - cx) + sq(qy - cy) + sq(qz - cz) >= length * length) {
                        double dx = qx - px, dy = qy - py, dz = qz - pz, fx = px - cx, fy = py - cy, fz = pz - cz;
                        double qa = dx * dx + dy * dy + dz * dz, qb = 2 * (fx * dx + fy * dy + fz * dz), qc = fx * fx + fy * fy + fz * fz - length * length;
                        double disc = qb * qb - 4 * qa * qc;
                        double u = qa < 1e-12 || disc < 0 ? 1 : Math.min(1, Math.max(0, (-qb + Math.sqrt(disc)) / (2 * qa)));
                        cx = px + dx * u; cy = py + dy * u; cz = pz + dz * u;
                        found = true;
                        break;
                    }
                    segment++;
                }
                if (!found) { cx += ex * length; cy += ey * length; cz += ez * length; }
                out[(j + 1) * 3] = cx; out[(j + 1) * 3 + 1] = cy; out[(j + 1) * 3 + 2] = cz;
            }
        }
    }

    // Layer weights.

    /** Critically damped second-order follower, with the previous value kept for partial ticks. */
    static final class Drive {
        double value, previous, velocity, target;
        Drive(double start) { value = previous = target = start; }
        void tick(double goal, double rate) {
            target = goal;
            previous = value;
            velocity += rate * rate * (goal - value) - 2 * rate * velocity;
            value += velocity;
        }
        double at(float partial) { return previous + (value - previous) * partial; }
    }

    // Maths.

    /** Where the rig's own neck pivot sits for a root at x/z facing yaw. */
    private static double anchorX(double x, float yaw) { return x + NECK_Z * K * Math.sin(Math.toRadians(yaw)); }
    private static double anchorZ(double z, float yaw) { return z - NECK_Z * K * Math.cos(Math.toRadians(yaw)); }
    private static double liftProfile(double s) { return s >= LIFT_REACH ? 0 : .5 + .5 * Math.cos(Math.PI * s / LIFT_REACH); }
    private static double smooth(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    private static double sq(double v) { return v * v; }
    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    private static double[] rotX(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[]{1, 0, 0, 0, c, -s, 0, s, c}; }
    private static double[] rotY(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[]{c, 0, s, 0, 1, 0, -s, 0, c}; }
    private static double[] rotZ(double a) { double c = Math.cos(a), s = Math.sin(a); return new double[]{c, -s, 0, s, c, 0, 0, 0, 1}; }
    private static double[] mul(double[] a, double[] b) {
        double[] r = new double[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++)
            r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
        return r;
    }
    /** parent^T * child: the child's rotation in its parent's frame. */
    private static void relative(double[] parent, int p, double[] child, int c, double[] out) {
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++)
            out[i * 3 + j] = parent[p + i] * child[c + j] + parent[p + 3 + i] * child[c + 3 + j] + parent[p + 6 + i] * child[c + 6 + j];
    }
    /** Decomposes R = Rz * Ry * Rx into the pose's degrees for {@code bone}. */
    private static void euler(double[] m, int o, float[] pose, int bone) {
        double sy = clamp(-m[o + 6], -1, 1);
        double y = Math.asin(sy), x, z;
        if (Math.abs(sy) < .99999) {
            x = Math.atan2(m[o + 7], m[o + 8]);
            z = Math.atan2(m[o + 3], m[o]);
        } else {
            x = Math.atan2(-m[o + 5], m[o + 4]);
            z = 0;
        }
        int k = bone * 6;
        pose[k + 3] = (float)Math.toDegrees(x);
        pose[k + 4] = (float)Math.toDegrees(y);
        pose[k + 5] = (float)Math.toDegrees(z);
    }

    // For tests and previews.
    double[] joints() { return joint; }
}
