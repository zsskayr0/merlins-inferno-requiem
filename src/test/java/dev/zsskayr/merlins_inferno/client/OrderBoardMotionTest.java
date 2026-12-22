package dev.zsskayr.merlins_inferno.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OrderBoardMotionTest {
    private long now;

    private void run(OrderBoardMotion m, int ms, int hovered, boolean locked, int current) {
        for (int i = 0; i <= ms; i += 8) m.update(now += 8, 1, hovered, locked, current);
    }

    @Test void pageOpensFirstAndClosesLast() {
        var m = new OrderBoardMotion();
        run(m, 180, -1, false, 0);
        assertTrue(m.page() > m.beast() && m.beast() > 0);
        assertTrue(m.dropped(true) > 0 && m.dropped(false) == 0);
        run(m, 400, -1, false, 0);
        assertEquals(1, m.dropped(false));
        m.close();
        run(m, 60, -1, false, 0);
        assertTrue(m.dropped(false) < 1 && m.page() == 1);
        assertFalse(m.finished());
        run(m, 260, -1, false, 0);
        assertTrue(m.finished());
    }

    @Test void onlyTheChosenRisesAndTakesColour() {
        var m = new OrderBoardMotion();
        run(m, 500, -1, false, 0);
        assertEquals(1, m.heat(0));
        assertEquals(0, m.lift(0));
        assertEquals(0, m.heat(1));
        float most = 0;
        for (int i = 0; i < 80; i++) {
            float before = m.lift(1);
            run(m, 0, 1, false, 0);
            assertTrue(Math.abs(m.lift(1) - before) < .16, "no jump");
            most = Math.max(most, m.lift(1));
        }
        assertTrue(most > 1.02 && most < 1.15, "" + most);
        assertEquals(1, m.lift(1), .01);
        assertEquals(1, m.heat(1));
        assertEquals(1, m.name(1), .01);
        // Off again: down, grey and unnamed, while the order in force keeps its colour.
        run(m, 700, -1, false, 0);
        assertEquals(0, m.lift(1), .01);
        assertEquals(0, m.heat(1));
        assertEquals(0, m.name(1));
        assertEquals(1, m.heat(0));
    }

    @Test void lockedOrderOnlyStirs() {
        var m = new OrderBoardMotion();
        run(m, 1200, 1, true, 0);
        assertEquals(.35, m.lift(1), .01);
        assertEquals(0, m.heat(1));
        assertEquals(1, m.name(1), .01);
    }

    @Test void steadyAtAnyFrameRateAndImmediateWithoutMotion() {
        for (int frame : new int[]{4, 16, 33, 100}) {
            var m = new OrderBoardMotion();
            for (int t = 0; t <= 2000; t += frame) m.update(t, 1, 2, false, -1);
            assertEquals(1, m.lift(2), .02, frame + " ms");
        }
        var m = new OrderBoardMotion();
        m.update(0, 0, 3, false, 0);
        assertEquals(1, m.lift(3));
        assertEquals(1, m.dropped(false));
        m.close();
        m.update(1, 0, -1, false, 0);
        assertTrue(m.finished());
    }
}
