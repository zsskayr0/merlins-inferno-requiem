package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** The biomes of the Oblivion's surface. The underground will be answered by a map of its own, not by this one. */
public enum OblivionBiome {
    BLIGHTHOLLOW("merlins_inferno:blighthollow"),
    HAUNTED_FOREST("merlins_inferno:oblivion_forest"),
    CRIMSON_FOREST("minecraft:crimson_forest"),
    NETHER_WASTES("minecraft:nether_wastes"),
    SOUL_SAND_VALLEY("minecraft:soul_sand_valley"),
    BASALT_DELTAS("minecraft:basalt_deltas"),
    DREADSPIRE_HILLS("merlins_inferno:dreadspire_hills"),
    CARNAL_HEAP("merlins_inferno:carnal_heap"),
    ASHEN_SHORE("merlins_inferno:ashen_shore"),
    /** The lava ocean over its shelf, the trench of Soul Lava past it, and the channel of a great river. */
    MOLTEN_SEA("merlins_inferno:molten_sea"),
    SCALDING_DEEP("merlins_inferno:scalding_deep"),
    PHLEGETHON("merlins_inferno:phlegethon"),
    /** Underground only: the few cave networks grown through with Red Lyrium. */
    SANGUORIA_CAVES("merlins_inferno:sanguoria_caves");

    public final String id;

    OblivionBiome(String id) {
        this.id = id;
    }
}
