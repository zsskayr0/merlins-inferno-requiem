package dev.zsskayr.merlins_inferno.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CompassMotionTest {
    @Test void centerLeadsAndOutlastsCommands() {
        var m = new CompassMotion(0);
        m.update(40, -1, 0);
        assertTrue(m.portrait() > 0 && m.expansion() > 0);
        assertEquals(0, m.labels());
        m.update(180, -1, 0);
        assertEquals(1, m.labels());
        assertEquals(1, m.expansion());
        m.close(180);
        m.update(260, -1, 0);
        assertEquals(0, m.labels());
        assertTrue(m.portrait() > m.expansion());
        m.update(320, -1, 0);
        assertTrue(m.finished(320));
        assertEquals(0, m.portrait());
    }

    @Test void shortTurnAcrossNorthAndReversalDoNotJump() {
        var m = new CompassMotion(0);
        m.update(200, 3, 0xff0000ff);
        m.update(220, 0, 0xff00ff00);
        m.update(292, 0, 0xff00ff00);
        assertEquals(3.5F, m.turns(), .01F);
        float angle = m.turns();
        int tint = m.tint();
        m.update(292, 3, 0xff0000ff);
        assertEquals(angle, m.turns());
        assertEquals(tint, m.tint());
        m.update(450, 3, 0xff0000ff);
        assertEquals(1, m.emphasis(3));
        m.update(530, -1, 0);
        assertEquals(0, m.hover());
    }
}
