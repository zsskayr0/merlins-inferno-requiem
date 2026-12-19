package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** What a block of the Oblivion's bare ground is made of. */
public enum OblivionRock {
    AIR, LAVA, BEDROCK,
    BLIGHTSTONE, CARMITE, NETHERRACK,
    BLIGHTSTONE_NYLIUM, CRIMSON_NYLIUM, NETHER_WART_BLOCK,
    SOUL_SAND, SOUL_SOIL, GRAVEL, BASALT, SMOOTH_BASALT, BLACKSTONE, MAGMA, FLESH, POROUS_FLESH, GRAVE_SAND, GRAVE_SANDSTONE;

    public static final OblivionRock[] ALL = values();

    public boolean solid() {
        return ordinal() > LAVA.ordinal();
    }
}
