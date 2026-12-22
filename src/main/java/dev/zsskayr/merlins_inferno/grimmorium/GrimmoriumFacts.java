package dev.zsskayr.merlins_inferno.grimmorium;

import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import dev.zsskayr.merlins_inferno.event.MarkOfCainHandler;
import dev.zsskayr.merlins_inferno.event.RouteHome;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules;

/**
 * The one place the Grimmorium reads the mod's fixed numbers from, so a page never states one the game has stopped using.
 * Each is the game's own constant, read where it lives; nothing here changes how anything works. Only fixed effects are
 * meant for a page: chances and thresholds stay unwritten.
 */
public final class GrimmoriumFacts {
    private GrimmoriumFacts() {}

    // ---- Pandora's Box

    /** How many of each essence or scrap a key of the Box asks for. */
    public static int pandoraOffering() { return PandoraRecipeRules.ESSENCE_COST; }

    // ---- the Covenant

    /** What an oath gives against the other roads and takes from its own foes, by tier (II or III), as a fraction. */
    public static float covenantStrength(int tier) {
        return tier >= CovenantRules.TIER_III ? CovenantRules.STRENGTH_III : tier >= CovenantRules.TIER_II ? CovenantRules.STRENGTH_II : 0;
    }

    // ---- home ground

    /** How much less a road's gear wears in its own dimensions, as a fraction. */
    public static float homeWear() { return RouteHome.SAVE_CHANCE; }

    /** How much faster a road's tool mines in its own dimensions, as a fraction. */
    public static float homeSpeed() { return RouteHome.SPEED_BONUS; }

    // ---- the Mark of the Damned

    /** How long, in ticks, before death may be refused again. */
    public static long markReviveCooldown() { return MarkOfCainHandler.REVIVE_COOLDOWN; }

    /** How much harder the marked strike, and are struck, as factors of the blow. */
    public static float markDealt() { return MarkOfCainHandler.DEALT_FACTOR; }

    public static float markTaken() { return MarkOfCainHandler.TAKEN_FACTOR; }

    /** How much harder a Holy weapon (its first level) strikes the marked. */
    public static float markHoly() { return MarkOfCainHandler.HOLY_FACTOR; }

    /** What is left of a blow on the marked from a weapon of Evil or Bane of Humanity. */

    public static float markBane() { return MarkOfCainHandler.BANE_FACTOR; }

    /** The maximum health each refused death leaves owed, in health points (two to a heart). */
    public static double markDebt() { return MarkOfCainHandler.REVIVE_DEBT_PER_STACK; }
}
