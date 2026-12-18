package dev.zsskayr.merlins_inferno.entity.hyde;

import org.junit.jupiter.api.Test;
import static dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.*;
import static org.junit.jupiter.api.Assertions.*;

class HydeMotionTest {
    private final HydeMotion motion = new HydeMotion();

    private String sample(HydeMovementState state, float speed, double dy) {
        motion.tick(state, speed, 0, dy, 0);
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

    @Test void restingGestureYieldsToMovement() {
        sample(IDLE, 0, 0);
        int ticks = 0;
        while (motion.life().attentive() && ticks++ < 2000) sample(IDLE, 0, 0);
        assertTrue(HydeLibrary.weights("ambient_stand", motion.life().tags()).containsKey(motion.clip()), motion.clip());
        assertTrue(sample(WALK, .07F, 0).startsWith("walk"));
        sample(IDLE, 0, 0);
        assertTrue(motion.life().attentive());
    }

    /** A clip only starts over when the thing itself does. */
    @Test void bitePlaysThroughWhateverItInterrupts() {
        for (var state : new HydeMovementState[]{IDLE, THREAT, SIT, RUN}) {
            var m = new HydeMotion();
            for (int i = 0; i < 40; i++) m.tick(state, state == RUN ? .4F : 0, 0, 0, 0);
            m.bite();
            m.tick(state, 0, 0, 0, 0);
            String bite = m.clip();
            int serial = m.serial();
            assertTrue(bite.startsWith("bite"), bite);
            for (int i = 0; i < 11; i++) {
                m.bite();
                m.tick(state, 0, 0, 0, 0);
                assertEquals(bite, m.clip());
                assertEquals(serial, m.serial(), state.name());
            }
            m.tick(state, state == RUN ? .4F : 0, 0, 0, 0);
            assertFalse(m.clip().startsWith("bite"));
        }
    }

    @Test void warningsArePlayedOutAndVaried() {
        var seen = new java.util.HashSet<String>();
        String before = "";
        int held = 0;
        for (int i = 0; i < 4000; i++) {
            String clip = sample(THREAT, 0, 0);
            if (clip.equals(before)) held++;
            else {
                assertTrue(before.isEmpty() || held >= 10, before + " cut after " + held);
                held = 0;
            }
            before = clip;
            seen.add(clip);
        }
        assertEquals(java.util.Set.of("growl", "snarl", "snap", "guard"), seen);
    }

    @Test void mealEndsWhenTheMeatDoes() {
        sample(IDLE, 0, 0);
        for (int i = 0; i < 9; i++) assertEquals("eat_reach", sample(EAT, 0, 0));
        for (int i = 0; i < 20; i++) assertTrue(sample(EAT, 0, 0).startsWith("eat"));
        motion.on(HydeLife.Event.ATE);
        // One tick between two pieces is not the end of the meal.
        assertTrue(sample(IDLE, 0, 0).startsWith("eat"));
        assertNotEquals("eat_reach", sample(EAT, 0, 0)); // nor does it lower its head twice
        motion.on(HydeLife.Event.ATE);
        for (int i = 0; i < 3; i++) sample(IDLE, 0, 0);
        assertEquals("eat_swallow", motion.clip());
        for (int i = 0; i < HydeLibrary.ticks("eat_swallow") + 4; i++) sample(IDLE, 0, 0);
        assertEquals("lick_muzzle", motion.clip());
    }

    @Test void blowsAreAnsweredFromTheirSide() {
        sample(IDLE, 0, 0);
        motion.struck(-1, false);
        motion.tick(IDLE, 0, 0, 0, 9);
        assertEquals("hurt_left", motion.clip());
        var heavy = new HydeMotion();
        heavy.tick(IDLE, 0, 0, 0, 0);
        heavy.struck(1, true);
        heavy.tick(IDLE, 0, 0, 0, 9);
        assertEquals("hurt_heavy", heavy.clip());
        for (int i = 0; i < HydeLibrary.ticks("hurt_heavy") + 2; i++) heavy.tick(IDLE, 0, 0, 0, 0);
        assertEquals("guard", heavy.clip());
    }

    @Test void aDrinkIsLoweredToAndRisenFrom() {
        sample(IDLE, 0, 0);
        for (int i = 0; i < HydeLibrary.ticks("drink_reach"); i++) assertEquals("drink_reach", sample(DRINK, 0, 0));
        for (int i = 0; i < 50; i++) assertEquals("drink", sample(DRINK, 0, 0));
        sample(IDLE, 0, 0);
        assertEquals("drink_rise", motion.clip());
        for (int i = 0; i < HydeLibrary.ticks("drink_rise") - 2; i++) assertEquals("drink_rise", sample(IDLE, 0, 0));
    }

    @Test void calledAwayFromThePoolItOnlyLeaves() {
        sample(IDLE, 0, 0);
        for (int i = 0; i < 60; i++) sample(DRINK, 0, 0);
        sample(WALK, .1F, 0);
        for (int i = 0; i < 5; i++) assertNotEquals("drink_rise", sample(IDLE, 0, 0));
        // Nor does one that never got its head down come up dripping.
        for (int i = 0; i < 6; i++) sample(DRINK, 0, 0);
        for (int i = 0; i < 5; i++) assertNotEquals("drink_rise", sample(IDLE, 0, 0));
    }

    @Test void itsWindComesBackInStages() {
        sample(IDLE, 0, 0);
        for (int i = 0; i < 30; i++) assertEquals("exhausted_extreme", sample(EXHAUSTED_EXTREME, 0, 0));
        for (int i = 0; i < HydeLibrary.ticks("exhausted_ease"); i++) assertEquals("exhausted_ease", sample(EXHAUSTED, 0, 0));
        for (int i = 0; i < 6; i++) sample(EXHAUSTED, 0, 0);
        for (int i = 0; i < 40; i++) assertEquals("exhausted", sample(EXHAUSTED, 0, 0));
        assertEquals("exhausted_recover", sample(IDLE, 0, 0));
        assertTrue(motion.blend() >= 6);
        for (int i = 0; i < HydeLibrary.ticks("exhausted_recover"); i++) assertEquals("exhausted_recover", sample(IDLE, 0, 0));
        for (int i = 0; i < 12; i++) sample(IDLE, 0, 0);
        assertFalse(motion.clip().startsWith("exhausted"));
    }

    @Test void onlyACollapseHasToBeGotUpFrom() {
        sample(RUN, .4F, 0);
        for (int i = 0; i < 20; i++) assertNotEquals("exhausted_ease", sample(EXHAUSTED, 0, 0));
        assertEquals("exhausted", motion.clip());
        // Walking off it lifts its head over a few ticks, not in one.
        sample(WALK, .1F, 0);
        assertTrue(motion.blend() >= 5);
    }

    @Test void deathIsFinal() {
        for (int i = 0; i < 30; i++) sample(RUN, .45F, 0);
        motion.die();
        assertEquals("death_run", sample(IDLE, 0, 0));
        assertEquals("death_run", sample(RUN, .4F, 0));
        for (int i = 0; i < 40; i++) sample(IDLE, 0, 0);
        assertEquals(motion.turn(0), motion.turn(1), 1e-3);
    }

    @Test void burstAndHardStopOnlyFrameARealGallop() {
        for (int i = 0; i < 30; i++) sample(IDLE, 0, 0);
        assertEquals("launch", sample(RUN, .3F, 0));
        for (int i = 0; i < 6; i++) assertEquals("launch", sample(RUN, .4F, 0));
        assertEquals("run", sample(RUN, .45F, 0));
        for (int i = 0; i < 30; i++) assertEquals("sprint", sample(SPRINT, .5F, 0));
        for (int i = 0; i < 14; i++) assertEquals("brake_hard", sample(BRAKE, .4F, 0));
    }

    @Test void yawWrapDoesNotFlipBank() {
        motion.tick(GLIDE, .4F, 179, -.1, 0);
        motion.tick(GLIDE, .4F, -179, -.1, 0);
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
