package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

/** What a block of the Oblivion's bare ground is made of. */
public enum OblivionRock {
    AIR, LAVA, SOUL_LAVA, BEDROCK,
    BLIGHTSTONE, CARMITE, NETHERRACK,
    BLIGHTSTONE_NYLIUM, CRIMSON_NYLIUM, NETHER_WART_BLOCK,
    SOUL_SAND, SOUL_SOIL, GRAVEL, BASALT, SMOOTH_BASALT, BLACKSTONE, MAGMA, FLESH, POROUS_FLESH, GRAVE_SAND, GRAVE_SANDSTONE, BONE, SOUL_MAGMA,
    /** Red Lyrium, and a crystal of it standing on a floor or hanging from a vault: a crystal is no ground. */
    RED_LYRIUM, LYRIUM_CRYSTAL, LYRIUM_CRYSTAL_DOWN;

    public static final OblivionRock[] ALL = values();

    public boolean solid() {
        return ordinal() > SOUL_LAVA.ordinal() && this != LYRIUM_CRYSTAL && this != LYRIUM_CRYSTAL_DOWN;
    }
}
