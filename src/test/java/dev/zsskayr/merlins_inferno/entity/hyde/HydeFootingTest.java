package dev.zsskayr.merlins_inferno.entity.hyde;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HydeFootingTest {
    private final HydeFooting footing = new HydeFooting();

    private void stand(HydeFooting.Ground ground, int ticks) {
        for (int i = 0; i < ticks; i++) footing.tick(true, true, 1, 0, 0, ground);
    }

    @Test void flatGroundLeavesItAsTheClipPosedIt() {
        stand((aside, ahead, around, span) -> 0, 30);
        assertEquals(0, footing.pitch(1), .001);
        assertEquals(0, footing.roll(1), .001);
        assertEquals(0, footing.up(1), .001);
        assertEquals(0, footing.tail(1), .001);
        for (int i = 0; i < HydeFooting.PAWS; i++) assertEquals(0, footing.ground(i, 1), .001);
    }

    @Test void standingAcrossAStepItLiesNoseUpWithEachPawOnItsOwnBlock() {
        stand((aside, ahead, around, span) -> ahead > 0 ? 1 : 0, 30);
        assertTrue(footing.pitch(1) > .3, "nose up, was " + footing.pitch(1));
        assertEquals(1, footing.ground(0, 1), .01);
        assertEquals(1, footing.ground(1, 1), .01);
        assertEquals(0, footing.ground(2, 1), .01);
        assertEquals(0, footing.ground(3, 1), .01);
        assertTrue(footing.tail(1) > 0, "the tail lifts off the ground the tipped body would put it into");
    }

    @Test void acrossASlopeItRollsToTheHighSide() {
        stand((aside, ahead, around, span) -> aside * .5, 30);
        assertTrue(footing.roll(1) > .1, "right side up, was " + footing.roll(1));
        stand((aside, ahead, around, span) -> -aside * .5, 30);
        assertTrue(footing.roll(1) < -.1);
    }

    @Test void aStepClimbedIsNotSeenAsAJumpOfTheBody() {
        stand((aside, ahead, around, span) -> 0, 20);
        footing.tick(true, true, 1, 1, .15, (aside, ahead, around, span) -> 0);
        assertTrue(footing.up(1) < -.3, "the body stays behind the rise, was " + footing.up(1));
        for (int i = 0; i < 30; i++) footing.tick(true, true, 1, 0, .15, (aside, ahead, around, span) -> 0);
        assertEquals(0, footing.up(1), .01);
    }

    @Test void offTheGroundItLetsGoOfTheSlope() {
        stand((aside, ahead, around, span) -> ahead > 0 ? 1 : 0, 30);
        for (int i = 0; i < 30; i++) footing.tick(false, true, 1, 0, 1, (aside, ahead, around, span) -> ahead > 0 ? 1 : 0);
        assertEquals(0, footing.pitch(1), .001);
        assertEquals(0, footing.up(1), .001);
        assertEquals(0, footing.plant(1), .02);
    }

    /** A hillside of one block every few, taken with the box jumping each step whole, as the game has it. */
    @Test void aHillsideIsDrawnAsASlopeNotAsSteps() {
        for (double speed : new double[]{.3, .75, 2.15}) for (int tread : new int[]{1, 2, 3}) {
            var hyde = new HydeFooting();
            double at = 0, feet = Math.floor((at + .7) / tread), low = 99, high = -99, last = 0, jolt = 0, going = 0;
            for (int i = 0; i < 160; i++) {
                double was = feet;
                at += speed;
                feet = Math.floor((at + .7) / tread); // the front of the box is on the step first
                double here = at, now = feet;
                hyde.tick(true, true, 1, now - was, speed, (aside, ahead, around, span) -> {
                    double top = Math.floor((here + ahead) / tread) - now;
                    return top > around + span || top < around - span ? around - span : top;
                });
                double drawn = feet + hyde.up(1), off = drawn - at / tread;
                if (i > 60) {
                    low = Math.min(low, off);
                    high = Math.max(high, off);
                    jolt = Math.max(jolt, Math.abs(drawn - last - going));
                }
                going = drawn - last;
                last = drawn;
            }
            assertTrue(high - low < .4, "bobs " + (high - low) + " at " + speed + " over treads of " + tread);
            assertTrue(jolt < .3, "jolts " + jolt + " at " + speed + " over treads of " + tread);
        }
    }
}
