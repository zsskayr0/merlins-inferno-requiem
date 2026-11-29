package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

/** Every biome the Evergarden core hands out, with the registry id it resolves to. */
public enum EvergardenBiome {
    OCEAN("minecraft", "ocean"),
    DEEP_OCEAN("minecraft", "deep_ocean"),
    LUKEWARM_OCEAN("minecraft", "lukewarm_ocean"),
    DEEP_LUKEWARM_OCEAN("minecraft", "deep_lukewarm_ocean"),
    WARM_OCEAN("minecraft", "warm_ocean"),
    COLD_OCEAN("minecraft", "cold_ocean"),
    DEEP_COLD_OCEAN("minecraft", "deep_cold_ocean"),
    FROZEN_OCEAN("minecraft", "frozen_ocean"),
    DEEP_FROZEN_OCEAN("minecraft", "deep_frozen_ocean"),
    BEACH("minecraft", "beach"),
    SNOWY_BEACH("minecraft", "snowy_beach"),
    RIVER("merlins_inferno", "evergarden_river"),
    EVERSPRING("merlins_inferno", "everspring"),
    ELDERWOOD_FOREST("merlins_inferno", "elderwood_forest"),
    AMBERWOOD("merlins_inferno", "amberwood"),
    RUNIC_HIGHLANDS("merlins_inferno", "runic_highlands"),
    FROSTPINE_WOODS("merlins_inferno", "frostpine_woods"),
    GLOOMMIRE("merlins_inferno", "gloommire"),
    VESTRA("merlins_inferno", "vestra"),
    STONY_SHORE("minecraft", "stony_shore"),
    BLACKBRIAR_FOREST("merlins_inferno", "blackbriar_forest"),
    DROWNVEIL("merlins_inferno", "drownveil"),
    EMERALD_GROVE("merlins_inferno", "emerald_grove"),
    /** Underground only: the biome source hands it out below a nest, never as a column's surface biome. */
    WEBBED_NEST("merlins_inferno", "webbed_nest");

    public final String namespace;
    public final String path;

    EvergardenBiome(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
    }

    public boolean ocean() {
        return ordinal() <= DEEP_FROZEN_OCEAN.ordinal();
    }
}
