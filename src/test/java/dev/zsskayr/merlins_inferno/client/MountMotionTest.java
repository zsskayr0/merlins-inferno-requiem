package dev.zsskayr.merlins_inferno.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MountMotionTest {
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
}
