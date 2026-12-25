package dev.zsskayr.merlins_inferno.menu;

/** Pure recipe rules shared by preview and server execution; offering order never matters. */
public final class PandoraRecipeRules {
    public enum Ingredient { EMPTY, OTHER, BOOK, EVE, FLAME, STAR, FAE, INFERNAL, ANGELIC, MUNDANE, NETHERITE, TATTERED_WINGS,
        ELDREN_SCRAP, DEMONBLOOD_SCRAP, SERAPHIUM_SCRAP, DRACONIC, LUMINITE, HEART, PARAGON, EBONY_SCRAP, WRATH, DAEDRIC, FALLEN_WINGS, CELESTIAL, WILD }
    public enum Recipe { NONE, AWAKENING, FOREST, OBLIVION, SERAPH_WINGS, FALLEN_WINGS, ELYSIUM, TATTERED_WINGS }
    public static final int ESSENCE_COST = 16;
    private PandoraRecipeRules() {}

    /** How many of an offering the recipe consumes (and needs) from its slot; surplus stays in the slot. */
    public static int required(Recipe recipe, Ingredient offering) {
        return switch (recipe) {
            // The keys: 16 of the route's essence and C1 scrap, and its C1 boss Soul.
            case FOREST, OBLIVION, ELYSIUM -> offering == Ingredient.BOOK || offering == Ingredient.WILD || offering == Ingredient.FLAME ? 1 : ESSENCE_COST;
            case TATTERED_WINGS -> offering == Ingredient.EVE ? 1 : ESSENCE_COST;
            case FALLEN_WINGS -> offering == Ingredient.WRATH ? 1 : ESSENCE_COST;
            case SERAPH_WINGS -> offering == Ingredient.FLAME ? 1 : ESSENCE_COST;
            default -> 1;
        };
    }

    public static Recipe match(int circle, Ingredient catalyst, Ingredient[] offerings, int[] counts) {
        boolean opened = circle >= 2;
        if (offerings.length != 3 || counts.length != 3) return Recipe.NONE;
        if (!opened && catalyst == Ingredient.STAR && distinct(Recipe.AWAKENING, offerings, counts, Ingredient.BOOK, Ingredient.WILD, Ingredient.FLAME)) return Recipe.AWAKENING;
        if (opened && catalyst == Ingredient.STAR && distinct(Recipe.FOREST, offerings, counts, Ingredient.MUNDANE, Ingredient.WILD, Ingredient.ELDREN_SCRAP)) return Recipe.FOREST;
        if (opened && catalyst == Ingredient.STAR && distinct(Recipe.OBLIVION, offerings, counts, Ingredient.INFERNAL, Ingredient.BOOK, Ingredient.DEMONBLOOD_SCRAP)) return Recipe.OBLIVION;
        // El'ysium is a Circle 3 road: Draconic Essence in the centre and Luminite instead of the C1 scrap.
        if (circle >= 3 && catalyst == Ingredient.DRACONIC && distinct(Recipe.ELYSIUM, offerings, counts, Ingredient.ANGELIC, Ingredient.FLAME, Ingredient.LUMINITE)) return Recipe.ELYSIUM;
        // The Tattered Wings are born around a Draconic Heart (Circle 2).
        if (opened && catalyst == Ingredient.HEART && distinct(Recipe.TATTERED_WINGS, offerings, counts, Ingredient.EVE, Ingredient.FAE, Ingredient.PARAGON)) return Recipe.TATTERED_WINGS;
        // Tattered Wings take the road of the essence that is not shared with Oblivion: Angelic to the Seraph, Infernal to the Fallen.
        // The Seraph Wings are the Fallen Wings raised (Soul of Vigil and Luminite are placeholders for a C3 Soul and Oryon).
        if (opened && catalyst == Ingredient.FALLEN_WINGS && distinct(Recipe.SERAPH_WINGS, offerings, counts, Ingredient.LUMINITE, Ingredient.CELESTIAL, Ingredient.FLAME)) return Recipe.SERAPH_WINGS;
        if (opened && catalyst == Ingredient.TATTERED_WINGS && distinct(Recipe.FALLEN_WINGS, offerings, counts, Ingredient.EBONY_SCRAP, Ingredient.WRATH, Ingredient.DAEDRIC)) return Recipe.FALLEN_WINGS;
        return Recipe.NONE;
    }

    private static boolean distinct(Recipe recipe, Ingredient[] items, int[] counts, Ingredient a, Ingredient b, Ingredient c) {
        int mask = 0;
        for (int i = 0; i < 3; i++) {
            int bit = items[i] == a ? 1 : items[i] == b ? 2 : items[i] == c ? 4 : 0;
            if (bit == 0 || (mask & bit) != 0 || counts[i] < required(recipe, items[i])) return false;
            mask |= bit;
        }
        return mask == 7;
    }
}
