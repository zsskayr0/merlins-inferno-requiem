package dev.zsskayr.merlins_inferno.mark.prophet;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * COMMON file {@value #FILE}: every number of the Mark of the Prophet, for playtesting. Read into one {@link ProphetSettings}
 * whenever the file loads or changes ({@link #onConfig}); until then the defaults hold.
 */
public final class ProphetConfig {
    public static final String FILE = "merlins_inferno-prophet.toml";
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    private static final ProphetSettings D = ProphetSettings.DEFAULTS;

    static {
        B.comment("Mark of the Prophet. Every value is provisional, for playtesting. Times are in ticks (20 = 1 second).").push("fervor");
    }
    private static final ModConfigSpec.IntValue INVENTORY_CEILING = B
            .comment("Fervor that Raw Lyrium anywhere in the inventory sustains out of combat.")
            .defineInRange("inventoryCeiling", D.inventoryCeiling(), 0, 3);
    private static final ModConfigSpec.IntValue RAW_RELIC_CEILING = B
            .comment("Fervor that Raw or Impure Lyrium in the off hand sustains out of combat.")
            .defineInRange("rawRelicCeiling", D.rawRelicCeiling(), 0, 3);
    private static final ModConfigSpec.IntValue REFINED_RELIC_CEILING = B
            .comment("Fervor that Refined Lyrium in the off hand sustains out of combat. Levels IV and V are only earned in combat.")
            .defineInRange("refinedRelicCeiling", D.refinedRelicCeiling(), 0, 3);
    private static final ModConfigSpec.IntValue RAW_CONTACT_TICKS = B
            .comment("Ticks per Fervor level climbed by contact with Raw/Impure Lyrium.")
            .defineInRange("rawContactTicks", D.rawContactTicks(), 1, 72000);
    private static final ModConfigSpec.IntValue REFINED_CONTACT_TICKS = B
            .comment("Ticks per Fervor level climbed by contact with a Refined relic.")
            .defineInRange("refinedContactTicks", D.refinedContactTicks(), 1, 72000);
    private static final ModConfigSpec.IntValue DECAY_TICKS = B
            .comment("Out of combat, ticks per level lost while Fervor is above what the relic sustains.")
            .defineInRange("decayTicks", D.decayTicks(), 1, 72000);
    private static final ModConfigSpec.IntValue COMBAT_TIMEOUT = B
            .comment("Ticks without a blow given or taken before the bearer counts as out of combat.")
            .defineInRange("combatTimeoutTicks", D.combatTimeoutTicks(), 0, 72000);
    private static final ModConfigSpec.IntValue MAX_FERVOR = B
            .comment("The top Fervor level (shown as the Sanctified level on the bearer).")
            .defineInRange("maxFervor", D.maxFervor(), 1, 5);
    private static final ModConfigSpec.IntValue EMBERS_PER_LEVEL = B
            .comment("Embers that make one Fervor level.")
            .defineInRange("embersPerLevel", D.embersPerLevel(), 1, 100);
    private static final ModConfigSpec.IntValue EMBERS_FRESH = B
            .comment("Embers for a fresh consecration (the target held none of the bearer's).")
            .defineInRange("embersFresh", D.embersFresh(), 0, 100);
    private static final ModConfigSpec.IntValue EMBERS_FRESH_UNHOLY = B
            .comment("Embers for a fresh consecration of a demon or an undead.")
            .defineInRange("embersFreshUnholy", D.embersFreshUnholy(), 0, 100);
    private static final ModConfigSpec.IntValue EMBER_RENEW = B
            .comment("A foe that already gave embers gives them again only once a Smite consumes its Sanctified, or this long after it",
                    "last did. Letting the consecration lapse on the same foe does not renew them.")
            .defineInRange("emberRenewTicks", D.emberRenewTicks(), 0, 72000);
    static {
        B.pop().push("consecration");
    }
    private static final ModConfigSpec.IntValue CONSECRATION_CAP = B
            .comment("The highest Sanctified level the bearer's blows raise a target to (each blow +1).")
            .defineInRange("cap", D.consecrationCap(), 1, 5);
    private static final ModConfigSpec.IntValue CONSECRATION_TICKS = B
            .comment("How long the bearer's consecration lasts on a target; each raise renews it.")
            .defineInRange("durationTicks", D.consecrationTicks(), 1, 72000);
    private static final ModConfigSpec.IntValue CONSECRATION_RAISE_TICKS = B
            .comment("A target is raised by the same bearer at most once per this many ticks.")
            .defineInRange("raiseIntervalTicks", D.consecrationRaiseTicks(), 0, 1200);
    private static final ModConfigSpec.BooleanValue CONSECRATE_PROJECTILES = B
            .comment("Whether the bearer's projectiles consecrate like their blows.")
            .define("projectiles", D.consecrateWithProjectiles());
    static {
        B.pop().push("smite");
    }
    private static final ModConfigSpec.IntValue ECHO_WINDOW = B
            .comment("Echo of Punishment: how far back the bearer's damage to the target is remembered.")
            .defineInRange("echoWindowTicks", D.echoWindowTicks(), 1, 1200);
    private static final ModConfigSpec.DoubleValue ECHO_FLOOR = B
            .comment("Echo used when the Prophets dealt less than this (e.g. a foe Sanctified only by a blade or a geode).")
            .defineInRange("echoFloor", D.echoFloor(), 0.0, 10000.0);
    private static final ModConfigSpec.DoubleValue ECHO_CAP_1 = B
            .comment("The largest Echo a Smite can use, per Circle of the world. It caps the Echo shared by every Prophet on the foe,",
                    "in total. Each Circle's value is at least the previous one's.")
            .defineInRange("echoCapCircle1", D.echoCapCircle1(), 0.0, 100000.0);
    private static final ModConfigSpec.DoubleValue ECHO_CAP_2 = B
            .defineInRange("echoCapCircle2", D.echoCapCircle2(), 0.0, 100000.0);
    private static final ModConfigSpec.DoubleValue ECHO_CAP_3 = B
            .defineInRange("echoCapCircle3", D.echoCapCircle3(), 0.0, 100000.0);
    private static final ModConfigSpec.DoubleValue SMITE_BASE = B
            .comment("Damage = Echo x (base + perLevel x N), N = the target's Sanctified level, counted up to levelCap.")
            .defineInRange("base", D.smiteBase(), 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue SMITE_PER_LEVEL = B
            .defineInRange("perLevel", D.smitePerLevel(), 0.0, 100.0);
    private static final ModConfigSpec.IntValue SMITE_LEVEL_CAP = B
            .comment("Sanctified levels above this (from other sources) are consumed but not counted.")
            .defineInRange("levelCap", D.smiteLevelCap(), 1, 5);
    private static final ModConfigSpec.DoubleValue DEMON_MULTIPLIER = B
            .comment("Multiplier against the merlins_inferno:demon tag.")
            .defineInRange("demonMultiplier", D.demonMultiplier(), 0.0, 100.0);
    private static final ModConfigSpec.IntValue SMITE_COST = B
            .comment("Fervor levels a Smite spends.")
            .defineInRange("cost", D.smiteCost(), 0, 5);
    private static final ModConfigSpec.IntValue SMITE_COOLDOWN = B
            .defineInRange("cooldownTicks", D.smiteCooldownTicks(), 0, 1200);
    private static final ModConfigSpec.DoubleValue SMITE_RANGE = B
            .comment("Reach in blocks; the target needs a clear line of sight.")
            .defineInRange("range", D.smiteRange(), 1.0, 128.0);
    private static final ModConfigSpec.IntValue PIERCING_FERVOR = B
            .comment("Fervor held right before the Smite from which it ignores armor.")
            .defineInRange("piercingFervor", D.piercingFervor(), 1, 6);
    private static final ModConfigSpec.IntValue CHAIN_FERVOR = B
            .comment("Fervor held right before the Smite from which it leaps (a Smite on a demon always leaps).")
            .defineInRange("chainFervor", D.chainFervor(), 1, 6);
    private static final ModConfigSpec.DoubleValue CHAIN_RADIUS = B
            .defineInRange("chainRadius", D.chainRadius(), 0.0, 32.0);
    private static final ModConfigSpec.IntValue CHAIN_TARGETS = B
            .comment("Foes one Smite leaps to. A leap never leaps again.")
            .defineInRange("chainMaxTargets", D.chainMaxTargets(), 0, 32);
    private static final ModConfigSpec.DoubleValue CHAIN_FRACTION = B
            .defineInRange("chainFraction", D.chainFraction(), 0.0, 10.0);
    private static final ModConfigSpec.IntValue KILL_REFUND = B
            .comment("Fervor given back when a Smite kills (at most once per Smite).")
            .defineInRange("killRefund", D.killRefund(), 0, 5);
    static {
        B.pop().push("offering");
    }
    private static final ModConfigSpec.IntValue OFFERING_COOLDOWN = B
            .comment("Offering: a Smite called with no Fervor burns the off-hand Lyrium. Ticks between two Offerings.")
            .defineInRange("cooldownTicks", D.offeringCooldownTicks(), 0, 72000);
    private static final ModConfigSpec.IntValue OFFERING_RAW = B
            .defineInRange("rawGain", D.offeringRawGain(), 0, 5);
    private static final ModConfigSpec.IntValue OFFERING_REFINED = B
            .defineInRange("refinedGain", D.offeringRefinedGain(), 0, 5);
    static {
        B.pop().push("silence");
    }
    private static final ModConfigSpec.IntValue SILENCE_BASE = B
            .comment("Silence of El after a transgression (killing an unprovoked follower of El). Counts down only while online.")
            .defineInRange("baseTicks", D.silenceBaseTicks(), 0, 720000);
    private static final ModConfigSpec.IntValue SILENCE_STEP = B
            .defineInRange("stepTicks", D.silenceStepTicks(), 0, 720000);
    private static final ModConfigSpec.IntValue SILENCE_MAX = B
            .defineInRange("maxTicks", D.silenceMaxTicks(), 0, 720000);
    private static final ModConfigSpec.IntValue SILENCE_STREAK = B
            .defineInRange("streakWindowTicks", D.silenceStreakTicks(), 0, 7200000);
    private static final ModConfigSpec.IntValue FEUD_MEMORY = B
            .comment("How long a feud with a follower of El, and who started it, is remembered after its last blow. Killing a follower",
                    "who struck or hunted the bearer first is self-defence; one the bearer struck first (or one of its congregation",
                    "answering for it) is a transgression.")
            .defineInRange("feudMemoryTicks", D.feudMemoryTicks(), 1, 72000);
    static {
        B.pop().push("aegis");
    }
    private static final ModConfigSpec.DoubleValue AEGIS_THRESHOLD = B
            .comment("Aegis: a single blow worth more than this share of max health, with Fervor to pay, is cut down.",
                    "It never saves from death: what still kills after the cut, kills. Not while El is silent.")
            .defineInRange("threshold", D.aegisThreshold(), 0.0, 10.0);
    private static final ModConfigSpec.DoubleValue AEGIS_REDUCTION = B
            .comment("Share of the blow the Aegis takes away.")
            .defineInRange("reduction", D.aegisReduction(), 0.0, 1.0);
    private static final ModConfigSpec.IntValue AEGIS_COST = B
            .defineInRange("cost", D.aegisCost(), 1, 5);
    private static final ModConfigSpec.IntValue AEGIS_ICD = B
            .comment("Ticks between two Aegis, so blows landing together do not drain the Fervor.")
            .defineInRange("cooldownTicks", D.aegisIcdTicks(), 0, 1200);
    static {
        B.pop().push("rebuke");
    }
    private static final ModConfigSpec.IntValue REBUKE_HOLD = B
            .comment("Rebuke: holding the Smite key this long calls it instead of the Smite (a tap stays the Smite). Same cost, same",
                    "target; it consumes the Sanctified, deals no damage and uses no Echo. Read by each client.")
            .defineInRange("holdTicks", D.rebukeHoldTicks(), 2, 100);
    private static final ModConfigSpec.IntValue REBUKE_STUN = B
            .comment("How long a rebuked foe is held, per level of Sanctified consumed. Demons and the undead",
                    "(tag merlins_inferno:rebuke_flees) flee for as long instead.")
            .defineInRange("ticksPerLevel", D.rebukeStunTicksPerLevel(), 0, 1200);
    private static final ModConfigSpec.IntValue REBUKE_BOSS = B
            .comment("Bosses (tag merlins_inferno:rebuke_boss) are only interrupted: held this long, whatever the level.")
            .defineInRange("bossTicks", D.rebukeBossTicks(), 0, 200);
    static {
        B.pop().push("drops");
    }
    private static final ModConfigSpec.DoubleValue DROP_PURSUIT = B
            .comment("Chance of the Mark in each reward of the hunting Mikhael.")
            .defineInRange("pursuit", D.dropChancePursuit(), 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue DROP_ALTAR = B
            .comment("Chance of the Mark in each reward of the Mikhael called at the altar (used once the altar exists).")
            .defineInRange("altar", D.dropChanceAltar(), 0.0, 1.0);
    static {
        B.pop().push("debug");
    }
    private static final ModConfigSpec.BooleanValue DEBUG_REPORT = B
            .comment("Playtesting aid: each Divine Smite reports its numbers (Echo, level, damage, Fervor) to its caster in chat.")
            .define("smiteReport", D.debugReport());
    static {
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private static volatile ProphetSettings current = ProphetSettings.DEFAULTS;

    private ProphetConfig() {
    }

    public static ProphetSettings settings() {
        return current;
    }

    /** Mod bus: the file loaded or was edited. */
    public static void onConfig(ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC && !(event instanceof ModConfigEvent.Unloading)) {
            current = read();
        }
    }

    private static ProphetSettings read() {
        return new ProphetSettings(INVENTORY_CEILING.get(), RAW_RELIC_CEILING.get(), REFINED_RELIC_CEILING.get(), RAW_CONTACT_TICKS.get(),
                REFINED_CONTACT_TICKS.get(), DECAY_TICKS.get(), COMBAT_TIMEOUT.get(), MAX_FERVOR.get(), EMBERS_PER_LEVEL.get(),
                EMBERS_FRESH.get(), EMBERS_FRESH_UNHOLY.get(), EMBER_RENEW.get(), CONSECRATION_CAP.get(), CONSECRATION_TICKS.get(),
                CONSECRATION_RAISE_TICKS.get(), CONSECRATE_PROJECTILES.get(), ECHO_WINDOW.get(), ECHO_FLOOR.get(), ECHO_CAP_1.get(), ECHO_CAP_2.get(), ECHO_CAP_3.get(),
                SMITE_BASE.get(), SMITE_PER_LEVEL.get(), SMITE_LEVEL_CAP.get(), DEMON_MULTIPLIER.get(), SMITE_COST.get(),
                SMITE_COOLDOWN.get(), SMITE_RANGE.get(), PIERCING_FERVOR.get(), CHAIN_FERVOR.get(), CHAIN_RADIUS.get(),
                CHAIN_TARGETS.get(), CHAIN_FRACTION.get(), KILL_REFUND.get(), OFFERING_COOLDOWN.get(), OFFERING_RAW.get(),
                OFFERING_REFINED.get(), SILENCE_BASE.get(), SILENCE_STEP.get(), SILENCE_MAX.get(), SILENCE_STREAK.get(),
                FEUD_MEMORY.get(), AEGIS_THRESHOLD.get(), AEGIS_REDUCTION.get(), AEGIS_COST.get(),
                AEGIS_ICD.get(), REBUKE_HOLD.get(), REBUKE_STUN.get(), REBUKE_BOSS.get(), DROP_PURSUIT.get(), DROP_ALTAR.get(), DEBUG_REPORT.get());
    }
}
