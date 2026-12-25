package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TemperWingTest {
    private static final int R = TemperPage.R, N = (int) (TemperWing.side(R) * 1.5);

    @Test void aFingerPulledSaysWhereItEnds() {
        for (int i = 0; i < TemperWing.FINGERS; i++) for (int v = 0; v <= 100; v++) {
            double[] tip = TemperWing.tip(i, v, R);
            assertEquals(v, TemperWing.value(i, tip[0], tip[1], R), 1e-6);
        }
        assertEquals(0, TemperWing.value(2, -50, 0, R));
        assertEquals(100, TemperWing.value(2, 500, 0, R));
    }
    @Test void theWholeWingIsInThePicture() {
        for (double dots : new double[]{1, 4 / 3.0, 1.5, 2}) {
            int n = (int) Math.round(TemperWing.side(R) * dots);
            for (int v : new int[]{0, 50, 100}) {
                int[] all = {v, v, v, v, v}, px = TemperWing.paint(R, dots, n, all, all);
                for (int i = 0; i < n; i++) assertEquals(0, px[i] | px[(n - 1) * n + i] | px[i * n] | px[i * n + n - 1], "cut off at " + dots);
                assertTrue(Arrays.stream(px).allMatch(p -> p == 0 || p >>> 24 == 255));
            }
        }
    }
    @Test void onlyWhatChangesIsDrawnElsewhere() {
        int[] a = TemperWing.paint(R, 1.5, N, new int[]{50, 50, 50, 50, 50}, null), b = TemperWing.paint(R, 1.5, N, new int[]{50, 50, 50, 50, 50}, null);
        assertArrayEquals(a, b);
        assertFalse(Arrays.equals(a, TemperWing.paint(R, 1.5, N, new int[]{50, 50, 51, 50, 50}, null)));
    }
    @Test void aScaleSetStaysWhereItIsPut() {
        Individuality one = Individuality.decode("bold;robust,nimble;55,90,50,55,60,5,-10,0,20,0", "solstice");
        Individuality next = TemperPage.with(one, 3, 12);
        assertEquals(one.traits(), next.traits());
        assertArrayEquals(new int[]{60, 80, 50, 12, 60}, TemperPage.now(next.temperament()));
        assertArrayEquals(new int[]{55, 90, 50, 12, 60}, TemperPage.birth(next.temperament()), "the others keep their birth and their life");
        assertEquals(12, next.temperament().settled(600).now(Temperament.Scale.CURIOSITY), .01, "time does not undo it");
        int[] calm = {15, 55, 65, 30, 35};
        for (int i = 0; i < calm.length; i++) next = TemperPage.with(next, i, calm[i]);
        assertSame(Personality.CALM, next.personality(), "the word follows the scales");
        assertEquals(next, Individuality.decode(next.encode(), "solstice"));
        assertEquals(List.of(CreatureTraits.ROBUST, CreatureTraits.NIMBLE), next.traits());
    }
}
