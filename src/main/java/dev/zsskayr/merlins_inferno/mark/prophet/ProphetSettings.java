package dev.zsskayr.merlins_inferno.mark.prophet;

/**
 * Every balance number of the Mark of the Prophet, read from {@code merlins_inferno-prophet.toml} ({@link ProphetConfig}) into one
 * immutable value, so the rules ({@link Fervor}, {@link EchoLedger}, {@link Silence}, {@link SmiteMath}) hold no constants of their
 * own and the tests can hand in theirs. Every default is provisional, meant for playtesting.
 *
 * @param inventoryCeiling        Fervor that Raw Lyrium anywhere in the inventory sustains out of combat
 * @param rawRelicCeiling         Fervor that Raw or Impure Lyrium in the off hand sustains out of combat
 * @param refinedRelicCeiling     Fervor that Refined Lyrium in the off hand sustains out of combat (never above 3: IV-V are earned in combat)
 * @param rawContactTicks         ticks per Fervor level gained by contact with Raw/Impure (inventory or off hand)
 * @param refinedContactTicks     ticks per Fervor level gained by contact with a Refined relic
 * @param decayTicks              out of combat, ticks per level lost while Fervor sits above what the relic sustains
 * @param combatTimeoutTicks      ticks without a blow given or taken before the bearer counts as out of combat
 * @param maxFervor               the top Fervor level
 * @param embersPerLevel          embers that make one Fervor level
 * @param embersFresh             embers for a fresh consecration of an ordinary target
 * @param embersFreshUnholy       embers for a fresh consecration of a demon or an undead
 * @param emberRenewTicks         a target that already gave the bearer embers gives them again only once a Smite has consumed it,
 *                                or this long after it last did: letting a consecration lapse on the same foe is no source
 * @param consecrationCap         the highest Sanctified level the bearer's blows raise a target to
 * @param consecrationTicks       how long the bearer's consecration lasts on a target, refreshed by each raise
 * @param consecrationRaiseTicks  a target is raised by one bearer's blows at most once per this many ticks
 * @param consecrateWithProjectiles whether the bearer's projectiles consecrate as their blows do
 * @param echoWindowTicks         how far back the Echo of Punishment remembers the bearer's damage to a target
 * @param echoFloor               the Echo a Smite uses when the bearer dealt less (or nothing)
 * @param echoCapCircle1          the largest Echo a Smite can use in the first Circle (the shared Echo of every Prophet, in total)
 * @param echoCapCircle2          the same in the second Circle
 * @param echoCapCircle3          the same in the third Circle
 * @param smiteBase               Smite factor at level 0 (the Echo is multiplied by base + perLevel x N)
 * @param smitePerLevel           Smite factor added per level of the target's Sanctified
 * @param smiteLevelCap           the highest Sanctified level a Smite counts (higher levels from other sources are consumed all the same)
 * @param demonMultiplier         Smite multiplier against the {@code merlins_inferno:demon} tag
 * @param smiteCost               Fervor levels a Smite spends
 * @param smiteCooldownTicks      ticks between two Smites
 * @param smiteRange              how far the Smite reaches, in blocks
 * @param piercingFervor          Fervor (before paying) from which the Smite ignores armor
 * @param chainFervor             Fervor (before paying) from which the Smite leaps to nearby consecrated foes
 * @param chainRadius             how far a leap reaches from the struck foe
 * @param chainMaxTargets         how many foes one Smite leaps to
 * @param chainFraction           share of the Smite's damage each leap deals
 * @param killRefund              Fervor a Smite gives back when it kills (once per Smite)
 * @param offeringCooldownTicks   ticks between two Offerings
 * @param offeringRawGain         Fervor an Offering of Raw or Impure Lyrium gives
 * @param offeringRefinedGain     Fervor an Offering of Refined Lyrium gives
 * @param silenceBaseTicks        the Silence of El a first transgression brings
 * @param silenceStepTicks        what each further transgression within the window adds
 * @param silenceMaxTicks         the longest Silence
 * @param silenceStreakTicks      transgressions closer than this to the last one count as a repetition
 * @param feudMemoryTicks         how long a feud between a bearer and a follower of El (and who started it) is remembered after its
 *                                last blow; also how long a bearer who started one counts as the aggressor to the whole congregation
 * @param aegisThreshold          the Aegis takes a single blow worth more than this share of the bearer's max health
 * @param aegisReduction          the share of that blow the Aegis takes away (never the bearer's death: what still kills, kills)
 * @param aegisCost               Fervor the Aegis spends
 * @param aegisIcdTicks           ticks between two Aegis, so blows in one tick do not drain the Fervor
 * @param rebukeHoldTicks         holding the Smite key this long calls the Rebuke instead (client side)
 * @param rebukeStunTicksPerLevel how long the Rebuke holds a foe, per level of Sanctified it consumed
 * @param rebukeBossTicks         a boss is only interrupted: held this long, whatever the level
 * @param dropChancePursuit       chance of the Mark in each reward of the hunting Mikha'el
 * @param dropChanceAltar         chance of the Mark in each reward of the Mikha'el called at the altar (once it exists)
 * @param debugReport             playtesting aid: each Smite reports its numbers to its caster in chat
 */
