package dev.zsskayr.merlins_inferno.client.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BurningSheetTest {
    @Test void theFireWritesAllOfASheet() {
        for (int[] size : new int[][]{{352, 320}, {190, 143}}) {
            BurningSheet sheet = new BurningSheet(size[0], size[1], 3);
            assertEquals(0, sheet.written(0));
            assertEquals(1, sheet.written(1));
            float last = 0;
            for (float share = .1F; share < 1; share += .1F) {
                assertTrue(sheet.written(share) >= last);
                last = sheet.written(share);
            }
            assertTrue(sheet.written(.5F) > .1F && sheet.written(.5F) < .9F);
        }
    }

    @Test void itsShadeComesAndGoesWithItsEdge() {
        BurningSheet sheet = new BurningSheet(190, 143, 7);
        assertTrue(BurningSheet.SHADE * 2 >= Math.max(Basalt.SHADE_X, Basalt.SHADE_Y));
        for (int past = 0; past < BurningSheet.SHADE; past++) {
            assertEquals(sheet.comes(94, 30), sheet.comes(95 + past, 30));
            assertEquals(sheet.comes(40, 71), sheet.comes(40, 72 + past));
        }
    }

    @Test void aSheetIsDyedToAnySize() {
        for (int[][] from : new int[][][]{null, pale()}) {
            int[][] p = Basalt.dye(from, 190, 143);
            assertEquals(143, p.length);
            assertEquals(190, p[0].length);
            assertEquals(Basalt.EDGE, p[70][0]);
            assertEquals(Basalt.ORNAMENT, p[70][8]);
            assertEquals(Basalt.ORNAMENT, p[70][181]);
            assertEquals(Basalt.SHEET, p[70][95]);
        }
    }
    private static int[][] pale() {
        int[][] p = new int[320][164];
        for (int y = 0; y < 320; y++) for (int x = 0; x < 164; x++) p[y][x] = x == 8 || x == 155 ? Paper.LINE : Paper.SHEET;
        return p;
    }
}
