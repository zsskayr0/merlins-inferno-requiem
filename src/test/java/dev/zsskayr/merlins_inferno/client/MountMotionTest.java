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
            m.update(1300, 1, false, 0, 0, 0, 0, 0, false, -1, -1);
            assertEquals(0, m.alpha);
            assertEquals(0, m.jump.alpha);
        }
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
