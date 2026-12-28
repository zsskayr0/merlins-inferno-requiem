package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class TemperChartTest {
    private static final TemperChart[] ALL = {TemperChart.of("solstice"), TemperChart.of("hyde"), TemperChart.of("krandal"), TemperChart.of("courser")};

    @Test void everySpeciesHasItsOwn() {
        assertEquals("", ALL[0].marks());
        assertEquals("hyde/", ALL[1].marks());
        assertEquals("krandal/", ALL[2].marks());
        assertEquals("courser/", ALL[3].marks());
    }
    @Test void onePulledSaysWhereItEnds() {
        for (TemperChart chart : ALL) for (int i = 0; i < 5; i++) {
            for (int v = 0; v <= 100; v++) {
                double[] tip = chart.tip(i, v);
                assertEquals(v, chart.value(i, tip[0], tip[1]), 1e-6, chart.marks() + i);
            }
            double[] none = chart.tip(i, 0), most = chart.tip(i, 100);
            assertEquals(0, chart.value(i, 2 * none[0] - most[0], 2 * none[1] - most[1]), chart.marks() + i);
            assertEquals(100, chart.value(i, 2 * most[0] - none[0], 2 * most[1] - none[1]), chart.marks() + i);
        }
    }
    @Test void nothingIsCutOff() {
        for (TemperChart chart : ALL) for (double dots : new double[]{1, 4 / 3.0, 1.5, 2}) for (int v : new int[]{0, 50, 100}) {
            int n = (int) Math.round(chart.side() * dots);
            int[] all = {v, v, v, v, v}, px = chart.paint(dots, n, all, all);
            for (int i = 0; i < n; i++) assertEquals(0, px[i] | px[(n - 1) * n + i] | px[i * n] | px[i * n + n - 1], chart.marks() + " cut off at " + dots);
            assertTrue(Arrays.stream(px).allMatch(p -> p == 0 || p >>> 24 == 255));
            assertTrue(Arrays.stream(px).anyMatch(p -> p != 0));
        }
    }
    @Test void theMarksStandClearOfTheLinesBelowAndOfTheSheetsEdge() {
        for (TemperChart chart : ALL) for (int i = 0; i < 5; i++) {
            int[] at = chart.mark(i);
            assertTrue(at[0] >= 13 && at[0] <= 151 && at[1] + 9 <= TemperPage.LINES, chart.marks() + i);
        }
    }
    @Test void everyScaleShows() {
        for (TemperChart chart : ALL) for (int i = 0; i < 5; i++) {
            int n = (int) Math.round(chart.side() * 1.5);
            int[] now = {50, 50, 50, 50, 50}, other = now.clone();
            other[i] = 60;
            assertFalse(Arrays.equals(chart.paint(1.5, n, now, null), chart.paint(1.5, n, other, null)), chart.marks() + i);
            assertFalse(Arrays.equals(chart.paint(1.5, n, now, null), chart.paint(1.5, n, now, other)), chart.marks() + i);
        }
    }
}
