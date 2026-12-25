package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class WyvernCompassTest {
    @Test void theDiscIsOfTheCoatAndTheNotchIsStraightAhead() {
        int middle = WyvernCloth.COMPASS / 2, blue = 0x3b5a86;
        int[][] here = WyvernCloth.disc(blue, true), away = WyvernCloth.disc(blue, false);
        assertEquals(0xff000000 | blue, here[middle][middle]);
        assertEquals(0xffa32a25, here[middle - 16][middle]);
        assertEquals(0, away[middle - 16][middle]);
        int grey = away[middle][middle];
        assertTrue(Math.abs((grey >> 16 & 255) - (grey & 255)) < 40, Integer.toHexString(grey));
        for (int[][] disc : new int[][][]{here, away}) for (int i = 0; i < WyvernCloth.COMPASS; i++) {
            assertEquals(0, disc[0][i] >>> 24);
            assertEquals(disc[middle + 5][i], disc[middle + 5][WyvernCloth.COMPASS - 1 - i]);
        }
    }
    @Test void theColourIsTheOneThereIsMostOf() {
        int[][] ribbon = new int[42][98];
        for (int[] row : ribbon) java.util.Arrays.fill(row, 0xff112233);
        for (int x = 24; x < 70; x++) ribbon[30][x] = 0xffecddc0;
        assertEquals(0x112233, WyvernCloth.most(ribbon));
    }
    @Test void thePointIsOnTheRimAndPointsRight() {
        int[][] point = WyvernCloth.point();
        int m = WyvernCloth.POINTER / 2, least = 99, most = 0;
        for (int y = 0; y < point.length; y++) for (int x = 0; x < point.length; x++) if (point[y][x] != 0) {
            assertNotEquals(0, point[2 * m - y][x], "as much over the middle as under it");
            least = Math.min(least, x - m);
            most = Math.max(most, x - m);
        }
        assertTrue(least >= 12 && most > 15 && most <= m, least + " to " + most);
        assertNotEquals(0, point[m][m + most]);
        assertEquals(0, point[m + 1][m + most]);
    }
}
