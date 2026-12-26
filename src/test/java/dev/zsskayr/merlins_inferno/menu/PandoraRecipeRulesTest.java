package dev.zsskayr.merlins_inferno.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Ingredient;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Recipe;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Which Mundane Soul each ritual takes: the Wild one opens the Circle and the Evergarden, Spring only makes wings. */
class PandoraRecipeRulesTest {
    private static final Ingredient[] NOTHING = {Ingredient.EMPTY, Ingredient.EMPTY, Ingredient.EMPTY};

    private static Recipe match(int circle, Ingredient middle, int count, Ingredient... round) {
        return PandoraRecipeRules.match(circle, middle, round, new int[] {count, count, count});
    }

    @Test void theWildSoulOpensTheCircle() {
        assertEquals(Recipe.AWAKENING, match(1, Ingredient.STAR, 1, Ingredient.FLAME, Ingredient.WILD, Ingredient.BOOK));
        assertEquals(Recipe.NONE, match(1, Ingredient.STAR, 1, Ingredient.FLAME, Ingredient.EVE, Ingredient.BOOK));
    }

    @Test void theWildSoulForgesTheEvergardenKey() {
        Ingredient[] round = {Ingredient.MUNDANE, Ingredient.WILD, Ingredient.ELDREN_SCRAP};
        assertEquals(Recipe.FOREST, PandoraRecipeRules.match(2, Ingredient.STAR, round, new int[] {16, 1, 16})); // one Soul is enough
        assertEquals(Recipe.NONE, match(2, Ingredient.STAR, 16, Ingredient.MUNDANE, Ingredient.EVE, Ingredient.ELDREN_SCRAP));
    }

    @Test void theWingsKeepTheSoulOfSpring() {
        assertEquals(Recipe.TATTERED_WINGS, match(2, Ingredient.HEART, 16, Ingredient.EVE, Ingredient.FAE, Ingredient.PARAGON));
        assertEquals(Recipe.NONE, match(2, Ingredient.HEART, 16, Ingredient.WILD, Ingredient.FAE, Ingredient.PARAGON));
    }

    @Test void theFirstCircleHasOneRiteOnly() {
        assertEquals(List.of(Recipe.AWAKENING), PandoraRecipeRules.possible(1, Ingredient.EMPTY, NOTHING));
        assertEquals(List.of(Ingredient.WILD, Ingredient.FLAME), PandoraRecipeRules.missing(Recipe.AWAKENING, new Ingredient[] {Ingredient.EMPTY, Ingredient.BOOK, Ingredient.EMPTY}));
    }

    @Test void whatLiesThereNarrowsItDown() {
        assertEquals(5, PandoraRecipeRules.possible(2, Ingredient.EMPTY, NOTHING).size());
        assertEquals(List.of(Recipe.FOREST, Recipe.OBLIVION), PandoraRecipeRules.possible(2, Ingredient.STAR, NOTHING));
        assertEquals(List.of(Recipe.OBLIVION), PandoraRecipeRules.possible(2, Ingredient.EMPTY, new Ingredient[] {Ingredient.EMPTY, Ingredient.EMPTY, Ingredient.INFERNAL}));
        assertEquals(List.of(), PandoraRecipeRules.possible(2, Ingredient.EMPTY, new Ingredient[] {Ingredient.INFERNAL, Ingredient.INFERNAL, Ingredient.EMPTY}));
        assertEquals(List.of(), PandoraRecipeRules.possible(2, Ingredient.OTHER, NOTHING));
    }

    @Test void onlyWhatThisCircleUsesIsWanted() {
        assertTrue(PandoraRecipeRules.wanted(1, Ingredient.WILD) && !PandoraRecipeRules.wanted(1, Ingredient.INFERNAL));
        assertTrue(PandoraRecipeRules.wanted(2, Ingredient.INFERNAL) && !PandoraRecipeRules.wanted(2, Ingredient.DRACONIC));
        assertFalse(PandoraRecipeRules.wanted(3, Ingredient.EMPTY) || PandoraRecipeRules.wanted(3, Ingredient.OTHER));
    }
}
