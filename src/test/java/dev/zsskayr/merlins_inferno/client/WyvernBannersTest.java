package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The orders' banners to the sides of the wyverns' sheet. */
class WyvernBannersTest {
    @Test void theMouseIsOnTheBannerItSeemsToBeOn() {
        double middle = MountHudLayout.ASIDE_TOP + HydeOrderWheel.BANNER_H / 2.0;
        for (int i = 0; i < 4; i++) {
            assertEquals(i, MountHudLayout.aside(MountHudLayout.ASIDE[i] + 1, middle));
            assertEquals(i, MountHudLayout.aside(MountHudLayout.ASIDE[i] + HydeOrderWheel.BANNER_W - 1, middle));
            assertEquals(-1, MountHudLayout.aside(MountHudLayout.ASIDE[i] + 20, MountHudLayout.ASIDE_TOP - 30));
            assertEquals(-1, MountHudLayout.aside(MountHudLayout.ASIDE[i] + 20, MountHudLayout.ASIDE_TOP + 130));
        }
    }
    /** Nothing of the sheet, 164 wide, gives an order, and all four are on the screen with it. */
    @Test void theyAreClearOfTheSheet() {
        for (int x = -83; x <= 83; x++) for (int y = 0; y < 330; y += 3) assertEquals(-1, MountHudLayout.aside(x, y));
        for (int left : MountHudLayout.ASIDE) assertTrue(Math.abs(left + HydeOrderWheel.BANNER_W / 2.0) + HydeOrderWheel.BANNER_W * .56 < MountHudLayout.ASIDE_WIDE / 2.0);
    }
}
