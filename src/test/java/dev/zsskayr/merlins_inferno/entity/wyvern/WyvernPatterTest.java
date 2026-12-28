package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WyvernPatterTest {
    /** Footfalls heard in ten seconds of a run, of so many together, each putting a foot down every {@code every} blocks. */
    private static int run(double days, int many, double every, long from) {
        var feet = new WyvernPatter[many];
        double[] gone = new double[many];
        for (int i = 0; i < many; i++) {
            feet[i] = new WyvernPatter();
            gone[i] = i * .3;
        }
        int n = 0;
        for (int tick = 0; tick < 200; tick++) for (int i = 0; i < many; i++) {
            gone[i] += WyvernTuning.RUN * WyvernAge.goes(days) / 20;
            if (gone[i] < every) continue;
            gone[i] -= every;
            if (feet[i].steps(days, from + tick, 0, i)) n++;
        }
        return n;
    }
    @Test void aYoungOneAtARunIsNoRattle() {
        assertTrue(WyvernTuning.RUN * WyvernAge.goes(6) / 1.02 > 6, "it was one");
        for (double days : new double[]{1, 6, 14, 20, 29}) assertTrue(run(days, 1, 1.02, (long) (days * 10_000)) <= 17, days + "");
    }
    @Test void norIsABrood() { assertTrue(run(6, 4, 1.02, 900_000) <= 34); }
    @Test void aGrownOneIsHeardAtEveryStep() {
        var feet = new WyvernPatter();
        for (int tick = 0; tick < 20; tick++) assertTrue(feet.steps(60, tick, 0, 0) && feet.beats(60, tick));
    }
    @Test void itsWingsAreHeardLessOftenThanTheyBeat() {
        var wings = new WyvernPatter();
        int n = 0;
        for (int tick = 0; tick < 200; tick += 11) if (wings.beats(6, tick)) n++;
        assertTrue(n > 5 && n <= 15, n + "");
    }
}