public record ProphetSettings(int inventoryCeiling, int rawRelicCeiling, int refinedRelicCeiling, int rawContactTicks,
        int refinedContactTicks, int decayTicks, int combatTimeoutTicks, int maxFervor, int embersPerLevel, int embersFresh,
        int embersFreshUnholy, int emberRenewTicks, int consecrationCap, int consecrationTicks, int consecrationRaiseTicks,
        boolean consecrateWithProjectiles,
        int echoWindowTicks, double echoFloor, double echoCapCircle1, double echoCapCircle2,
        double echoCapCircle3, double smiteBase, double smitePerLevel, int smiteLevelCap,
        double demonMultiplier, int smiteCost, int smiteCooldownTicks, double smiteRange, int piercingFervor, int chainFervor,
        double chainRadius, int chainMaxTargets, double chainFraction, int killRefund, int offeringCooldownTicks, int offeringRawGain,
        int offeringRefinedGain, int silenceBaseTicks, int silenceStepTicks, int silenceMaxTicks, int silenceStreakTicks,
        int feudMemoryTicks, double aegisThreshold, double aegisReduction, int aegisCost, int aegisIcdTicks, int rebukeHoldTicks,
        int rebukeStunTicksPerLevel, int rebukeBossTicks, double dropChancePursuit, double dropChanceAltar, boolean debugReport) {

    public static final ProphetSettings DEFAULTS = new ProphetSettings(
            1, 2, 3, 400, 300, 1200, 200, 5, 4, 1, 2, 6000,
            3, 120, 20, true,
            80, 4.0, 120.0, 240.0, 360.0, 0.25, 0.15, 3,
            1.5, 1, 40, 24.0, 4, 5,
            4.0, 4, 0.5, 1, 400, 1,
            2, 6000, 6000, 24000, 72000,
            600, 0.25, 0.5, 1, 10, 10,
            20, 8, 0.20, 0.10, false);

    public ProphetSettings {
        maxFervor = Math.max(1, maxFervor);
        inventoryCeiling = clamp(inventoryCeiling, 0, Math.min(3, maxFervor));
        rawRelicCeiling = clamp(rawRelicCeiling, 0, Math.min(3, maxFervor));
        refinedRelicCeiling = clamp(refinedRelicCeiling, 0, Math.min(3, maxFervor));
        rawContactTicks = Math.max(1, rawContactTicks);
        refinedContactTicks = Math.max(1, refinedContactTicks);
        decayTicks = Math.max(1, decayTicks);
        combatTimeoutTicks = Math.max(0, combatTimeoutTicks);
        embersPerLevel = Math.max(1, embersPerLevel);
        embersFresh = Math.max(0, embersFresh);
        embersFreshUnholy = Math.max(0, embersFreshUnholy);
        consecrationCap = clamp(consecrationCap, 1, 5);
        consecrationTicks = Math.max(1, consecrationTicks);
        consecrationRaiseTicks = Math.max(0, consecrationRaiseTicks);
        echoWindowTicks = Math.max(1, echoWindowTicks);
        echoFloor = Math.max(0.0, echoFloor);
        emberRenewTicks = Math.max(0, emberRenewTicks);
        echoCapCircle1 = Math.max(echoFloor, echoCapCircle1);
        echoCapCircle2 = Math.max(echoCapCircle1, echoCapCircle2);
        echoCapCircle3 = Math.max(echoCapCircle2, echoCapCircle3);
        smiteLevelCap = clamp(smiteLevelCap, 1, 5);
        demonMultiplier = Math.max(0.0, demonMultiplier);
        smiteCost = Math.max(0, smiteCost);
        smiteCooldownTicks = Math.max(0, smiteCooldownTicks);
        smiteRange = Math.max(1.0, smiteRange);
        chainRadius = Math.max(0.0, chainRadius);
        chainMaxTargets = Math.max(0, chainMaxTargets);
        chainFraction = Math.max(0.0, chainFraction);
        killRefund = Math.max(0, killRefund);
        offeringCooldownTicks = Math.max(0, offeringCooldownTicks);
        offeringRawGain = Math.max(0, offeringRawGain);
        offeringRefinedGain = Math.max(0, offeringRefinedGain);
        silenceBaseTicks = Math.max(0, silenceBaseTicks);
        silenceStepTicks = Math.max(0, silenceStepTicks);
        silenceMaxTicks = Math.max(silenceBaseTicks, silenceMaxTicks);
        silenceStreakTicks = Math.max(0, silenceStreakTicks);
        feudMemoryTicks = Math.max(1, feudMemoryTicks);
        aegisThreshold = Double.isNaN(aegisThreshold) ? 0.25 : Math.max(0.0, aegisThreshold);
        aegisReduction = clamp01(aegisReduction);
        aegisCost = Math.max(1, aegisCost);
        aegisIcdTicks = Math.max(0, aegisIcdTicks);
        rebukeHoldTicks = Math.max(2, rebukeHoldTicks);
        rebukeStunTicksPerLevel = Math.max(0, rebukeStunTicksPerLevel);
        rebukeBossTicks = Math.max(0, rebukeBossTicks);
        dropChancePursuit = clamp01(dropChancePursuit);
        dropChanceAltar = clamp01(dropChanceAltar);
    }

    /** The Echo cap of the world's Circle (1-3). */
    public double echoCap(int circle) {
        return circle >= 3 ? this.echoCapCircle3 : circle == 2 ? this.echoCapCircle2 : this.echoCapCircle1;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp01(double value) {
        return Double.isNaN(value) ? 0.0 : Math.max(0.0, Math.min(1.0, value));
    }
}
