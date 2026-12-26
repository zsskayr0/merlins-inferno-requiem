package dev.zsskayr.merlins_inferno.menu;

import java.util.ArrayList;
import java.util.List;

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

    /** A rite: the Circles it works in, what lies in the middle and what around it, in the order it is shown. */
    private record Rite(Recipe recipe, int from, int to, Ingredient catalyst, List<Ingredient> offerings) {
        Rite(Recipe recipe, int from, int to, Ingredient catalyst, Ingredient a, Ingredient b, Ingredient c) { this(recipe, from, to, catalyst, List.of(a, b, c)); }
        boolean open(int circle) { return circle >= from && circle <= to; }
    }
    private static final int LAST = Integer.MAX_VALUE;
    private static final List<Rite> RITES = List.of(
            new Rite(Recipe.AWAKENING, 0, 1, Ingredient.STAR, Ingredient.WILD, Ingredient.BOOK, Ingredient.FLAME),
            new Rite(Recipe.FOREST, 2, LAST, Ingredient.STAR, Ingredient.MUNDANE, Ingredient.WILD, Ingredient.ELDREN_SCRAP),
            new Rite(Recipe.OBLIVION, 2, LAST, Ingredient.STAR, Ingredient.INFERNAL, Ingredient.BOOK, Ingredient.DEMONBLOOD_SCRAP),
            // El'ysium is a Circle 3 road: Draconic Essence in the centre and Luminite instead of the C1 scrap.
            new Rite(Recipe.ELYSIUM, 3, LAST, Ingredient.DRACONIC, Ingredient.ANGELIC, Ingredient.FLAME, Ingredient.LUMINITE),
            // The Tattered Wings are born around a Draconic Heart (Circle 2).
            new Rite(Recipe.TATTERED_WINGS, 2, LAST, Ingredient.HEART, Ingredient.EVE, Ingredient.FAE, Ingredient.PARAGON),
            // Tattered Wings take the road of the essence that is not shared with Oblivion: Angelic to the Seraph, Infernal to the Fallen.
            // The Seraph Wings are the Fallen Wings raised (Soul of Vigil and Luminite are placeholders for a C3 Soul and Oryon).
            new Rite(Recipe.SERAPH_WINGS, 2, LAST, Ingredient.FALLEN_WINGS, Ingredient.LUMINITE, Ingredient.CELESTIAL, Ingredient.FLAME),
            new Rite(Recipe.FALLEN_WINGS, 2, LAST, Ingredient.TATTERED_WINGS, Ingredient.EBONY_SCRAP, Ingredient.WRATH, Ingredient.DAEDRIC));

    /** The first Circle it can be done in. */
    public static int circle(Recipe recipe) { return rite(recipe).from; }
    private static Rite rite(Recipe recipe) {
        for (Rite rite : RITES) if (rite.recipe == recipe) return rite;
        throw new IllegalArgumentException(recipe.name());
    }

    public static Recipe match(int circle, Ingredient catalyst, Ingredient[] offerings, int[] counts) {
        if (offerings.length != 3 || counts.length != 3) return Recipe.NONE;
        for (Rite rite : RITES) {
            if (!rite.open(circle) || catalyst != rite.catalyst || !missing(rite.recipe, offerings).isEmpty()) continue;
            boolean enough = true;
            for (int i = 0; i < 3; i++) enough &= counts[i] >= required(rite.recipe, offerings[i]);
            if (enough) return rite.recipe;
        }
        return Recipe.NONE;
    }

    /** The rites that what lies there, however little of it, can still become. */
    public static List<Recipe> possible(int circle, Ingredient catalyst, Ingredient[] offerings) {
        List<Recipe> all = new ArrayList<>();
        for (Rite rite : RITES) {
            if (!rite.open(circle) || catalyst != Ingredient.EMPTY && catalyst != rite.catalyst) continue;
            int lying = 0;
            for (Ingredient offering : offerings) if (offering != Ingredient.EMPTY) lying++;
            if (missing(rite.recipe, offerings).size() == 3 - lying) all.add(rite.recipe);
        }
        return all;
    }

    /** The offerings of a rite that do not lie there yet. */
    public static List<Ingredient> missing(Recipe recipe, Ingredient[] offerings) {
        List<Ingredient> left = new ArrayList<>(rite(recipe).offerings);
        for (Ingredient offering : offerings) left.remove(offering);
        return left;
    }

    public static Ingredient catalyst(Recipe recipe) { return rite(recipe).catalyst; }

    /** Whether any rite of this Circle has a use for it. */
    public static boolean wanted(int circle, Ingredient ingredient) {
        for (Rite rite : RITES) if (rite.open(circle) && (rite.catalyst == ingredient || rite.offerings.contains(ingredient))) return true;
        return false;
    }
}
