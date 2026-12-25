package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.CallNotice.Place;
import dev.zsskayr.merlins_inferno.client.CallNotice.State;
import dev.zsskayr.merlins_inferno.network.WyvernComingPayload;
import dev.zsskayr.merlins_inferno.network.WyvernComingPayload.Said;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CallNoticeTest {
    private static final UUID VHAGAR = new UUID(1, 1), EMBER = new UUID(2, 2);

    private static WyvernComingPayload coming(UUID id, String name, float left) { return new WyvernComingPayload(Said.COMING, id, name, "copper", -1, 0, 0, left, 451, 600); }
    private static void run(State s, Place at, int ms) { for (int i = 0; i < ms; i += 10) s.update(at, 8, false, true, -1, 10, 1); }

    @Test void itCountsDownAndFillsUpOnTheWay() {
        var s = new State();
        s.hear(coming(VHAGAR, "Vhagar", 1000));
        run(s, Place.PAPER, 400);
        assertEquals(1, s.out);
        float before = 1000;
        for (int left = 950; left >= 100; left -= 50) {
            s.hear(coming(VHAGAR, "Vhagar", left));
            for (int i = 0; i < 100; i++) {
                s.update(Place.PAPER, 8, false, true, -1, 10, 1);
                assertTrue(s.left <= before + .001 && before - s.left < 3, "it runs, it does not jump");
                before = s.left;
            }
        }
        assertEquals(.9, s.share, .03);
        s.hear(coming(VHAGAR, "Vhagar", 30));
        run(s, Place.PAPER, 1000);
        s.hear(WyvernComingPayload.of(Said.OVER, VHAGAR, "", "", -1));
        assertEquals(1, s.share);
        run(s, Place.PAPER, 1300);
        assertFalse(s.wanted());
        assertEquals(0, s.out);
    }
    @Test void anOwnerWhoGetsAwayDoesNotEmptyItBelowNothing() {
        var s = new State();
        s.hear(coming(VHAGAR, "", 200));
        s.hear(coming(VHAGAR, "", 500));
        run(s, Place.CARD, 3000);
        assertEquals(500, s.left, 1);
        assertTrue(s.share >= 0 && s.share < .01);
    }
    @Test void itChangesPlacesOnlyOnceItIsIn() {
        var s = new State();
        s.hear(coming(VHAGAR, "", 900));
        run(s, Place.PAPER, 400);
        s.update(Place.CARD, 8, false, true, -1, 10, 1);
        assertEquals(Place.PAPER, s.place);
        run(s, Place.CARD, 600);
        assertEquals(Place.CARD, s.place);
        assertEquals(1, s.out);
    }
    @Test void thePackMakesRoomBeforeItComesAndClosesOnceItIsGone() {
        var s = new State();
        s.hear(coming(VHAGAR, "", 900));
        for (int i = 0; i < 50; i++) s.update(Place.CARD, 100, true, false, -1, 10, 1);
        assertEquals(0, s.out, "the page is still on its way in");
        assertEquals(0, s.room);
        for (int i = 0; i < 100; i++) {
            s.update(Place.CARD, 100, true, true, -1, 10, 1);
            assertTrue(s.out == 0 || s.room == 1);
        }
        assertEquals(1, s.out);
        s.hear(WyvernComingPayload.of(Said.OVER, VHAGAR, "", "", -1));
        for (int i = 0; i < 300; i++) {
            s.update(Place.CARD, 100, true, true, -1, 10, 1);
            assertTrue(s.out == 0 || s.room == 1);
        }
        assertEquals(0, s.room);
    }
    @Test void itGlidesToItsPlaceUnderWhatCameOverIt() {
        var s = new State();
        s.hear(coming(VHAGAR, "", 900));
        run(s, Place.CARD, 500);
        assertEquals(8, s.y);
        s.update(Place.CARD, 74, false, true, -1, 10, 1);
        assertTrue(s.y > 8 && s.y < 30);
        for (int i = 0; i < 100; i++) s.update(Place.CARD, 74, false, true, -1, 10, 1);
        assertEquals(74, s.y, .1);
        assertEquals(1, s.out);
    }
    @Test void onceThereItLeavesItsPlaceToTheParty() {
        var s = new State();
        s.hear(coming(VHAGAR, "Vhagar", 40));
        run(s, Place.CARD, 2000);
        s.hear(WyvernComingPayload.of(Said.OVER, VHAGAR, "", "", 7));
        run(s, Place.CARD, 600);
        assertEquals(1, s.out, "long enough to see that it has come");
        run(s, Place.CARD, 1000);
        assertEquals(0, s.out);
        assertFalse(s.wanted());
    }
    @Test void aRefusalIsReadBeforeTheOtherOnItsWayComesBack() {
        var s = new State();
        s.hear(coming(EMBER, "Ember", 2000));
        run(s, Place.PAPER, 400);
        s.hear(WyvernComingPayload.of(Said.ELSEWHERE, VHAGAR, "Vhagar", "gold", -1));
        for (int i = 0; i < 12; i++) {
            s.hear(coming(EMBER, "Ember", 2000));
            run(s, Place.PAPER, 250);
            assertEquals(Said.ELSEWHERE, s.refused);
            assertEquals("gold", s.coat);
        }
        s.hear(coming(EMBER, "Ember", 1900));
        run(s, Place.PAPER, 700);
        assertNull(s.refused);
        assertEquals("Ember", s.name);
        assertEquals("copper", s.coat);
    }
    @Test void aRefusalAloneGoesByItself() {
        var s = new State();
        s.hear(WyvernComingPayload.of(Said.NONE, null, "", "", -1));
        run(s, Place.PAPER, 3000);
        assertEquals(1, s.out);
        run(s, Place.PAPER, 1000);
        assertEquals(0, s.out);
        assertEquals(Said.NONE, s.refused, "its words stay on it until it is gone");
    }
    @Test void withoutWordItIsNotBelievedForEver() {
        var s = new State();
        s.hear(coming(VHAGAR, "", 900));
        run(s, Place.PAPER, 6000);
        assertFalse(s.wanted());
    }
    @Test void withNoMotionItIsThereAtOnce() {
        var s = new State();
        s.hear(coming(VHAGAR, "", 900));
        s.update(Place.PAPER, 8, false, true, -1, 10, 0);
        assertEquals(1, s.out);
    }
    @Test void theMarkPointsToWhereItIs() {
        // facing south (yaw 0): ahead is +z, the right hand is -x; -90 has the mark, drawn to the right, point up
        assertEquals(-90, CallNotice.turn(0, 10, 0), .01);
        assertEquals(0, CallNotice.turn(-10, 0, 0), .01);
        assertEquals(90, CallNotice.turn(0, -10, 0), .01);
        assertEquals(-180, Math.abs(CallNotice.turn(10, 0, 0)) * -1, .01);
        assertEquals(-90, CallNotice.turn(-10, 0, 90), .01);
    }
    private static WyvernComingPayload down(UUID id, float left, float seconds) { return new WyvernComingPayload(Said.DOWN, id, "", "copper", -1, 0, 0, left, seconds, 60); }

    @Test void oneThatFellIsToldUntilItIsUpAndItsSecondsRunOut() {
        var s = new State();
        assertTrue(s.hear(down(VHAGAR, 240, 60)));
        for (int i = 59; i >= 30; i--) {
            assertTrue(s.hear(down(VHAGAR, 240, i)));
            run(s, Place.PAPER, 1000);
        }
        assertTrue(s.down && s.wanted() && s.out == 1);
        assertEquals(30, s.life, .2);
        assertEquals(.5, s.share, .01);
        s.hear(WyvernComingPayload.of(Said.OVER, VHAGAR, "", "", -1));
        run(s, Place.PAPER, 1300);
        assertFalse(s.wanted());
        // called after that, it is on its way as ever
        s.hear(coming(VHAGAR, "", 900));
        assertFalse(s.down);
        assertEquals(451, s.life);
    }
    @Test void nothingElseIsToldWhileOneLiesThereButAnotherWithLessTime() {
        var s = new State();
        s.hear(down(VHAGAR, 240, 40));
        assertFalse(s.hear(coming(EMBER, "Ember", 900)));
        assertFalse(s.hear(down(EMBER, 20, 55)));
        assertEquals(VHAGAR, idOf(s));
        assertTrue(s.hear(down(EMBER, 20, 12)));
        assertFalse(s.hear(down(VHAGAR, 240, 39)));
        assertEquals(12, s.life);
    }
    private static UUID idOf(State s) { return s.hear(WyvernComingPayload.of(Said.OVER, EMBER, "", "", -1)) ? EMBER : VHAGAR; }
    @Test void oneInAnotherDimensionHasNoDistance() {
        var s = new State();
        s.hear(down(VHAGAR, -1, 40));
        run(s, Place.PAPER, 400);
        assertTrue(s.left < 0);
        s.hear(down(VHAGAR, 300, 39));
        run(s, Place.PAPER, 100);
        assertEquals(300, s.left, 5);
        s.hear(down(VHAGAR, -1, 38));
        run(s, Place.PAPER, 100);
        assertTrue(s.left < 0);
    }
}
