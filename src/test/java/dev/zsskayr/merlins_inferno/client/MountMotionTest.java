package dev.zsskayr.merlins_inferno.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MountMotionTest {
    private static final dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies SOLSTICE = dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies.SOLSTICE;
    @Test void resourcesAcrossFrameRates() {
        for (int fps : new int[]{15, 30, 60, 144}) {
            var m = new MountMotion();
            m.update(0, 1, true, 0, 100, 100, 0, 100, false, -1, -1);
            for (int i = 1; i <= fps; i++)
                m.update(Math.round(i * 1000d / fps), 1, true, 0, 20, 100, 85, 100, false, 1, .5f);
            assertEquals(.2, m.health.fill, .001);
            assertEquals(.85, m.stamina.fill, .001);
            assertEquals(0, m.health.ghost());
            assertEquals(1, m.jump.fill);
            assertEquals(.5, m.exit.fill, .001);
            m.update(1050, 1, true, 0, 20, 100, 85, 100, false, -1, -1);
            assertTrue(m.exit.fill < .5 && m.exit.alpha > 0);
            for (int i = 1; i <= 2 * fps; i++)
                m.update(1050 + Math.round(i * 1000d / fps), 1, false, 0, 0, 0, 0, 0, false, -1, -1);
            assertFalse(m.visible());
            assertEquals(0, m.jump.alpha);
        }
    }

    private long now;

    /** Rides, or has got off, for so long at 100 frames a second. */
    private void run(MountMotion m, int ms, boolean riding, float leap, float charge, float dismount) {
        for (int i = 0; i < ms; i += 10) m.update(now += 10, 1, riding, 0, 100, 100, 80, 100, false, leap, charge, dismount);
    }

    @Test void chargeShowsBreathWhileItRuns() {
        var m = new MountMotion();
        run(m, 1500, true, -1, -1, -1);
        assertTrue(m.ribbons.isEmpty());
        run(m, 200, true, -1, .8f, -1);
        run(m, 500, true, -1, .4f, -1);
        assertEquals(1, m.charge.alpha);
        assertEquals(.4, m.charge.fill, .001);
        assertEquals(0, m.jump.alpha);
        run(m, 300, true, -1, -1, -1);
        assertEquals(0, m.charge.alpha);
        assertTrue(m.ribbons.isEmpty());
    }

    @Test void aJourneyFillsItsRibbonAndMakesWay() {
        var m = new MountMotion();
        run(m, 1500, true, -1, -1, -1);
        for (int i = 0; i < 100; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .5f, -1, -1);
        assertEquals(1, m.trip.alpha);
        assertEquals(.5, m.trip.fill, .01);
        // whatever comes after it takes the top; over, it goes back in
        for (int i = 0; i < 60; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, .9f, .6f, -1, -1);
        assertEquals(0, m.row(m.fire));
        assertEquals(1, m.row(m.trip), .001);
        run(m, 600, true, -1, -1, -1);
        assertTrue(m.ribbons.isEmpty());
    }

    @Test void newestRibbonTakesTheTop() {
        var m = new MountMotion();
        run(m, 1500, true, -1, -1, -1);
        // Whichever it is, alone it lies at the top.
        run(m, 400, true, -1, -1, .5f);
        assertEquals(0, m.row(m.exit));
        run(m, 400, true, -1, -1, -1);
        run(m, 400, true, -1, .8f, -1);
        assertEquals(0, m.row(m.charge));
        // A second comes in above and pushes it down, never jumping.
        float before = 0;
        for (int i = 0; i < 60; i++) {
            run(m, 10, true, .5f, .8f, -1);
            float row = m.row(m.charge);
            assertTrue(row >= before && row - before < .15, row + " after " + before);
            assertTrue(m.jump.alpha == 0 || row > .9);
            before = row;
        }
        assertEquals(1, m.row(m.charge));
        assertEquals(0, m.row(m.jump));
        assertEquals(1, m.jump.alpha);
        // The top one leaves and the other takes its place again.
        for (int i = 0; i < 60; i++) {
            run(m, 10, true, -1, .8f, -1);
            float row = m.row(m.charge);
            assertTrue(row <= before && before - row < .15, row + " after " + before);
            before = row;
        }
        assertEquals(0, m.row(m.charge));
        assertEquals(java.util.List.of(m.charge), m.ribbons);
    }

    @Test void calledBackFromUnderAnotherItReturnsAtTheTop() {
        var m = new MountMotion();
        run(m, 1500, true, -1, -1, -1);
        run(m, 400, true, .5f, -1, -1);
        run(m, 600, true, .5f, .8f, -1);
        assertEquals(1, m.row(m.jump));
        run(m, 50, true, -1, .8f, -1);
        run(m, 900, true, .5f, .8f, -1);
        assertEquals(0, m.row(m.jump));
        assertEquals(1, m.jump.alpha);
        assertEquals(1, m.row(m.charge));
    }

    @Test void pageComesFirstAndLeavesLast() {
        var m = new MountMotion();
        float slide = 0, banner = 0;
        for (int i = 0; i < 150; i++) {
            run(m, 10, true, -1, .5f, -1);
            assertTrue(m.slide() >= slide && m.banner() >= banner);
            slide = m.slide();
            banner = m.banner();
            if (banner > 0) assertEquals(1, slide);
            if (!m.ribbons.isEmpty()) assertEquals(1, m.settle());
        }
        assertEquals(1, m.card(3));
        for (int i = 0; m.visible(); i++) {
            assertTrue(i < 200);
            run(m, 10, false, -1, -1, -1);
            // The ribbon rolls up, then the banner goes, and only then the page.
            if (!m.ribbons.isEmpty()) assertEquals(1, m.banner());
            if (m.slide() < 1) assertEquals(0, m.banner());
        }
        assertTrue(m.ribbons.isEmpty());
    }

    @Test void withoutMotionAllIsImmediate() {
        var m = new MountMotion();
        m.update(0, 0, true, 0, 100, 100, 80, 100, false, .5f, .8f, -1);
        assertEquals(1, m.banner());
        assertEquals(1, m.jump.alpha);
        assertEquals(1, m.charge.alpha);
        assertEquals(1, m.row(m.jump));
        m.update(1, 0, false, 0, 100, 100, 80, 100, false, -1, -1, -1);
        assertFalse(m.visible());
        assertTrue(m.ribbons.isEmpty());
    }

    @Test void chainedHitsRecoveryAndResize() {
        var hp = new MountMotion.Meter(true);
        hp.update(100, 100, false, 0, 1);
        hp.update(70, 100, false, 16, 1);
        hp.update(40, 100, false, 16, 1);
        assertEquals(1, hp.trail);
        assertTrue(hp.damage > 0 && hp.fill > .4f);
        hp.update(90, 100, false, 70, 1);
        assertTrue(hp.gleam() > 0 && hp.fill > hp.recovery);
        hp.update(90, 150, false, 200, 1);
        assertTrue(hp.maxChange > 0 && hp.damage == 0);
        hp.update(10, 100, false, 10, 0);
        assertEquals(.1f, hp.fill);
        assertEquals(0, hp.damage);
    }

    @Test void exhaustionFollowsTheMount() {
        var bar = new MountMotion.Meter(false);
        bar.update(10, 100, false, 0, 1);
        bar.update(0, 100, true, 16, 1);
        assertTrue(bar.exhaustion > 0);
        bar.update(80, 100, true, 800, 1);
        assertEquals(1, bar.fatigue, .001);
        bar.update(90, 100, false, 30, 1);
        assertTrue(bar.fatigue > 0 && bar.fatigue < 1);
    }

    /** The hold that ends a journey lasts half a second: the journey's own ribbon tells it, well before the middle of it. */
    @Test void theHoldThatEndsAJourneyIsToldOnItsRibbon() {
        var m = new MountMotion();
        long now = 0;
        for (int i = 0; i < 200; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .4f, -1, -1);
        assertEquals(1, m.trip.alpha);
        assertEquals(0, m.reins);
        for (int i = 1; i <= 25; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .4f, i / 50f, -1);
        assertEquals(1, m.reins);
        assertTrue(m.grip > .4 && m.grip <= .5, "full " + m.grip);
        assertEquals(java.util.List.of(m.trip), m.ribbons);
        // let go early, the way ahead comes back
        for (int i = 0; i < 20; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .4f, -1, -1);
        assertEquals(0, m.reins);
        assertEquals(0, m.grip);
        // to the end, it is seen full before it does, though the key counts for nothing any more
        for (int i = 1; i <= 50; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .4f, i / 50f, -1);
        for (int i = 0; i < 15; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .4f, -1, -1);
        assertEquals(1, m.reins);
        assertEquals(1, m.grip);
        for (int i = 0; i < 40; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, -1, .4f, -1, -1);
        assertEquals(0, m.reins);
        assertEquals(java.util.List.of(m.trip), m.ribbons);
    }

    /** A plain cruise has no ribbon to tell it on, so the hold has its own, well out by the middle of it, even under another. */
    @Test void theHoldThatEndsACruiseIsSeenAtOnce() {
        var m = new MountMotion();
        long now = 0;
        for (int i = 0; i < 200; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, .4f, -1, -1, -1);
        for (int i = 1; i <= 25; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, .4f, -1, i / 50f, -1);
        assertTrue(m.let.alpha > .9, "out " + m.let.alpha);
        assertTrue(m.let.fill > .4, "full " + m.let.fill);
        assertEquals(1, m.row(m.let));
        assertEquals(0, m.reins);
        for (int i = 0; i < 100; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1, .4f, -1, -1, -1);
        assertEquals(java.util.List.of(m.fire), m.ribbons);
    }

    /** The speed's slip comes out in the air and goes back in on the ground, before the page does. */
    @Test void theSpeedHangsThereOnlyInTheAir() {
        var m = new MountMotion();
        long now = 0;
        for (int i = 0; i < 200; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1);
        assertEquals(0, m.gauge.out);
        for (int i = 0; i < 40; i++) fly(m, now += 10, true, 30);
        assertEquals(1, m.gauge.out);
        assertEquals(30, m.gauge.read);
        assertEquals(108, m.gauge.hourly);
        // a speed that wavers about a half does not make the number flicker
        for (int i = 0; i < 100; i++) {
            fly(m, now += 100, true, 30.5F + (i % 2 == 0 ? .05F : -.05F));
            assertEquals(30, m.gauge.read);
        }
        for (int i = 0; i < 60; i++) fly(m, now += 10, true, 61);
        assertEquals(61, m.gauge.read);
        assertEquals(61, m.gauge.speed, .1);
        // down: it keeps what it said while it goes
        for (int i = 0; i < 10; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1);
        assertTrue(m.gauge.out > 0 && m.gauge.out < 1);
        assertEquals(61, m.gauge.read);
        for (int i = 0; i < 30; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1);
        assertEquals(0, m.gauge.out);
        // off its back in mid air, the page waits for it
        for (int i = 0; i < 40; i++) fly(m, now += 10, true, 30);
        for (int i = 0; i < 200 && m.visible(); i++) {
            fly(m, now += 10, false, 30);
            assertTrue(m.gauge.out == 0 || m.ready());
        }
        assertFalse(m.visible());
        // with no motion it is simply there, or not
        m = new MountMotion();
        fly(m, 1, true, 30);
        fly(m, 2, true, 30);
        assertEquals(1, m.gauge.out);
    }
    /** The wind is green while the breath comes back, and only then; it runs faster the faster it flies, and not at all without motion. */
    @Test void theWindTellsThePace() {
        var gauge = new SpeedGauge.State();
        assertEquals(4, java.util.stream.IntStream.of(SpeedGauge.tone(18, SOLSTICE, true), SpeedGauge.tone((float) SOLSTICE.cruise(), SOLSTICE, false),
                SpeedGauge.tone((float) SOLSTICE.sprint(), SOLSTICE, false), SpeedGauge.tone((float) SOLSTICE.bolt(), SOLSTICE, false)).distinct().count());
        // slow and working for it is no rest
        assertEquals(SpeedGauge.tone(30, SOLSTICE, false), SpeedGauge.tone(15, SOLSTICE, false));
        for (boolean easing : new boolean[]{false, true, false}) {
            for (int i = 0; i < 80; i++) {
                gauge.tell(easing ? 18 : 30, SOLSTICE, easing);
                gauge.update(true, 10, 1);
            }
            assertEquals(SpeedGauge.tone(easing ? 18 : 30, SOLSTICE, easing), gauge.wind());
            assertEquals(easing ? 1 : 0, gauge.rest, .01F);
        }
        float slow = run(10, 1), fast = run(60, 1);
        assertTrue(slow > 0 && fast > 5 * slow, slow + " " + fast);
        assertEquals(0, run(60, 0));
    }
    /** Its gait, and the colour of what it leaves, are those of its effort. */
    @Test void theGroundsPaceIsItsEffort() {
        var state = dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.TROT;
        assertTrue(GroundPace.hyde(6, state, 24).easing());
        assertFalse(GroundPace.hyde(6, state.SWIM, 24).easing());
        assertFalse(GroundPace.hyde(3, state.CLIMB, 24).easing());
        assertEquals(GroundPace.ASH, GroundPace.hyde(15, state.RUN, 24).tone());
        assertEquals(GroundPace.FLAME, GroundPace.hyde(43, state.SPRINT, 24).tone());
        assertEquals(GroundPace.BLOOD, GroundPace.hyde(33.6F, state.CHARGE, 24).tone());
        var lava = dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium.SURFACE;
        assertTrue(GroundPace.krandal(15, lava, false, false, 1).easing());
        assertFalse(GroundPace.krandal(4.6F, lava.LAND, true, false, 1).easing());
        assertEquals(GroundPace.LAVA, GroundPace.krandal(41, lava, false, false, 1).tone());
        assertEquals(GroundPace.DEEP, GroundPace.krandal(60, lava, false, false, 1).tone());
        assertEquals(GroundPace.BLOOD, GroundPace.krandal(57, lava, false, true, 1).tone());
    }
    /** On land they stand on the line, in lava and in the air they do not, and the change from one to the other is no jump. */
    @Test void theMarkGoesOverFromLandToAir() {
        var lava = dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium.SURFACE;
        assertTrue(GroundPace.krandal(4, lava.LAND, true, false, 1).stands());
        assertFalse(GroundPace.krandal(15, lava, false, false, 1).stands());
        assertFalse(GroundPace.krandal(4, lava.LAND, true, true, 1).stands());
        var run = GroundPace.wyvern(GroundPace.Beast.SOLSTICE, SOLSTICE, 14, false, false);
        assertTrue(run.stands() && !run.easing() && GroundPace.wyvern(GroundPace.Beast.SOLSTICE, SOLSTICE, 3, false, false).easing() && !GroundPace.wyvern(GroundPace.Beast.SOLSTICE, SOLSTICE, 3, false, true).easing());
        assertEquals(GroundPace.BLOOD, GroundPace.wyvern(GroundPace.Beast.SOLSTICE, SOLSTICE, 14.6F, true, false).tone());
        // each wyvern goes in its own sheet, a clip to a row
        for (var kind : dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.values()) {
            var pace = GroundPace.wyvern(GroundPace.Beast.of(kind), kind.flight, 14, false, false);
            assertEquals(kind.name(), pace.beast().name());
            assertTrue(pace.beat() > 0 && pace.row() < pace.beast().rows());
        }
        var gauge = new SpeedGauge.State();
        for (int i = 0; i < 100; i++) { gauge.tell(run); gauge.update(true, 10, 1); }
        assertEquals(GroundPace.LOW, gauge.low);
        for (boolean up : new boolean[]{true, false}) {
            float at = gauge.middle(), low = gauge.low;
            for (int i = 0; i < 200; i++) {
                if (up) gauge.tell(14, SOLSTICE, false);
                else gauge.tell(run);
                gauge.update(true, 10, 1);
                assertTrue(Math.abs(gauge.middle() - at) < 1 && Math.abs(gauge.low - low) < .6F, up + " " + i);
                at = gauge.middle();
                low = gauge.low;
            }
            assertEquals(up ? SpeedGauge.at(14, SOLSTICE, 0) : run.at(14, 0), at, .01F);
            assertEquals(up ? 0 : GroundPace.LOW, low, .01F);
        }
    }
    /** Out while it goes and a little after it stops; one that stands never brings it out. */
    @Test void theGroundsSlipComesOutToRun() {
        var gauge = new SpeedGauge.State();
        var idle = GroundPace.hyde(0, dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.IDLE, 24);
        var run = GroundPace.hyde(15, dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.RUN, 24);
        for (int i = 0; i < 100; i++) { gauge.tell(idle); gauge.update(true, 10, 1); }
        assertEquals(0, gauge.out);
        for (int i = 0; i < 100; i++) { gauge.tell(run); gauge.update(true, 10, 1); }
        assertEquals(1, gauge.out);
        assertEquals(15, gauge.read);
        assertTrue(gauge.run > 50 && gauge.step >= 0 && gauge.step < 1);
        for (int i = 0; i < 150; i++) { gauge.tell(idle); gauge.update(true, 10, 1); }
        assertEquals(1, gauge.out);
        for (int i = 0; i < 100; i++) { gauge.tell(idle); gauge.update(true, 10, 1); }
        assertEquals(0, gauge.out);
        // got off, it goes in at once
        for (int i = 0; i < 100; i++) { gauge.tell(run); gauge.update(true, 10, 1); }
        for (int i = 0; i < 40; i++) { gauge.tell(run); gauge.update(false, 10, 1); }
        assertEquals(0, gauge.out);
    }
    /** The line gives way to the third digit of the kilometres smoothly, and has done so by the time it is there. */
    @Test void theLineMakesRoomForAHundred() {
        for (float gains : new float[]{.035F, .1F, .19F}) theLineMakesRoomForAHundred(gains); // gently, and as hard as its wings will
    }
    private static void theLineMakesRoomForAHundred(float gains) {
        var gauge = new SpeedGauge.State();
        float speed = 12, last = 0;
        for (int i = 0; i < 600; i++) {
            speed = Math.min(31, speed + gains);
            gauge.tell(speed, SOLSTICE, false);
            gauge.update(true, 10, 1);
            float push = gauge.push();
            assertTrue(push >= last && push - last < .5F, last + " to " + push);
            if (gauge.hourly < 95 && gains < .05F) assertEquals(0, push);
            if (gauge.hourly >= 100) assertTrue(push > SpeedGauge.DIGIT * .85F, gauge.hourly + " " + push);
            last = push;
        }
        assertEquals(SpeedGauge.DIGIT, last);
        for (int i = 0; i < 60; i++) {
            gauge.tell(18, SOLSTICE, true);
            gauge.update(true, 10, 1);
        }
        assertEquals(0, gauge.push());
    }
    /** So it does for the metres, and only the line: what is written after them stays where it is. */
    @Test void theLineMakesRoomForAHundredMetresToo() {
        for (float gains : new float[]{.05F, .2F, .4F}) {
            var gauge = new SpeedGauge.State();
            float speed = 60, last = SpeedGauge.DIGIT;
            for (int i = 0; i < 1400; i++) {
                speed = Math.min(130, speed + gains);
                gauge.tell(speed, SOLSTICE, false);
                gauge.update(true, 10, 1);
                float push = gauge.push();
                assertEquals(SpeedGauge.DIGIT, gauge.aside());
                assertTrue(push >= last && push - last < .5F, last + " to " + push);
                if (gauge.read < 90) assertEquals(SpeedGauge.DIGIT, push);
                if (gauge.read >= 100) assertTrue(push > SpeedGauge.DIGIT * 1.85F, gauge.read + " " + push);
                last = push;
            }
            assertEquals(2 * SpeedGauge.DIGIT, last);
            for (int i = 0; i < 100; i++) {
                gauge.tell(70, SOLSTICE, false);
                gauge.update(true, 10, 1);
            }
            assertEquals(SpeedGauge.DIGIT, gauge.push());
        }
    }
    private static float run(float speed, float strength) {
        var gauge = new SpeedGauge.State();
        gauge.tell(speed, SOLSTICE, false);
        gauge.update(true, 16, strength);
        return gauge.blown;
    }
    private static void fly(MountMotion m, long now, boolean riding, float speed) {
        m.gauge.tell(speed, SOLSTICE, false);
        m.update(now, now < 10 ? 0 : 1, riding, 0, 100, 100, 80, 100, false, -1, -1);
    }
    @Test void itsEmblemIsHatchedWhileItIsUnseen() {
        var m = new MountMotion();
        m.veil(1000, false, 1);
        assertEquals(0, m.veil());
        float before = 0;
        for (long now = 1010; now <= 1300; now += 10) {
            m.veil(now, true, 1);
            assertTrue(m.veil() > before && m.veil() - before < .06);
            before = m.veil();
        }
        assertEquals(1, before, .001);
        m.veil(1450, false, 1);
        assertEquals(.5, m.veil(), .01);
        m.veil(1460, true, 0);
        assertEquals(1, m.veil(), "without motion it is there at once");
        var mounted = new MountMotion();
        mounted.veil(5000, true, 1);
        assertEquals(1, mounted.veil());
    }
    @Test void aRibbonTellsThatItIsReadyAgainAndLeaves() {
        var m = new MountMotion();
        long now = 0;
        for (int i = 0; i < 200; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1);
        assertTrue(m.ribbons.isEmpty());
        for (int i = 0; i < 240; i++) {
            m.again = i < 40 ? .99f : 1;
            m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1);
            if (i == 40) assertEquals(1, m.rested.flash, .001, "lit once it is out");
            if (i == 40) assertEquals(1, m.rested.alpha);
        }
        assertEquals(java.util.List.of(m.rested), m.ribbons);
        m.again = -1;
        for (int i = 0; i < 60; i++) m.update(now += 10, 1, true, 0, 100, 100, 80, 100, false, -1, -1);
        assertTrue(m.ribbons.isEmpty());
    }
}
