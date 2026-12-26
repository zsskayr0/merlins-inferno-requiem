package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.menu.ForgePlaces;
import net.minecraft.client.renderer.Rect2i;
import org.junit.jupiter.api.Test;

class ForgeRoomTest {
    /** Common windows of 16:9: 1080p at a GUI scale of 3 and 4, 1440p at 3, 768p at 2 and 900p at 2. */
    private static final int[][] WIDE = {{640, 360}, {480, 270}, {853, 480}, {683, 384}, {800, 450}};

    @Test void aWindowOf16By9AlwaysHasRoomForAList() {
        for (int[] size : WIDE) {
            ForgeRoom room = ForgeRoom.of(size[0], size[1]);
            Rect2i taken = room.taken(room.narrow());
            int wide = size[0] - taken.getX() - taken.getWidth(), tall = room.narrow() ? room.listFoot() : size[1];
            // EMI's margins at both sides, and its line of pages
            int columns = (wide - 4) / 18, rows = (tall - 22) / 18;
            System.out.println(size[0] + "x" + size[1] + ": fit " + room.fit() + ", narrow " + room.narrow() + ", " + columns + " x " + rows);
            assertTrue(columns >= 5 && columns * rows >= 40, columns + " x " + rows);
        }
    }

    @Test void at1080pWithAScaleOfThreeNothingShrinks() {
        ForgeRoom room = ForgeRoom.of(640, 360);
        assertEquals(1, room.fit());
        assertTrue(room.narrow());
        assertTrue(room.x(ForgePlaces.X - 84) >= 0 && room.x(ForgePlaces.SIDE_X + ForgePlaces.SIDE_W) <= 640);
    }

    @Test void anUltrawideKeepsTheForge() {
        assertFalse(ForgeRoom.of(853, 360).narrow());
        assertFalse(ForgeRoom.of(860, 360).narrow());
        assertFalse(ForgeRoom.of(960, 540).narrow());
    }

    @Test void whatLiesUnderTheListIsWholeAndAlwaysInTheLowerHalf() {
        for (int[] size : WIDE) {
            ForgeRoom room = ForgeRoom.of(size[0], size[1]);
            int foot = size[1];
            for (Rect2i piece : room.under()) {
                assertEquals(foot, piece.getY() + piece.getHeight());
                assertTrue(piece.getY() + piece.getHeight() / 2 > foot * 3 / 4);
                assertEquals(size[0], piece.getX() + piece.getWidth());
                foot = piece.getY();
            }
            assertEquals(room.listFoot(), foot);
            assertTrue(foot <= room.y(ForgePlaces.BAG_Y));
        }
    }
}
