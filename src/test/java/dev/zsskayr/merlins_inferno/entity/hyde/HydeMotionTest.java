package dev.zsskayr.merlins_inferno.entity.hyde;

import org.junit.jupiter.api.Test;
import static dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.*;
import static org.junit.jupiter.api.Assertions.*;

class HydeMotionTest {
    private final HydeMotion motion = new HydeMotion();

    private String sample(HydeMovementState state, float speed, double dy) {
        motion.tick(state, speed, 0, dy, 0, false, 1);
        return motion.clip();
    }

    @Test void cadenceTracksSpeedWithinOneClip() {
        assertEquals("sprint", sample(SPRINT, .48F, 0));
        double rate = motion.rate();
        assertEquals("sprint", sample(SPRINT, .70F, 0));
        assertEquals(.70 / .48, motion.rate() / rate, 1e-5);
        assertTrue(motion.load(1) > 0);
        assertEquals("brake", sample(BRAKE, .4F, 0));
        assertTrue(motion.load(1) < 0);
        assertEquals("run", sample(RUN, .3F, 0));
    }

    @Test void launchIsLatchedAndFallCannotRetriggerIt() {
        assertEquals("jump_run", sample(JUMP, .24F, .45));
        assertEquals("jump_run", sample(JUMP, .20F, .05));
        assertEquals("fall", sample(JUMP, .20F, -.1));
        assertEquals("fall", sample(JUMP, .20F, .03));
        sample(JUMP, .20F, -.51);
        for (int i=0; i<4; i++) assertEquals("landing_heavy", sample(LANDING, .2F, 0));
        assertEquals("trot", sample(TROT, .2F, 0));
    }

    @Test void glideHasSoftContactAndReleasesIntoDrift() {
        assertEquals("jump", sample(JUMP, 0, .6));
        assertEquals("fall", sample(JUMP, 0, -.48));
        assertEquals("glide", sample(GLIDE, .6F, -.12));
        assertEquals(2, motion.blend());
        assertEquals("landing", sample(LANDING, .55F, 0));
        assertEquals("drift_left", sample(DRIFT_LEFT, .54F, 0));
        assertEquals("drift_right", sample(DRIFT_RIGHT, .53F, 0));
    }

    @Test void shortDropDoesNotTriggerTakeoffOrHeavyImpact() {
        assertEquals("fall", sample(JUMP, .08F, -.13));
        assertEquals("walk", sample(WALK, .08F, 0));
        assertEquals("impact", sample(IMPACT, 0, 0));
        assertEquals("impact", sample(IDLE, 0, 0));
        assertEquals("jump", sample(JUMP, 0, .5));
    }

    @Test void restingGestureDependsOnProximityAndYieldsToMovement() {
        var tame = new HydeMotion();
        for (int i=0; i<166; i++) {
            sample(IDLE, 0, 0);
            tame.tick(IDLE, 0, 0, 0, 0, true, 1);
        }
        assertEquals("alert", motion.clip());
        assertEquals("trust", tame.clip());
        assertEquals("walk", sample(WALK, .07F, 0));
        assertEquals("idle", sample(IDLE, 0, 0));
    }

    @Test void yawWrapDoesNotFlipBank() {
        motion.tick(GLIDE, .4F, 179, -.1, 0, false, 1);
        motion.tick(GLIDE, .4F, -179, -.1, 0, false, 1);
        assertEquals(-.18, motion.turn(1), .001);
        assertEquals(-.09, motion.turn(.5F), .001);
    }
    @Test void frontStepRaisesChestAndFlarePrecedesContact() {
        motion.terrain(.5F, 0, false);
        assertTrue(motion.pitch(1) < 0);
        assertTrue(motion.height(1) > 0);
        assertEquals("glide", sample(GLIDE, .5F, -.12));
        motion.terrain(0, 0, true);
        assertEquals("fall", sample(GLIDE, .5F, -.12));
        assertEquals(4, motion.blend());
        assertEquals("fall", sample(GLIDE, .5F, -.12));
        assertEquals("landing", sample(LANDING, .5F, 0));
    }
}
