package dev.zsskayr.merlins_inferno;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The mod's COMMON config. Define new {@code ModConfigSpec.*Value} fields with {@link #BUILDER},
 * cache their resolved values as public static fields, and refresh those fields in {@link #onLoad}
 * (fired on both initial load and whenever the config file is edited/reloaded).
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    private static final ModConfigSpec.IntValue MONAZITE_ATTEMPTS = BUILDER
            .comment("Monazite deposit attempts per Vestra chunk. Only replaces vanilla sand; 0 disables deposits.")
            .defineInRange("monaziteDepositAttempts", 4, 0, 64);
    private static final ModConfigSpec.IntValue MONAZITE_SIZE = BUILDER
            .comment("Maximum blocks in a connected Monazite Sand deposit.")
            .defineInRange("monaziteDepositSize", 18, 1, 128);
    public static volatile int monaziteDepositAttempts = 4;
    public static volatile int monaziteDepositSize = 18;

    private static final ModConfigSpec.DoubleValue TARMAC_WEAR_CHANCE = BUILDER
            .comment("Chance that a random tick moves a block of tarmac one stage on (worn, cracked, potholed), before the patchy pace of the road scales it by 0.25 to 1.75. At the default random tick speed a block is ticked about once a minute, so 0.04 is about half an hour a stage; 0 stops all wear.")
            .defineInRange("tarmacWearChance", 0.04, 0.0, 1.0);
    public static volatile double tarmacWearChance = 0.04;

    // --- Sin Counter and celestial pursuit (Gevri'el, Mîkha'el): see celestial.CelestialPursuit. All values are provisional. ---
    static {
        BUILDER.comment("The Sin Counter (world-wide, from Circle II on): killing the faithful of El wakes the celestial pursuit.")
                .push("celestialPursuit");
    }
    private static final ModConfigSpec.IntValue SIN_THRESHOLD = BUILDER
            .comment("World sins at which the angels start hunting, for good. More sins change nothing afterwards.")
            .defineInRange("sinThreshold", 20, 1, 100000);
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> SIN_WEIGHTS = BUILDER
            .comment("Sins per kill, as \"entity_id=weight\", for entities in the merlins_inferno:sinful_kills tag.")
            .defineListAllowEmpty("sinWeights", dev.zsskayr.merlins_inferno.celestial.PursuitSettings.DEFAULT_WEIGHTS,
                    () -> "merlins_inferno:sacred_cultist=1", o -> o instanceof String str && str.contains("="));
    private static final ModConfigSpec.IntValue DEFAULT_SIN_WEIGHT = BUILDER
            .comment("Weight of a sinful_kills entity that has no entry in sinWeights.")
            .defineInRange("defaultSinWeight", 1, 0, 1000);
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends Double>> CHANCE_CURVE = BUILDER
            .comment("Daily chance (0-1) of the current angel descending after 0, 1, 2... days without one.")
            .defineList("dailyChanceCurve", dev.zsskayr.merlins_inferno.celestial.PursuitSettings.DEFAULT_CURVE, () -> 0.1,
                    o -> o instanceof Number n && n.doubleValue() >= 0.0 && n.doubleValue() <= 1.0);
    private static final ModConfigSpec.DoubleValue CHANCE_STEP = BUILDER
            .comment("What each further quiet day adds to the chance once the curve has run out.")
            .defineInRange("dailyChanceStepAfterCurve", 0.03, 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue CHANCE_MAX = BUILDER
            .comment("Ceiling of the daily chance (1.0 = no ceiling).")
            .defineInRange("dailyChanceMax", 1.0, 0.0, 1.0);
    private static final ModConfigSpec.IntValue MANIFEST_DISTANCE = BUILDER
            .comment("How far from the player (blocks) an angel descends.")
            .defineInRange("manifestDistance", 25, 8, 64);
    private static final ModConfigSpec.IntValue MANIFEST_JITTER = BUILDER
            .comment("The descent distance may vary by up to this many blocks either way.")
            .defineInRange("manifestDistanceJitter", 3, 0, 16);
    private static final ModConfigSpec.IntValue CALM_TICKS = BUILDER
            .comment("A pending angel prefers the moment a sinner wakes up; one who does not sleep is visited after this many ticks of calm (out of combat, on solid ground).")
            .defineInRange("calmTicks", 1200, 0, 72000);
    private static final ModConfigSpec.IntValue ARRIVAL_GRACE = BUILDER
            .comment("Ticks a player must have been in the world (since login or respawn) before an angel may descend on them.")
            .defineInRange("arrivalGraceTicks", 600, 0, 72000);
    private static final ModConfigSpec.IntValue LEASH = BUILDER
            .comment("An angel whose prey gets farther than this (blocks) ascends: the manifestation is interrupted.")
            .defineInRange("leashDistance", 96, 32, 512);
    private static final ModConfigSpec.IntValue MAX_MANIFESTATION = BUILDER
            .comment("Ticks after which a manifestation is interrupted (the angel ascends and is pending again).")
            .defineInRange("maxManifestationTicks", 12000, 1200, 720000);
    private static final ModConfigSpec.IntValue RETRY_COOLDOWN = BUILDER
            .comment("An interrupted manifestation (escape, logout, dimension change, time limit, lost angel) is pending again; it may not come back before this many ticks. The daily chance is not reset.")
            .defineInRange("retryCooldownTicks", 6000, 0, 720000);
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> EXCLUDED_DIMENSIONS = BUILDER
            .comment("Dimension ids where no angel ever descends (the manifestation waits).")
            .defineListAllowEmpty("excludedDimensions", java.util.List.of(), () -> "minecraft:the_end", o -> o instanceof String);
    static {
        BUILDER.pop();
    }
    public static volatile dev.zsskayr.merlins_inferno.celestial.PursuitSettings celestialPursuit =
            dev.zsskayr.merlins_inferno.celestial.PursuitSettings.DEFAULTS;

    static final ModConfigSpec SPEC = BUILDER.build();

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) return;
        monaziteDepositAttempts = MONAZITE_ATTEMPTS.get();
        monaziteDepositSize = MONAZITE_SIZE.get();
        tarmacWearChance = TARMAC_WEAR_CHANCE.get();
        celestialPursuit = new dev.zsskayr.merlins_inferno.celestial.PursuitSettings(SIN_THRESHOLD.get(),
                dev.zsskayr.merlins_inferno.celestial.PursuitSettings.parseWeights(SIN_WEIGHTS.get()), DEFAULT_SIN_WEIGHT.get(),
                CHANCE_CURVE.get().stream().map(Number::doubleValue).toList(), CHANCE_STEP.get(), CHANCE_MAX.get(),
                MANIFEST_DISTANCE.get(), MANIFEST_JITTER.get(), CALM_TICKS.get(), ARRIVAL_GRACE.get(), LEASH.get(),
                MAX_MANIFESTATION.get(), RETRY_COOLDOWN.get(), java.util.Set.copyOf(EXCLUDED_DIMENSIONS.get()));
    }
}
