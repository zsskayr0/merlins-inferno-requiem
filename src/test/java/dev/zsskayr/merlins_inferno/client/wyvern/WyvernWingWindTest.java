package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBody;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WyvernWingWindTest {
    /** Speed alone draws nothing off its wings; a hard turn, a dive pulled out of and a boost do. */
    @Test
    void onlyWhatPressesTheWingsShows() {
        for (double speed = 0; speed < 120; speed += 5) assertEquals(0, WyvernAnimator.strain(1, speed, false), "level at " + speed);
        assertEquals(0, WyvernAnimator.strain(2.4, 80, false), "a wide turn");
        assertTrue(WyvernAnimator.strain(4.4, 60, false) > .95, "a hard turn");
        assertTrue(WyvernAnimator.strain(1, 60, true) > .95, "a boost");
        assertEquals(0, WyvernAnimator.strain(6, 5, true), "hanging in the air");
    }
    /** Each stroke counts once, also where a tick carries it past the end of one. */
    @Test
    void aStrokeIsToldOnce() {
        for (double by : new double[]{.02, .07, .13, .31}) {
            int told = 0, strokes = 40;
            double was = .9;
            for (double all = .9; all < .9 + strokes; all += by) {
                double now = all % 1;
                if (WyvernAnimator.crossed(was, now, .275)) told++;
                was = now;
            }
            assertEquals(strokes, told, 1, "by " + by);
        }
        assertFalse(WyvernAnimator.crossed(.5, .5, .275));
    }
    /** What the trail comes off is the very end of the wing. */
    @ParameterizedTest @EnumSource(WyvernSpecies.class)
    void theTipIsTheWingsEnd(WyvernSpecies kind) throws Exception {
        WyvernModel m;
        try (var in = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/assets/merlins_inferno/wyvern/" + kind.id() + "_male.json")), StandardCharsets.UTF_8)) {
            m = new WyvernModel(in);
        }
        double[][] M = m.place(m.pose(new FlightBody().pose()));
        double most = 0;
        for (int q = 0; q < m.owner.length; q++) for (int p = q * 12; p < q * 12 + 12; p += 3) most = Math.max(most, WyvernModel.at(M[m.owner[q]], m.points[p], m.points[p + 1], m.points[p + 2])[0]);
        int bone = m.bone((kind == WyvernSpecies.BOREAL ? "top_finger_1b_" : "finger_1b_") + "R"), p = m.farthest(bone);
        assertEquals(most, WyvernModel.at(M[bone], m.points[p], m.points[p + 1], m.points[p + 2])[0], 7);
    }
}
