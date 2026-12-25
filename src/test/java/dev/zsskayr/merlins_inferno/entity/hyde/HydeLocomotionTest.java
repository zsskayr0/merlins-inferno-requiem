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
        assertEquals(HydeLocomotion.Jump.SHORT.launch(), launch.y(), 1e-9);
        assertEquals(HydeMovementState.JUMP, launch.state());
    }
    @Test void airborneJumpRequestsCannotAddAltitudeOrResetBudget() {
        var m = new HydeLocomotion.Motion(0, -.2, .6, 0, HydeMovementState.JUMP, false, 50);
        var next = HydeLocomotion.step(m, new HydeLocomotion.Intent(1, 0, 0, true, false, false, true, false), false, 1, 1);
        assertTrue(next.y() < m.y());
        assertEquals(50, next.glideTicks());
    }
    @Test void aLongerHoldRisesHigherAndLongerWithoutLosingHorizontalSpeed() {
        double previousPeak = 0;
        int previousDuration = 0;
        for (float charge : new float[]{0, .25F, .5F, .75F, 1}) {
            var arc = HydeLocomotion.Jump.of(charge);
            var launch = new HydeLocomotion.Intent(0, 0, 60, false, false, false, true, false);
            var m = HydeLocomotion.step(at(.48, 0, .64, 0), launch, true, 1, 1, arc, .85);
            double peak = 0, height = 0;
            int ticks = 0;
            do {
                assertEquals(.48, m.x(), 1e-9);
                assertEquals(.64, m.z(), 1e-9);
                height += m.y();
                peak = Math.max(height, peak);
                m = HydeLocomotion.step(m, new HydeLocomotion.Intent(0, 0, 120, false, false, false, false, false),
                        false, 1, 1, arc, .85);
                assertTrue(++ticks < 60);
            } while (height > 0);
            assertEquals(2 + 6 * charge, peak, .1);
            assertTrue(peak > previousPeak + 1 && ticks > previousDuration);
            previousPeak = peak;
            previousDuration = ticks;
        }
    }
    @Test void sprintSpeedIsTheSpeciesOrAthleticsFivePercent() {
        var athletic = new HydeTuning(dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet.of(
                java.util.List.of(dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits.ATHLETIC)));
        for (var tuning : new HydeTuning[] {HydeTuning.BASE, athletic}) {
            var m = at(0, 0, 0, 0);
            for (int i = 0; i < 200; i++) m = HydeLocomotion.step(m, run(0), true, 1, 1,
                    HydeLocomotion.Jump.NONE, tuning.sprintSpeed());
            assertEquals(tuning == athletic ? 37.8 : 36, speed(m) * 20, 1e-6);
        }
    }
    /** From a run, a second of the key gains little and each one after it more than the one before, until it is at its top in the fourth. */
    @Test void aSprintPushesHarderTheLongerItIsHeld() {
        var m = at(0, 0, HydeLocomotion.RUN_SPEED, 0);
        double[] gained = new double[4];
        for (int second = 0; second < 4; second++) {
            double before = speed(m);
            for (int i = 0; i < 20; i++) m = HydeLocomotion.step(m, run(0), true, 1, 1);
            gained[second] = (speed(m) - before) * 20;
        }
        assertTrue(gained[0] > 2 && gained[0] < 5, "the first second gains " + gained[0]);
        for (int i = 1; i < 3; i++) assertTrue(gained[i] > gained[i - 1] + .75, "second " + (i + 1) + " gains " + gained[i]);
        assertTrue(speed(m) > .93 * HydeLocomotion.SPRINT_SPEED, "near its top after four: " + speed(m) * 20);
    }
    @Test void gettingToARunIsAsQuickWithTheKeyAsWithout() {
        var held = at(0, 0, 0, 0);
        var free = held;
        var only = new HydeLocomotion.Intent(1, 0, 0, false, false, false, false, false, true);
        for (int i = 0; i < 16; i++) {
            held = HydeLocomotion.step(held, run(0), true, 1, 1);
            free = HydeLocomotion.step(free, only, true, 1, 1);
        }
        assertEquals(speed(free), speed(held), 1e-9);
    }
    @Test void hoppingIsNoShortcutToTheTop() {
        var ground = at(0, 0, 1, 0);
        var air = new HydeLocomotion.Motion(0, .3, 1, 0, HydeMovementState.JUMP, false, 0);
        double onGround = speed(HydeLocomotion.step(ground, run(0), true, 1, 1));
        double inAir = speed(HydeLocomotion.step(air, run(0), false, 1, 1, HydeLocomotion.Jump.SHORT, HydeLocomotion.SPRINT_SPEED));
        assertTrue(inAir <= onGround + 1e-9 && inAir > 1);
    }
    @Test void glideCruisesFiveBlocksPerSecondAboveEachSprint() {
        for (double sprint : new double[] {HydeTuning.BASE_SPRINT, HydeTuning.BASE_SPRINT * 1.05}) {
            var m = new HydeLocomotion.Motion(0, -.1, sprint, 0, HydeMovementState.JUMP, true, 0);
            for (int t = 0; t < 10; t++)
                m = HydeLocomotion.step(m, run(0), false, 1, 1, HydeLocomotion.Jump.NONE, sprint);
            assertEquals(5, (speed(m) - sprint) * 20, 1e-6);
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
    private static HydeLocomotion.Intent look(float pitch) {
        return new HydeLocomotion.Intent(1, 0, 0, false, false, false, false, false, false, pitch);
    }
    private static HydeLocomotion.Motion glide(HydeLocomotion.Motion m, float pitch, int ticks) {
        for (int i = 0; i < ticks; i++) m = HydeLocomotion.step(m, look(pitch), false, 1, 1);
        return m;
    }
    private static HydeLocomotion.Motion gliding() {
        return glide(new HydeLocomotion.Motion(0, -.12, HydeLocomotion.SPRINT_SPEED, 0, HydeMovementState.GLIDE, true, 0), 0, 40);
    }
    @Test void watchingTheGroundGoByDoesNotDive() {
        var m = glide(gliding(), 20, 40);
        assertEquals(-.12, m.y(), 1e-9);
        assertEquals(HydeLocomotion.SPRINT_SPEED + HydeLocomotion.GLIDE_BONUS, speed(m), 1e-6);
    }
    @Test void lookingDownDivesAndGathersPaceThatOutlastsTheDive() {
        var dived = glide(gliding(), 75, 80);
        assertEquals(HydeLocomotion.DIVE_SPEED, speed(dived), 1e-6);
        assertEquals(-HydeLocomotion.DIVE_SINK, dived.y(), 1e-6);
        var after = glide(dived, 0, 40);
        assertEquals(-.12, after.y(), 1e-6);
        assertTrue(speed(after) > HydeLocomotion.SPRINT_SPEED + HydeLocomotion.GLIDE_BONUS + .3);
    }
    @Test void pullingUpTradesPaceForHeightAndNeverWinsItAllBack() {
        for (int dive : new int[]{5, 10, 20, 40, 100}) {
            var m = gliding();
            double height = 0;
            for (int i = 0; i < dive; i++) { m = glide(m, 75, 1); height += m.y(); }
            for (int i = 0; i < 100; i++) {
                m = glide(m, -40, 1);
                height += m.y();
                assertTrue(height < 0, "climbed above where the dive of " + dive + " began");
            }
            assertEquals(HydeLocomotion.SPRINT_SPEED + HydeLocomotion.GLIDE_BONUS, speed(m), 1e-6);
        }
        assertTrue(peakRise(dived(20)) > 4, "a real dive buys some height back: " + peakRise(dived(20)));
    }
    private static HydeLocomotion.Motion dived(int ticks) { return glide(gliding(), 75, ticks); }
    private static double peakRise(HydeLocomotion.Motion m) {
        double rise = 0, best = 0;
        for (int i = 0; i < 100; i++) {
            m = glide(m, -40, 1);
            rise = m.y() > 0 ? rise + m.y() : 0;
            best = Math.max(best, rise);
        }
        return best;
    }
    @Test void lookingUpWithoutSparePaceIsAPlainGlide() {
        var m = glide(gliding(), -60, 40);
        assertEquals(-.12, m.y(), 1e-9);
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

    // ---- alight

    private static HydeLocomotion.Motion burns(HydeLocomotion.Motion old, HydeLocomotion.Intent in, boolean grounded, HydeLocomotion.Jump arc, boolean low) {
        var step = HydeLocomotion.step(old, in, grounded || in.jump(), 1, 1, arc, HydeLocomotion.SPRINT_SPEED);
        var boost = HydeLocomotion.charge(old, in.yaw(), HydeLocomotion.SPRINT_SPEED, 1, false, HydeLocomotion.Handling.NEUTRAL, low);
        return HydeLocomotion.alight(step, boost, grounded && !in.jump(), arc != HydeLocomotion.Jump.NONE);
    }
    private static HydeLocomotion.Intent pressed(boolean jump, boolean glide) { return new HydeLocomotion.Intent(1, 0, 0, true, false, false, jump, glide); }

    @Test void aLeapOutOfAChargeIsSeenAsOneAndKeepsItsPace() {
        for (boolean low : new boolean[]{false, true}) {
            var m = new HydeLocomotion.Motion(0, -.08, 2.3, 0, HydeMovementState.CHARGE, false, 0);
            assertEquals(HydeMovementState.CHARGE, burns(m, pressed(false, false), true, HydeLocomotion.Jump.NONE, low).state());
            m = burns(m, pressed(true, false), true, HydeLocomotion.Jump.LONG, low);
            assertEquals(HydeMovementState.JUMP, m.state());
            assertEquals(HydeLocomotion.Jump.LONG.launch(), m.y(), 1e-9);
            for (int i = 0; i < 20; i++) {
                m = burns(m, pressed(false, false), false, HydeLocomotion.Jump.LONG, low);
                assertEquals(HydeMovementState.JUMP, m.state());
                assertTrue(speed(m) >= 2.3 - 1e-9);
            }
        }
    }

    @Test void overALedgeItIsStillInItsCharge() {
        var m = new HydeLocomotion.Motion(0, -.3, 2.3, 0, HydeMovementState.CHARGE, false, 0);
        assertEquals(HydeMovementState.CHARGE, burns(m, pressed(false, false), false, HydeLocomotion.Jump.NONE, true).state());
    }

    @Test void theSkinOpensInAChargeAndStaysOpenUntilTheGround() {
        for (boolean low : new boolean[]{false, true}) {
            var m = new HydeLocomotion.Motion(0, -.1, 2.3, 0, HydeMovementState.JUMP, false, 0);
            m = burns(m, pressed(false, true), false, HydeLocomotion.Jump.LONG, low);
            for (int i = 0; i < 60; i++) {
                assertTrue(m.glideRequested());
                assertEquals(HydeMovementState.GLIDE, m.state());
                assertTrue(m.y() > -.2, "it glides, and does not fall");
                m = burns(m, pressed(false, false), false, HydeLocomotion.Jump.LONG, low);
            }
            m = burns(m, pressed(false, false), true, HydeLocomotion.Jump.NONE, low);
            assertEquals(HydeMovementState.CHARGE, m.state());
        }
    }
}
