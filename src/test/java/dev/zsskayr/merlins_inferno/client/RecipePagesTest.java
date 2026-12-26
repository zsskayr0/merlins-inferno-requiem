package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.menu.PandoraLayout;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Recipe;
import org.junit.jupiter.api.Test;

/** What the recipe viewers show of the Box and the forge. */
class RecipePagesTest {
    @Test void aHotterMetalStandsFurtherRight() {
        int gold = ForgePanel.at(1337.33, 12, 148), blood = ForgePanel.at(1523.15, 12, 148), ebony = ForgePanel.at(2573.15, 12, 148);
        assertTrue(12 < gold && gold < blood && blood < ebony && ebony < 148);
        assertEquals(12, ForgePanel.at(300, 12, 148));
        assertEquals(148, ForgePanel.at(9000, 12, 148));
    }
    @Test void aTimeHasItsUnitAndNoIdleZero() {
        assertEquals("10 s", ForgePanel.seconds(200));
        assertEquals("2.5 s", ForgePanel.seconds(50));
    }
    /** The offerings touch neither one another, the middle nor the edge, and the result is clear of the circle. */
    @Test void nothingOnTheCircleOverlaps() {
        for (int i = 0; i < 3; i++) {
            assertTrue(Math.hypot(PandoraLayout.x(i) - PandoraLayout.CENTER_X, PandoraLayout.y(i) - PandoraLayout.CENTER_Y) > 11 + 15);
            for (int j = 0; j < i; j++) assertTrue(Math.hypot(PandoraLayout.x(i) - PandoraLayout.x(j), PandoraLayout.y(i) - PandoraLayout.y(j)) > 2 * 11 + 16);
        }
        assertTrue(PandoraLayout.CENTER_X + 46 < 109 && PandoraLayout.RESULT_X - 14 > 119 && PandoraLayout.RESULT_X + 14 < PandoraLayout.WIDTH - 8);
    }
    /** EMI's window is 176 wide and keeps 16 of it. */
    @Test void theyFitEmisOwnWindow() {
        for (int w : new int[]{PandoraLayout.WIDTH, HellForgeRecipeText.WIDTH, MaterialsTableText.WIDTH, MagmaticMeltingText.WIDTH}) assertTrue(w <= 160);
    }
    @Test void aRiteTellsTheCircleItNeeds() {
        assertEquals(2, PandoraRecipeRules.circle(Recipe.FOREST));
        assertEquals(3, PandoraRecipeRules.circle(Recipe.ELYSIUM));
        for (Recipe rite : Recipe.values()) if (rite != Recipe.NONE && rite != Recipe.AWAKENING) assertTrue(PandoraRecipeRules.circle(rite) == 2 || PandoraRecipeRules.circle(rite) == 3);
    }
}
