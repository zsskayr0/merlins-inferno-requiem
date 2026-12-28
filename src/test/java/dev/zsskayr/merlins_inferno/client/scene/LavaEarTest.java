package dev.zsskayr.merlins_inferno.client.scene;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.scene.LavaWake.Splash;
import org.junit.jupiter.api.Test;

class LavaEarTest {
    @Test void aFallIsHeardOnceAndItsTailAfterIt() {
        var ear = new LavaWake.Ear();
        assertEquals(Splash.SMALL, ear.hears(0, 9, 1.2)); // out of it, where the leap has a sound of its own
        assertEquals(Splash.BIG, ear.hears(20, -9, 1));
        for (int f = 21; f < 20 + LavaWake.Ear.SMALL_GAP; f++) assertEquals(Splash.NONE, ear.hears(f, -9, .6));
        assertEquals(Splash.SMALL, ear.hears(20 + LavaWake.Ear.SMALL_GAP, -9, .6));
    }
    @Test void neverMoreThanTwoASecond() {
        var ear = new LavaWake.Ear();
        int heard = 0;
        for (int f = 0; f < 200; f++) for (int c = 0; c < 7; c++) if (ear.hears(f, c % 2 == 0 ? 8 : -8, c == 2 ? 1.2 : .6) != Splash.NONE) heard++;
        assertTrue(heard <= 20, "heard " + heard + " in ten seconds");
    }
    @Test void aYoungOneIsSmallAndASlowSwimmerIsNotHeard() {
        var ear = new LavaWake.Ear();
        assertEquals(Splash.NONE, ear.hears(0, 1.5, 1.2));
        assertEquals(Splash.SMALL, ear.hears(1, -9, .2));
    }
}
