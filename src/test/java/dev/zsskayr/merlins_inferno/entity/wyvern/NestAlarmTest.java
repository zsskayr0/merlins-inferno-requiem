package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestAlarm.Stage;
import org.junit.jupiter.api.Test;

class NestAlarmTest {
    private static void run(NestAlarm one, double seconds, double edge, double bed, boolean seen, double patience) {
        for (double t = 0; t < seconds; t += .5) one.tick(.5, edge, bed, seen, patience);
    }
    @Test void theyWatchThenWarnThenAttack() {
        var one = new NestAlarm();
        run(one, 5, 60, 120, true, 4);
        assertEquals(Stage.CALM, one.stage(), "far off nobody minds");
        run(one, 30, 20, 80, true, 4);
        assertEquals(Stage.WATCHED, one.stage());
        run(one, 60, -20, 30, true, 4);
        assertEquals(Stage.WARNED, one.stage(), "off the bed it is left at a warning");
        run(one, 3, -30, 10, true, 4);
        assertEquals(Stage.WARNED, one.stage());
        run(one, 2, -30, 10, true, 4);
        assertEquals(Stage.FOE, one.stage());
        run(one, 10, 40, 100, true, 4);
        assertEquals(Stage.FOE, one.stage(), "they come after");
        run(one, 1, 50, 100, true, 4);
        assertEquals(Stage.CALM, one.stage(), "and let them go");
    }
    @Test void anotherWyvernIsShownWhoseLandItIs() {
        var one = new NestAlarm(true);
        run(one, 30, 90, 150, true, 2);
        assertEquals(Stage.CALM, one.stage());
        run(one, 3, 50, 120, true, 2);
        assertEquals(Stage.WATCHED, one.stage(), "met further out than those on foot");
        run(one, 30, -30, 5, true, 2);
        assertEquals(Stage.WARNED, one.stage(), "and never attacked for being there");
        assertFalse(one.settled());
        run(one, 20, -30, 5, true, 2);
        assertTrue(one.settled());
        one.wronged(false);
        assertEquals(Stage.FOE, one.stage(), "but for a blow it is");
        assertFalse(one.settled());
    }
    @Test void whoLeavesIsLeftAlone() {
        var one = new NestAlarm();
        run(one, 2, -20, 30, true, 4);
        run(one, 2, 26, 90, true, 4);
        assertNotEquals(Stage.FOE, one.stage());
        run(one, 1, 40, 100, true, 4);
        assertEquals(Stage.CALM, one.stage());
    }
    @Test void nobodySeesWhoHides() {
        var one = new NestAlarm();
        run(one, 60, -30, 10, false, 2);
        assertEquals(Stage.CALM, one.stage());
        assertTrue(NestAlarm.sees(true, true, false) < 30 && NestAlarm.sees(false, false, false) > 90);
    }
    @Test void aThiefIsHuntedFurther() {
        var one = new NestAlarm();
        one.wronged(true);
        run(one, 60, 120, 200, true, 4);
        assertEquals(Stage.FOE, one.stage());
        run(one, 41, 120, 200, false, 4);
        assertEquals(Stage.CALM, one.stage());
        assertFalse(one.thief());
    }
    @Test void theOthersComeOneByOne() {
        var one = new NestAlarm();
        assertEquals(0, one.wanted(6, true, true));
        one.wronged(false);
        assertEquals(2, one.wanted(6, false, false));
        run(one, 9, -20, 20, true, 4);
        assertEquals(3, one.wanted(6, false, false));
        assertEquals(5, one.wanted(6, true, true));
        run(one, 60, -20, 20, true, 4);
        assertEquals(2, one.wanted(1, true, true));
        assertEquals(5, one.wanted(6, true, true));
        for (Personality p : Personality.values()) assertTrue(NestAlarm.patience(p) >= 2);
    }
}
