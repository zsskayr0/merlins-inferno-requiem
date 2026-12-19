package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** The biomes of the Oblivion's surface. The underground will be answered by a map of its own, not by this one. */
public enum OblivionBiome {
    ASHEN_FIELDS("merlins_inferno:ashen_fields"),
    HAUNTED_FOREST("merlins_inferno:oblivion_forest"),
    CRIMSON_FOREST("minecraft:crimson_forest"),
    NETHER_WASTES("minecraft:nether_wastes"),
    SOUL_SAND_VALLEY("minecraft:soul_sand_valley"),
    BASALT_DELTAS("minecraft:basalt_deltas"),
    WITHERED_HILLS("merlins_inferno:withered_hills"),
    CARNAL_HEAP("merlins_inferno:carnal_heap"),
    ASHEN_SHORE("merlins_inferno:ashen_shore");

    public final String id;

    OblivionBiome(String id) {
        this.id = id;
    }
}
