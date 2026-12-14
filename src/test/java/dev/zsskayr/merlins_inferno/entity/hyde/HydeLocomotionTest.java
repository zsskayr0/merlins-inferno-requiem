package dev.zsskayr.merlins_inferno.entity.hyde;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydeLocomotionTest {
    private static HydeLocomotion.Motion at(double x, double y, double z, float yaw) {
        return new HydeLocomotion.Motion(x, y, z, yaw, HydeMovementState.IDLE, false, 0);
    }
    private static HydeLocomotion.Intent run(float yaw) {
        return new HydeLocomotion.Intent(1, 0, yaw, true, false, false, false, false);
    }
    private static double speed(HydeLocomotion.Motion m) { return Math.hypot(m.x(), m.z()); }

    @Test void acceleratesProgressivelyAndCapsCruiseSpeed() {
        var m = at(0, 0, 0, 0);
        var first = HydeLocomotion.step(m, run(0), true, 1, 1);
        assertTrue(speed(first) > 0 && speed(first) < HydeLocomotion.SPRINT_SPEED / 4);
        for (int i = 0; i < 200; i++) m = HydeLocomotion.step(m, run(0), true, 1, 1);
        assertEquals(HydeLocomotion.SPRINT_SPEED, speed(m), 1e-6);
    }
    @Test void diagonalInputCannotOutrunStraightInput() {
        var m = at(0, 0, 0, 0);
        var diagonal = new HydeLocomotion.Intent(1, 1, 0, true, false, false, false, false);
        for (int i = 0; i < 200; i++) m = HydeLocomotion.step(m, diagonal, true, 1, 1);
        assertTrue(speed(m) <= HydeLocomotion.SPRINT_SPEED + 1e-8);
    }
    @Test void brakingComesToRestWithoutReversing() {
        var m = at(0, 0, .7, 0);
        for (int i = 0; i < 20; i++) {
            double previous = speed(m);
            m = HydeLocomotion.step(m, HydeLocomotion.Intent.idle(0), true, 1, 1);
            assertTrue(speed(m) <= previous + 1e-9);
            assertTrue(m.z() >= 0);
        }
        assertEquals(0, speed(m), 1e-8);
    }
    @Test void driftReorientsMomentumWithoutAddingEnergyOrSnappingHeading() {
        var m = at(0, 0, .7, 0);
        var drift = new HydeLocomotion.Intent(1, 0, 90, true, true, false, false, false);
        var next = HydeLocomotion.step(m, drift, true, 1, 1);
        assertTrue(speed(next) < speed(m));
        assertTrue(next.yaw() > 0 && next.yaw() < 45);
        assertTrue(Math.abs(Math.toDegrees(Math.atan2(-next.x(), next.z()))) < next.yaw());
        assertNotEquals(next.yaw(), Math.toDegrees(Math.atan2(-next.x(), next.z())), .1);
    }
    @Test void driftBelowThresholdUsesNormalPrecisionSteering() {
        var m = HydeLocomotion.step(at(0, 0, .1, 0),
                new HydeLocomotion.Intent(1, 0, 90, false, true, false, false, false), true, 1, 1);
        assertNotEquals(HydeMovementState.DRIFT_LEFT, m.state());
        assertNotEquals(HydeMovementState.DRIFT_RIGHT, m.state());
    }
    @Test void jumpRetainsHorizontalMomentum() {
        var launch = HydeLocomotion.step(at(0, 0, .7, 0),
                new HydeLocomotion.Intent(1, 0, 0, true, false, false, true, false), true, 1, 1);
        assertTrue(speed(launch) > .7 && speed(launch) < .8);
        assertEquals(HydeLocomotion.Jump.SHORT.launch, launch.y(), 1e-9);
        assertEquals(HydeMovementState.JUMP, launch.state());
    }
    @Test void airborneJumpRequestsCannotAddAltitudeOrResetBudget() {
        var m = new HydeLocomotion.Motion(0, -.2, .6, 0, HydeMovementState.JUMP, false, 50);
        var next = HydeLocomotion.step(m, new HydeLocomotion.Intent(1, 0, 0, true, false, false, true, false), false, 1, 1);
        assertTrue(next.y() < m.y());
        assertEquals(50, next.glideTicks());
    }
    @Test void tallerArcsRiseMoreSlowlyWithoutLosingHorizontalSpeed() {
        double previousPeak = 0, previousLaunch = Double.POSITIVE_INFINITY;
        int previousDuration = 0;
        for (var arc : HydeLocomotion.Jump.values()) {
            if (arc == HydeLocomotion.Jump.NONE) continue;
            var launch = new HydeLocomotion.Intent(0, 0, 60, false, false, false, true, false);
            var m = HydeLocomotion.step(at(.48, 0, .64, 0), launch, true, 1, 1, arc, .85);
            assertTrue(m.y() < previousLaunch);
            previousLaunch = m.y();
            double peak = 0, height = 0;
            int ticks = 0;
            do {
                assertEquals(.48, m.x(), 1e-9);
                assertEquals(.64, m.z(), 1e-9);
                height += m.y();
                peak = Math.max(height, peak);
                m = HydeLocomotion.step(m, new HydeLocomotion.Intent(0, 0, 120, false, false, false, false, false),
                        false, 1, 1, arc, .85);
                assertTrue(++ticks < 50);
            } while (height > 0);
            double expected = switch (arc) {
                case SHORT -> 2.54;
                case MEDIUM -> 4.72;
                case LONG -> 7.41;
                default -> throw new AssertionError();
            };
            assertEquals(expected, peak, .01);
            assertTrue(peak > previousPeak + 1 && ticks > previousDuration);
            previousPeak = peak;
            previousDuration = ticks;
        }
    }
    @Test void sprintSpeedDependsOnSavedBuild() {
        for (var build : HydeEffort.Build.values()) {
            var effort = new HydeEffort();
            effort.initialize(build);
            var restored = new HydeEffort();
            restored.load(effort.save());
            var m = at(0, 0, 0, 0);
            for (int i = 0; i < 60; i++) m = HydeLocomotion.step(m, run(0), true, 1, 1,
                    HydeLocomotion.Jump.NONE, restored.build().sprintSpeed);
            int expected = switch (build) { case POWERFUL -> 22; case BALANCED -> 24; case LIGHTFOOTED -> 26; };
            assertEquals(expected, speed(m) * 20, 1e-6);
        }
    }
    @Test void glideCruisesFiveBlocksPerSecondAboveEachSprint() {
        for (var build : HydeEffort.Build.values()) {
            var m = new HydeLocomotion.Motion(0, -.1, build.sprintSpeed, 0, HydeMovementState.JUMP, true, 0);
            for (int t = 0; t < 10; t++)
                m = HydeLocomotion.step(m, run(0), false, 1, 1, HydeLocomotion.Jump.NONE, build.sprintSpeed);
            assertEquals(5, (speed(m) - build.sprintSpeed) * 20, 1e-6);
        }
    }
    @Test void glidingAlwaysDescendsAndRespectsCruiseSpeed() {
        var m = new HydeLocomotion.Motion(0, -.01, .7, 0, HydeMovementState.JUMP, true, 0);
        for (int i = 0; i < 600; i++) {
            m = HydeLocomotion.step(m, run(90), false, 1, 1);
            assertTrue(m.y() <= -.12);
            assertTrue(speed(m) <= HydeLocomotion.SPRINT_SPEED + .25 + 1e-9);
            assertEquals(HydeMovementState.GLIDE, m.state());
        }
        assertEquals(600, m.glideTicks());
    }
    @Test void manualToggleStillWorksAfterFourSeconds() {
        var m = new HydeLocomotion.Motion(0, -.3, .7, 0, HydeMovementState.GLIDE, true, 79);
        var toggle = new HydeLocomotion.Intent(1, 0, 0, true, false, false, false, true);
        m = HydeLocomotion.step(m, toggle, false, 1, 1);
        assertEquals(79, m.glideTicks());
        m = HydeLocomotion.step(m, toggle, false, 1, 1);
        assertEquals(80, m.glideTicks());
        for (int i = 0; i < 20; i++) {
            m = HydeLocomotion.step(m, toggle, false, 1, 1);
            assertEquals(i % 2 == 1, m.state() == HydeMovementState.GLIDE);
            assertEquals(80 + (i + 1) / 2, m.glideTicks());
        }
    }
    @Test void landingResetsGlideTimeAndRetainsMotion() {
        var m = new HydeLocomotion.Motion(0, -.2, .6, 0, HydeMovementState.GLIDE, true, 80);
        m = HydeLocomotion.step(m, run(0), true, 1, 1);
        assertEquals(0, m.glideTicks());
        assertFalse(m.glideRequested());
        assertTrue(speed(m) >= .6);
    }
    @Test void iceReducesTractionAndBrakesMoreSlowly() {
        var initial = at(0, 0, .7, 0);
        assertTrue(speed(HydeLocomotion.step(initial, HydeLocomotion.Intent.idle(0), true, .5, 1))
                > speed(HydeLocomotion.step(initial, HydeLocomotion.Intent.idle(0), true, 1.1, 1)));
    }
    @Test void nonFiniteInputIsRejectedAndFiniteInputIsBounded() {
        assertFalse(new HydeLocomotion.Intent(Float.NaN, 0, 0, false, false, false, false, false).finite());
        var in = new HydeLocomotion.Intent(100, -100, Float.MAX_VALUE, true, true, false, true, true).sanitized();
        assertTrue(Math.hypot(in.forward(), in.strafe()) <= 1.000001);
        assertTrue(in.yaw() >= -180 && in.yaw() <= 180);
    }
    @Test void openingMembraneDuringAscentDoesNotGenerateLift() {
        var next = HydeLocomotion.step(at(0, .3, .6, 0),
                new HydeLocomotion.Intent(1, 0, 0, false, false, false, false, true), false, 1, 1);
        assertTrue(next.glideRequested());
        assertTrue(next.y() < .3);
        assertEquals(HydeMovementState.GLIDE, next.state());
        assertEquals((.3 - .08) * .98, next.y(), 1e-9);
    }
    @Test void backwardInputBrakesThenAllowsBackingOutOfNarrowSpaces() {
        var backward = new HydeLocomotion.Intent(-1, 0, 0, false, false, false, false, false);
        var m = HydeLocomotion.step(at(0, 0, .7, 0), backward, true, 1, 1);
        assertEquals(HydeMovementState.BRAKE, m.state());
        for (int i = 0; i < 30; i++) m = HydeLocomotion.step(m, backward, true, 1, 1);
        assertTrue(m.z() < -.05);
        assertTrue(speed(m) < HydeLocomotion.WALK_SPEED);
        assertEquals(0, m.yaw(), 1e-6);
    }
}
