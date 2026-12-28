package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CharmHudTest {
    private static void pass(CharmHud.Reading one, Object item, float fill, float danger, boolean busy, float ms) {
        for (float t = 0; t < ms; t += 10) one.update(item, fill, danger, busy, 10, 1);
    }

    @Test void itIsThereOnlyWhileThereIsSomethingToTell() {
        var one = new CharmHud.Reading(false);
        pass(one, "flask", 1, 0, false, 500);
        assertEquals(1, one.alpha, "taken up");
        pass(one, "flask", 1, 0, false, 3000);
        assertEquals(0, one.alpha, "full and still");
        pass(one, "flask", .8F, 0, false, 300);
        assertEquals(1, one.alpha, "spent");
        assertEquals(.8F, one.fill, .02F);
        pass(one, "flask", .8F, 0, true, 3000);
        assertEquals(1, one.alpha, "in use");
        pass(one, null, 0, 0, false, 400);
        assertEquals(0, one.alpha, "put away");
    }
    @Test void itStaysWhileItIsAboutToHarm() {
        var one = new CharmHud.Reading(false);
        pass(one, "flask", .5F, 1, false, 5000);
        assertEquals(1, one.alpha);
        pass(one, "flask", .5F, .3F, false, 3000);
        assertEquals(0, one.alpha);
    }
    @Test void whatIsWornAllDayFillsUnseen() {
        var one = new CharmHud.Reading(true);
        pass(one, "mantle", .9F, 0, false, 3000);
        assertEquals(0, one.alpha);
        pass(one, "mantle", .55F, 0, false, 300);
        assertEquals(1, one.alpha, "spent");
        for (float fill = .55F; fill < .99F; fill += .001F) one.update("mantle", fill, 0, false, 10, 1);
        assertEquals(0, one.alpha, "filling");
        pass(one, "mantle", 1, 0, false, 300);
        assertEquals(1, one.alpha, "full");
        pass(one, "mantle", 1, 0, false, 3000);
        assertEquals(0, one.alpha);
    }
    @Test void anotherThingIsReadAtOnce() {
        var one = new CharmHud.Reading(false);
        pass(one, "flask", .1F, 0, false, 500);
        one.update("orb", .9F, 0, false, 10, 1);
        assertEquals(.9F, one.fill, 1e-5F);
    }
    @Test void thePillsFillFromTheLowest() {
        float all = 0;
        for (int i = 0; i < CharmHud.PILLS; i++) all += CharmHud.Reading.lit(.73F, i);
        assertEquals(7.3F, all, 1e-4F);
        assertTrue(CharmHud.Reading.lit(.73F, 6) == 1 && CharmHud.Reading.lit(.73F, 8) == 0);
    }
}
