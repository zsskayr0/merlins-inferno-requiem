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

    static final ModConfigSpec SPEC = BUILDER.build();

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) return;
        monaziteDepositAttempts = MONAZITE_ATTEMPTS.get();
        monaziteDepositSize = MONAZITE_SIZE.get();
    }
}
