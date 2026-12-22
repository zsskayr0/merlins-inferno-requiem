package dev.zsskayr.merlins_inferno.entity.cinder;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class CinderBehaviourTest {
    private static CinderStateMachine at(CinderAction action) {
        CinderStateMachine m = new CinderStateMachine();
        m.restore(action, 0, action == CinderAction.LAND_IDLE || action == CinderAction.COOLING);
        for (int i = 0; i < 40; i++) m.tick();
        return m;
    }

    // Timing data.

    @Test void attacksCommitAtLaunchAndFitTheirCap() {
        for (CinderAction a : CinderAction.values()) {
            if (a.attacking()) assertTrue(a.commit > 0 && a.commit < a.ticks, a.name());
            if (a.locked() && a != CinderAction.DEATH) assertTrue(a.ticks > 0, a.name());
            if (a.locomotion()) assertTrue(a.dwell > 0, a.name());
        }
    }

    // State machine.

    @Test void attacksStartOnlyFromLocomotion() {
        assertTrue(at(CinderAction.SWIM).canEnter(CinderAction.LEAP));
        assertTrue(at(CinderAction.LAND_IDLE).canEnter(CinderAction.LAND_ATTACK));
        CinderStateMachine rising = new CinderStateMachine();
        rising.request(CinderAction.RISE);
        assertFalse(rising.canEnter(CinderAction.LAND_ATTACK), "No bite while the body is still rising");
        CinderStateMachine hurt = at(CinderAction.SWIM);
        hurt.request(CinderAction.HURT);
        assertFalse(hurt.canEnter(CinderAction.LEAP), "No strike out of a recoil");
    }

    @Test void lockedActionsRunToTheirLastFrame() {
        CinderStateMachine m = at(CinderAction.SWIM);
        assertTrue(m.request(CinderAction.DASH));
        for (int t = 1; t < CinderAction.DASH.ticks; t++) {
            m.tick();
            assertTrue(m.busy());
            assertFalse(m.canEnter(CinderAction.SWIM));
            assertFalse(m.canEnter(CinderAction.LEAP));
        }
        m.tick();
        assertTrue(m.finished());
        assertTrue(m.request(CinderAction.SWIM));
    }

    @Test void hurtStaggersWindUpButNotACommittedStrike() {
        CinderStateMachine windUp = at(CinderAction.SWIM);
        windUp.request(CinderAction.LEAP);
        for (int t = 0; t < CinderTuning.LEAP_WINDUP - 1; t++) windUp.tick();
        assertTrue(windUp.request(CinderAction.HURT), "A hit before launch staggers the leap");

        CinderStateMachine airborne = at(CinderAction.SWIM);
        airborne.request(CinderAction.LEAP);
        for (int t = 0; t < CinderTuning.LEAP_WINDUP; t++) airborne.tick();
        assertFalse(airborne.request(CinderAction.HURT), "A launched breach keeps its arc");
        assertEquals(CinderAction.LEAP, airborne.current());
    }

    @Test void hurtReactionHasACooldownLongerThanTheClip() {
        CinderStateMachine m = at(CinderAction.SWIM);
        assertTrue(m.request(CinderAction.HURT));
        for (int t = 0; t < CinderAction.HURT.ticks; t++) m.tick();
        m.request(CinderAction.SWIM);
        assertFalse(m.canEnter(CinderAction.HURT), "Rapid hits cannot chain recoils");
        for (int t = CinderAction.HURT.ticks; t < CinderTuning.HURT_REACTION_COOLDOWN; t++) m.tick();
        assertTrue(m.canEnter(CinderAction.HURT));
    }

    @Test void deathIsTerminalAndPreemptsEverything() {
        CinderStateMachine m = at(CinderAction.SWIM);
        m.request(CinderAction.LEAP);
        for (int t = 0; t < 12; t++) m.tick();
        m.die();
        assertEquals(CinderAction.DEATH, m.current());
        for (CinderAction a : CinderAction.values()) assertFalse(m.canEnter(a), a.name());
        m.abort(CinderAction.SWIM);
        assertEquals(CinderAction.DEATH, m.current());
    }

    @Test void locomotionSwapsWaitForTheirDwell() {
        CinderStateMachine m = at(CinderAction.SWIM);
        assertTrue(m.request(CinderAction.FAST));
        assertFalse(m.request(CinderAction.SWIM), "A flickering target cannot thrash the loop");
        for (int t = 0; t < CinderAction.FAST.dwell; t++) m.tick();
        assertTrue(m.request(CinderAction.SWIM));
    }

    @Test void restingStateFollowsMediumRiseAndCold() {
        assertEquals(CinderAction.RISE, CinderStateMachine.locomotionFor(true, false, 0, false));
        assertEquals(CinderAction.LAND_IDLE, CinderStateMachine.locomotionFor(true, true, CinderTuning.COOLING_POSE_START - 1, true));
        assertEquals(CinderAction.COOLING, CinderStateMachine.locomotionFor(true, true, CinderTuning.COOLING_POSE_START, false));
        assertEquals(CinderAction.FAST, CinderStateMachine.locomotionFor(false, true, 500, true));
        assertEquals(CinderAction.SWIM, CinderStateMachine.locomotionFor(false, false, 0, false));
    }

    @Test void loadingNeverResumesTransientActions() {
        CinderStateMachine m = new CinderStateMachine();
        m.restore(CinderAction.LEAP, 12, false);
        assertEquals(CinderAction.SWIM, m.current());
        m.restore(CinderAction.HURT, 3, true);
        assertEquals(CinderAction.LAND_IDLE, m.current());
        m.restore(CinderAction.LAND_IDLE, 50, true);
        assertEquals(CinderAction.LAND_IDLE, m.current());
        assertEquals(50, m.age());
        assertTrue(m.risen(), "A reloaded stranded Cinder does not replay its rise");
    }

    // Body.

    private static final CinderBody.State COLD_STILL = new CinderBody.State(CinderAction.COOLING, 0, 0, false, CinderVitals.COLD_LIMIT);

    private static CinderBody.State swimming(long time) { return new CinderBody.State(CinderAction.SWIM, time, time, false, 0); }

    /** Drives a body along {@code path} (one point per tick, yaw along the motion) and returns it. */
    private static CinderBody drive(double[][] path, java.util.function.LongFunction<CinderBody.State> state) {
        CinderBody body = new CinderBody();
        for (int t = 0; t < path.length; t++) {
            double[] p = path[t], q = path[Math.max(0, t - 1)];
            body.tick(p[0], p[1], p[2], yaw(p, q, t == 0 ? path[1] : null), state.apply(t));
        }
        return body;
    }
    private static float yaw(double[] p, double[] q, double[] next) {
        double dx = next != null ? next[0] - p[0] : p[0] - q[0], dz = next != null ? next[2] - p[2] : p[2] - q[2];
        return CinderSteering.yawToward(new Vec3(dx, 0, dz));
    }
    private static double[][] straightThenTurn() {
        java.util.List<double[]> path = new java.util.ArrayList<>();
        for (int t = 0; t <= 100; t++) path.add(new double[]{t * .2, 64, 0});
        double cx = 20, cz = 2; // Quarter circle of radius 2 to the +z side.
        for (int t = 1; t <= 16; t++) {
            double a = -Math.PI / 2 + t * Math.PI / 32;
            path.add(new double[]{cx + 2 * Math.cos(a), 64, cz + 2 * Math.sin(a)});
        }
        for (int t = 1; t <= 30; t++) path.add(new double[]{22, 64, 2 + t * .2});
        return path.toArray(new double[0][]);
    }
    private static float lastYaw(double[][] path) { return yaw(path[path.length - 1], path[path.length - 2], null); }

    @Test void vertebraeKeepTheirLengthAndThePoseRebuildsThem() {
        double[][] path = straightThenTurn();
        CinderBody body = drive(path, CinderBehaviourTest::swimming);
        double[] p = path[path.length - 1];
        float yaw = lastYaw(path);
        float[] pose = body.pose(p[0], p[1], p[2], yaw, 10, 0, swimming(path.length));
        double[] joints = body.joints();
        for (int j = 0; j < CinderBody.BONES; j++) {
            double d = Math.sqrt(Math.pow(joints[j * 3 + 3] - joints[j * 3], 2) + Math.pow(joints[j * 3 + 4] - joints[j * 3 + 1], 2)
                    + Math.pow(joints[j * 3 + 5] - joints[j * 3 + 2], 2));
            assertEquals(CinderBody.LENGTH[j], d, 1e-9, "Segment " + j);
        }
        // The hurtboxes come from the pose through the rig's own transforms: they must land on the solved joints.
        Vec3[] parts = CinderRig.parts(pose);
        double a = Math.toRadians(180 - yaw), c = Math.cos(a), s = Math.sin(a);
        for (int j = 0; j < CinderBody.BONES; j++) {
            Vec3 m = parts[j + 1];
            double wx = p[0] + m.x * c + m.z * s, wy = p[1] + m.y, wz = p[2] - m.x * s + m.z * c;
            assertEquals(joints[j * 3], wx, 2e-3, "x of joint " + j);
            assertEquals(joints[j * 3 + 1], wy, 2e-3, "y of joint " + j);
            assertEquals(joints[j * 3 + 2], wz, 2e-3, "z of joint " + j);
        }
    }

    @Test void theBodyFollowsThePathTheHeadLaid() {
        double[][] path = straightThenTurn();
        CinderBody body = drive(path, t -> COLD_STILL);
        double[] p = path[path.length - 1];
        body.pose(p[0], p[1], p[2], lastYaw(path), 0, 0, COLD_STILL);
        double[] joints = body.joints();
        for (int j = 0; j < CinderBody.JOINTS; j++) {
            double s = CinderBody.ARC[j], x = joints[j * 3], z = joints[j * 3 + 2];
            // Head run after the turn is 6 blocks, the arc about 3: beyond that the body is still on the first leg.
            if (s > 10) assertEquals(0, z, .15, "Vertebra " + j + " cut the corner");
            if (s < 5) assertEquals(22, x, .2, "Vertebra " + j + " left the new course");
        }
    }

    @Test void backingUpSlidesTheBodyDownItsOwnTrack() {
        java.util.List<double[]> path = new java.util.ArrayList<>();
        for (int t = 0; t <= 100; t++) path.add(new double[]{t * .2, 64, 0});
        for (int t = 1; t <= 10; t++) path.add(new double[]{20 - t * .2, 64, 0});
        CinderBody body = new CinderBody();
        for (double[] p : path) body.tick(p[0], p[1], p[2], -90, COLD_STILL); // Facing +x throughout: it backs up.
        body.pose(18, 64, 0, -90, 0, 0, COLD_STILL);
        double[] joints = body.joints();
        for (int j = 1; j < CinderBody.JOINTS; j++) {
            assertTrue(joints[j * 3] < joints[j * 3 - 3], "Vertebra " + j + " folded over the head");
            assertEquals(0, joints[j * 3 + 2], .1, "Only the faint crawl sway leaves the line");
        }
    }

    @Test void noStateChangeMovesTheBodyFasterThanItsHead() {
        // Every state, twice, in and out of the lava; death last, since nothing follows it.
        java.util.List<CinderAction> list = new java.util.ArrayList<>();
        for (int round = 0; round < 2; round++) for (CinderAction a : CinderAction.values()) if (a != CinderAction.DEATH) list.add(a);
        list.add(CinderAction.DEATH);
        CinderBody body = new CinderBody();
        double[] last = null;
        long time = 0;
        for (int i = 0; i < list.size(); i++) {
            CinderAction action = list.get(i);
            boolean land = action == CinderAction.RISE || action == CinderAction.LAND_IDLE || action == CinderAction.LAND_ATTACK
                    || action == CinderAction.COOLING || i > list.size() / 2 && action == CinderAction.HURT;
            for (int age = 0; age < 24; age++, time++) {
                double x = time * .12, z = Math.sin(time * .03) * 3;
                float yaw = CinderSteering.yawToward(new Vec3(.12, 0, Math.cos(time * .03) * .09));
                CinderBody.State state = new CinderBody.State(action, age, time, land, land ? 300 : 0);
                body.tick(x, 64, z, yaw, state);
                for (float partial : new float[]{0, .5F}) {
                    CinderBody.State frame = new CinderBody.State(action, age + partial, time + partial, land, land ? 300 : 0);
                    body.pose(x - .12 * (1 - partial), 64, z, yaw, 0, partial, frame);
                    double[] joints = body.joints().clone();
                    if (last != null) for (int j = 0; j < CinderBody.JOINTS; j++) {
                        double d = Math.sqrt(Math.pow(joints[j * 3] - last[j * 3], 2) + Math.pow(joints[j * 3 + 1] - last[j * 3 + 1], 2)
                                + Math.pow(joints[j * 3 + 2] - last[j * 3 + 2], 2));
                        assertTrue(d < .3, action + " age " + age + " moved vertebra " + j + " by " + d + " in half a tick");
                    }
                    last = joints;
                }
            }
        }
    }

    @Test void layerDrivesNeverOvershoot() {
        CinderBody.Drive drive = new CinderBody.Drive(0);
        double peak = 0;
        for (int t = 0; t < 200; t++) { drive.tick(1, CinderTuning.DRIVE_RATE); peak = Math.max(peak, drive.value); }
        assertTrue(peak <= 1 + 1e-9, "Critically damped: " + peak);
        assertEquals(1, drive.value, 1e-3);
    }

    // Strike paths.

    @Test void anArchBreachesThroughTheBiteAndPlungesBackIn() {
        double[] start = {0, 60, 0}, bite = {7, 62.5, 0}, exit = {12.6, 60, 0}, dir = {1, 0, 0};
        CinderLunge arch = CinderLunge.arch(start, bite, exit, dir, CinderTuning.LEAP_SPEED, .2);
        assertArrayEquals(bite, arch.point(arch.biteArc()), 1e-9);
        assertArrayEquals(exit, arch.point(arch.length()), 1e-9);
        assertTrue(arch.point(.5)[1] > start[1], "Leaves the lava upward");
        assertTrue(arch.point(arch.length() - .5)[1] > exit[1], "Comes back down into it");
        double[] last = start;
        boolean bit = false;
        int ticks = 0;
        while (!arch.done()) {
            double[] p = arch.step();
            double step = Math.sqrt(Math.pow(p[0] - last[0], 2) + Math.pow(p[1] - last[1], 2) + Math.pow(p[2] - last[2], 2));
            assertTrue(step <= CinderTuning.LEAP_SPEED + 1e-9, "Speed cap: " + step);
            assertTrue(p[0] >= last[0] - 1e-9, "Never turns back");
            bit |= arch.biting();
            last = p;
            assertTrue(++ticks < CinderAction.LEAP.ticks - CinderAction.LEAP.commit, "Flight fits the strike's cap");
        }
        assertTrue(bit);
    }

    @Test void aRetractReachesOutAndPullsBackDownItsHole() {
        double[] start = {0, 60, 0}, bite = {6, 61.5, 2}, dir = CinderLunge.unit(6, 0, 2);
        CinderLunge strike = CinderLunge.retract(start, bite, dir, CinderTuning.BREACH_RISE, CinderTuning.LEAP_SPEED, .3);
        double furthest = 0;
        boolean bitAtFullReach = false;
        int ticks = 0;
        double[] p = start;
        while (!strike.done()) {
            p = strike.step();
            furthest = Math.max(furthest, strike.progress());
            if (strike.returning() && strike.biting()) bitAtFullReach = true;
            assertTrue(++ticks < CinderAction.LEAP.ticks - CinderAction.LEAP.commit, "Retract fits the strike's cap");
        }
        assertEquals(strike.biteArc(), furthest, 1e-9);
        assertTrue(bitAtFullReach);
        assertArrayEquals(start, p, 1e-9);
    }

    // Cold synchronisation.

    @Test void coldLineReproducesTheServerClockWithFewUpdates() {
        CinderVitals vitals = new CinderVitals();
        CinderVitals.ColdLine line = CinderVitals.ColdLine.ZERO;
        int updates = 0;
        for (long time = 1; time <= 1200; time++) {
            double immersed = (time / 150) % 2 == 0 ? 0 : 1; // Alternate 7.5 s ashore and in lava.
            vitals.tick(immersed, false);
            if (!line.predicts(time, vitals.coldTicks(), vitals.rate())) {
                line = new CinderVitals.ColdLine(vitals.coldTicks(), time, vitals.rate());
                updates++;
            }
            assertEquals(vitals.coldTicks(), line.at(time, 0), 1e-9);
            assertTrue(line.at(time, .5F) >= 0 && line.at(time, .5F) <= CinderVitals.COLD_LIMIT);
        }
        assertTrue(updates <= 10, "One update per change of medium, not per tick: " + updates);
    }

    @Test void coldWeakensBites() {
        assertEquals(1F, CinderVitals.damageMultiplier(0));
        assertEquals(.3F, CinderVitals.damageMultiplier(CinderVitals.COLD_LIMIT), 1e-6);
    }

    // Steering.

    @Test void swimmingNeverSlidesSideways() {
        for (float yaw = -180; yaw < 180; yaw += 15) for (int k = 0; k < 24; k++) {
            double a = k * Math.PI / 12;
            Vec3 toward = new Vec3(Math.cos(a) * 9, (k % 5) - 2, Math.sin(a) * 9);
            Vec3 v = CinderSteering.swimVelocity(yaw, toward, CinderTuning.CHASE_SPEED);
            Vec3 f = CinderSteering.forward(yaw);
            Vec3 right = new Vec3(-f.z, 0, f.x);
            assertEquals(0, v.x * right.x + v.z * right.z, 1e-9, "No lateral component");
            assertTrue(v.x * f.x + v.z * f.z >= 0, "Never swims backwards");
            assertTrue(v.length() <= CinderTuning.CHASE_SPEED + 1e-9);
        }
    }

    @Test void swimSlowsWhileTurningAndMatchesAimedSpeedWhenAligned() {
        Vec3 ahead = new Vec3(0, 0, 10);
        assertEquals(CinderTuning.SWIM_SPEED, CinderSteering.swimVelocity(0, ahead, CinderTuning.SWIM_SPEED).length(), 1e-6);
        double behind = CinderSteering.swimVelocity(180, ahead, CinderTuning.SWIM_SPEED).length();
        assertEquals(CinderTuning.SWIM_SPEED * CinderTuning.MISALIGNED_SPEED, behind, 1e-6);
        assertTrue(CinderSteering.swimTurn(CinderTuning.SWIM_TURN, 170) > CinderSteering.swimTurn(CinderTuning.SWIM_TURN, 10));
    }

    @Test void onLandTheSpineLiesOnTheGroundAndHangsOffALedge() {
        CinderBody body = new CinderBody();
        // A ledge at y 64 ending at z = 6: beyond it, nothing within reach.
        body.ground((x, y, z) -> z < 6 ? (y >= 64 ? 64 : Double.NaN) : Double.NaN);
        CinderBody.State land = new CinderBody.State(CinderAction.LAND_IDLE, 50, 0, true, 0, false);
        // The path was laid two blocks up (a leap ended here), facing north, body trailing south over the edge.
        for (int t = 0; t < 60; t++) body.tick(0, 66, 0, 180, land);
        for (int t = 0; t < 20; t++) body.tick(0, 64, 0, 180, land); // It drops onto the ledge and lies there.
        body.pose(0, 64, 0, 180, 0, 0, land);
        double[] j = body.joints();
        double neckRest = j[1];
        for (int i = 3; i < CinderBody.JOINTS; i++) {
            double z = j[i * 3 + 2], y = j[i * 3 + 1];
            if (z < 5) assertTrue(y < neckRest + .6 && y > 63.9, "Vertebra " + i + " lies on the ledge, at y " + y);
            // It drapes over the edge in a curve, then hangs.
            if (z > 8) assertTrue(y < 63.5, "Vertebra " + i + " hangs past the edge, at y " + y);
        }
    }

    @Test void roamingWandersBetweenTheDepthsAndRiversKeepItUp() {
        java.util.Random random = new java.util.Random(3);
        CinderDepth depth = new CinderDepth();
        double deepest = 0, shallowest = 99, last = depth.depth();
        for (int t = 0; t < 6000; t++) {
            double d = depth.tick(20, Double.NaN, false, random::nextDouble);
            assertTrue(Math.abs(d - last) <= CinderTuning.DEPTH_RATE + 1e-9, "Dives and rises ease, never jump");
            last = d;
            if (t > 400) { deepest = Math.max(deepest, d); shallowest = Math.min(shallowest, d); }
        }
        assertTrue(deepest > 8, "Roaming dives deep out of sight: " + deepest);
        assertTrue(shallowest < 2, "And comes back up along the surface: " + shallowest);
        for (int t = 0; t < 400; t++) last = depth.tick(3, Double.NaN, false, random::nextDouble);
        assertTrue(last <= 3 - CinderTuning.DEPTH_FLOOR_CLEARANCE + 1e-9 || last <= CinderTuning.CRUISE_DEPTH + 1e-9,
                "A shallow river holds it near the surface: " + last);
    }

    @Test void preyDrawsItUpFromTheDeep() {
        CinderDepth depth = new CinderDepth();
        double far = 0, near = 0;
        for (int t = 0; t < 600; t++) far = depth.tick(20, 40, false, () -> .9);
        for (int t = 0; t < 600; t++) near = depth.tick(20, 8, false, () -> .9);
        assertEquals(CinderTuning.STALK_DEPTH, far, .05, "Stalks deep while the prey is far");
        assertEquals(CinderTuning.CRUISE_DEPTH, near, .05, "Rises under the prey to strike");
        double retreat = 0;
        for (int t = 0; t < 600; t++) retreat = depth.tick(20, 8, true, () -> .9);
        assertEquals(CinderTuning.RETREAT_DEPTH, retreat, .05);
    }

    @Test void aStrikeOffToTheSideWithAPauseLeavesTheBodyAsItWas() {
        CinderBody body = new CinderBody();
        CinderBody.State still = new CinderBody.State(CinderAction.LAND_IDLE, 50, 0, true, 0);
        CinderBody.State strike = new CinderBody.State(CinderAction.LAND_ATTACK, 20, 0, true, 0);
        // Laid out crawling west, then a pause: the same point recorded again and again.
        for (int t = 0; t <= 80; t++) body.tick(20 - t * .25, 64, 0, 90, still);
        for (int t = 0; t < 10; t++) body.tick(0, 64, 0, 90, still);
        body.pose(0, 64, 0, 90, 0, 0, still);
        double[] before = body.joints().clone();
        // Out at 45 degrees from the body's line, a hold at the bite, and back down the same path.
        double[][] path = new double[9][];
        for (int i = 0; i < path.length; i++) path[i] = new double[]{-i * .4, 64 + i * .03, i * .4};
        for (double[] p : path) body.tick(p[0], p[1], p[2], 135, strike);
        for (int t = 0; t < 3; t++) body.tick(path[8][0], path[8][1], path[8][2], 135, strike);
        for (int i = path.length - 1; i >= 0; i--) body.tick(path[i][0], path[i][1], path[i][2], 135, strike);
        for (int t = 0; t < 5; t++) body.tick(0, 64, 0, 90, still);
        body.pose(0, 64, 0, 90, 0, 0, still);
        double[] after = body.joints();
        // The crawl's wave moves on meanwhile, so compare the shape, not each vertebra: a fold would halve the span.
        int tail = (CinderBody.JOINTS - 1) * 3;
        double spanBefore = Math.hypot(before[tail] - before[0], before[tail + 2] - before[2]);
        double spanAfter = Math.hypot(after[tail] - after[0], after[tail + 2] - after[2]);
        assertEquals(spanBefore, spanAfter, .5, "The body folded back after the strike");
        assertEquals(0, Math.hypot(after[tail] - before[tail], after[tail + 2] - before[tail + 2]), .8, "The tail stays where it lay");
    }

    @Test void noTwoVertebraeBendMoreThanTheLimit() {
        CinderBody body = new CinderBody();
        CinderBody.State still = new CinderBody.State(CinderAction.LAND_IDLE, 50, 0, true, 0, false);
        for (int t = 0; t < 30; t++) body.tick(0, 64, 0, 0, still);
        // A tight U-turn while barely moving, and the head looking straight back over the body.
        for (int t = 0; t < 60; t++) body.tick(Math.sin(t * .05) * .6, 64, -Math.cos(t * .05) * .6, t * 3, still);
        body.pose(0, 64, .6, 180, 0, 0, still);
        double[] j = body.joints();
        for (int b = 1; b < CinderBody.JOINTS - 1; b++) {
            double ax = j[b * 3] - j[b * 3 - 3], ay = j[b * 3 + 1] - j[b * 3 - 2], az = j[b * 3 + 2] - j[b * 3 - 1];
            double bx = j[b * 3 + 3] - j[b * 3], by = j[b * 3 + 4] - j[b * 3 + 1], bz = j[b * 3 + 5] - j[b * 3 + 2];
            double cos = (ax * bx + ay * by + az * bz) / Math.sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz));
            assertTrue(Math.toDegrees(Math.acos(Math.min(1, cos))) <= CinderTuning.BEND_LIMIT + .5, "Bend at vertebra " + b);
        }
    }

    @Test void theBodysCourseIsWhereItsNeckPoints() {
        CinderBody body = new CinderBody();
        CinderBody.State still = new CinderBody.State(CinderAction.LAND_IDLE, 50, 0, true, 0);
        for (int t = 0; t <= 40; t++) body.tick(t * .2, 64, 0, -90, still); // Crawling east.
        assertEquals(-90, body.courseYaw(0), 1);
        for (int t = 0; t < 20; t++) body.tick(8, 64, 0, 30, still); // The head alone turns.
        assertEquals(-90, body.courseYaw(0), 1, "Turning the head does not turn the body");
    }

    @Test void aRetractThatPausesAndAcceleratesBackStillSlidesDownItsPath() {
        CinderBody body = new CinderBody();
        CinderBody.State swim = new CinderBody.State(CinderAction.SWIM, 50, 0, false, 0);
        CinderBody.State leap = new CinderBody.State(CinderAction.LEAP, 20, 0, false, 0);
        for (int t = 0; t <= 80; t++) body.tick(-20 + t * .25, 57, 0, -90, swim); // Swimming east, 4 under.
        float before = body.courseYaw(0);
        // Up the bank to the bite, a pause there, then back down: slow at first, faster, slowing in.
        double[] out = {.2, .45, .7, .75, .75, .7, .6, .3};
        double s = 0;
        for (double step : out) { s += step; body.tick(s, 57 + s * .6, 0, -90, leap); }
        for (int t = 0; t < 3; t++) body.tick(s, 57 + s * .6, 0, -90, leap);
        double[] back = {.09, .18, .28, .36, .44, .52, .55, .55, .5, .4, .3, .17};
        for (double step : back) { s = Math.max(0, s - step); body.tick(s, 57 + s * .6, 0, -90, leap); }
        assertEquals(before, body.courseYaw(0), 15, "The body still points the way it swam, not back along the strike");
    }

    @Test void crawlCurvesForwardInsteadOfPivoting() {
        Vec3 east = new Vec3(5, 0, 0);
        for (float yaw = -180; yaw < 180; yaw += 10) {
            Vec3 v = CinderSteering.crawlVelocity(yaw, east, CinderTuning.CRAWL_SPEED);
            Vec3 f = CinderSteering.forward(yaw);
            assertEquals(0, v.x * f.z - v.z * f.x, 1e-9, "Only along its own course");
            assertTrue(v.dot(f) >= CinderTuning.CRAWL_SPEED * CinderTuning.CRAWL_TURNING_SPEED - 1e-9, "Never stops to pivot");
            assertTrue(v.length() <= CinderTuning.CRAWL_SPEED + 1e-9);
        }
        assertEquals(-90, CinderSteering.yawToward(east), 1e-4);
        assertEquals(0, Mth.wrapDegrees(CinderSteering.yawToward(CinderSteering.forward(37)) - 37), 1e-3);
    }

    @Test void turningTheHeadInPlaceLeavesTheBodyWhereItLies() {
        CinderBody body = new CinderBody();
        CinderBody.State still = new CinderBody.State(CinderAction.LAND_IDLE, 50, 0, true, 0);
        for (int t = 0; t < 20; t++) body.tick(0, 64, 0, -90, still);
        body.pose(0, 64, 0, -90, 0, 0, still);
        double[] before = body.joints().clone();
        // Cobra tracking as far as the neck turns (the motor never lets the head twist further on land).
        for (int t = 0; t < 40; t++) body.tick(0, 64, 0, -90 + t * CinderTuning.HEAD_TWIST / 40, still);
        body.pose(0, 64, 0, -90 + CinderTuning.HEAD_TWIST, 0, 0, still);
        double[] after = body.joints();
        // The turn curls the front of the body (no vertebra bends past the limit); the rest keeps its place.
        for (int j = 8; j < CinderBody.JOINTS; j++)
            assertEquals(before[j * 3 + 2], after[j * 3 + 2], .3, "Vertebra " + j + " was dragged by the head");
    }

    @Test void groundFrictionStopsASlidingBodyQuickly() {
        double v = CinderTuning.LEAP_SPEED, travelled = 0;
        for (int t = 0; t < 40; t++) { travelled += v; v *= CinderTuning.GROUND_FRICTION; }
        assertTrue(travelled < 3, "Momentum on land dies within a few blocks: " + travelled);
    }
}
