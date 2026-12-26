package dev.zsskayr.merlins_inferno.menu;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ForgePlacesTest {
    @Test void noTwoSlotsLieOnEachOther() {
        for (int channels = 1; channels <= 9; channels++) for (boolean magmatic : new boolean[]{false, true}) {
            List<int[]> all = new ArrayList<>();
            for (int i = 0; i < channels; i++) {
                all.add(new int[]{ForgePlaces.slotX(i, channels), ForgePlaces.IN_Y});
                if (!magmatic) all.add(new int[]{ForgePlaces.slotX(i, channels), ForgePlaces.OUT_Y});
            }
            if (magmatic) all.add(new int[]{ForgePlaces.MELT_X, ForgePlaces.ROW_Y});
            for (int x : new int[]{ForgePlaces.FUEL_SLOT_X, ForgePlaces.DROSS_X, ForgePlaces.SCRAP_X}) all.add(new int[]{x, ForgePlaces.ROW_Y});
            for (int[] a : all) assertTrue(a[0] > ForgePlaces.X + 8 && a[0] + 17 < ForgePlaces.X + ForgePlaces.W - 8 && a[1] + 17 < ForgePlaces.Y + ForgePlaces.H - 8);
            for (int row = 0; row < 4; row++) for (int col = 0; col < 9; col++)
                all.add(new int[]{ForgePlaces.SLOTS_X + 18 * col, row == 3 ? ForgePlaces.HOTBAR_Y : ForgePlaces.SLOTS_Y + 18 * row});
            for (int i = 0; i < all.size(); i++) for (int j = 0; j < i; j++)
                assertTrue(Math.abs(all.get(i)[0] - all.get(j)[0]) >= 18 || Math.abs(all.get(i)[1] - all.get(j)[1]) >= 18);
        }
    }
}
