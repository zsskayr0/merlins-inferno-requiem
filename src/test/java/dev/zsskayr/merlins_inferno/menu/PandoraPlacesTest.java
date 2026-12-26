package dev.zsskayr.merlins_inferno.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PandoraPlacesTest {
    @Test void theOfferingsLieRoundTheCatalyst() {
        assertEquals(PandoraPlaces.CENTER_X, PandoraPlaces.x(0));
        assertTrue(PandoraPlaces.y(0) < PandoraPlaces.CENTER_Y && PandoraPlaces.y(1) == PandoraPlaces.y(2));
        for (int i = 0; i < 3; i++) assertEquals(PandoraPlaces.ARM, Math.hypot(PandoraPlaces.x(i) - PandoraPlaces.x(3), PandoraPlaces.y(i) - PandoraPlaces.y(3)), 1);
    }

    @Test void theCircleIsInTheMiddleAndTheInventoryClearOfTheSheet() {
        assertEquals(PandoraPlaces.WIDTH, 2 * PandoraPlaces.CENTER_X);
        assertTrue(PandoraPlaces.BAG_X > PandoraPlaces.CENTER_X + 128 && PandoraPlaces.BAG_X + 194 <= PandoraPlaces.WIDTH);
    }

    @Test void theInventoryFitsOnTheCanvas() {
        assertTrue(PandoraPlaces.BAG_X + PandoraPlaces.SLOTS_X + 9 * 18 < PandoraPlaces.WIDTH);
        assertTrue(PandoraPlaces.BAG_Y + PandoraPlaces.HOTBAR_Y + 18 < PandoraPlaces.HEIGHT);
    }
}
