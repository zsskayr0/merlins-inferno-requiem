package dev.zsskayr.merlins_inferno.worldgen.wildnest.core;

/** What a wild nest is built of. Which block of the game each one is, is said outside of the core. */
public enum Stuff {
    AIR(Shape.NONE), CALCITE, DIORITE, WHITE_TERRACOTTA, TUFF, ANDESITE, STONE, COBBLESTONE, MOSSY_COBBLESTONE, SMOOTH_BASALT, BLACKSTONE, OBSIDIAN,
    DEEPSLATE, DIRT, MOSS_BLOCK, SNOW, PACKED_ICE, BLUE_ICE,
    /** Bare rock nobody has given a look yet; what is left of it lies inside the mountain. */
    ROCK, BASALT, PODZOL, MAGMA, LAVA, GLASS(Shape.GLASS), WATER,
    GRASS_SUMMER, BLADE_SUMMER(Shape.PLANT), GRASS_AUTUMN, BLADE_AUTUMN(Shape.PLANT), FERN_AUTUMN(Shape.PLANT), GRASS_SPRING, BLADE_SPRING(Shape.PLANT), FERN_SPRING(Shape.PLANT),
    // logs: upright, along x, along z, in this order
    SPRUCE_Y, SPRUCE_X, SPRUCE_Z, DARK_OAK_Y, DARK_OAK_X, DARK_OAK_Z, STRIPPED_DARK_OAK_Y, STRIPPED_DARK_OAK_X, STRIPPED_DARK_OAK_Z,
    OAK_Y, OAK_X, OAK_Z, ROWANWOOD_Y, ROWANWOOD_X, ROWANWOOD_Z,
    LEAF_ROWAN(Shape.LEAF), LEAF_AMBERWOOD(Shape.LEAF), SAND, SEA, SHOAL,
    LEAF_OLIVE(Shape.LEAF), LEAF_CYPRESS(Shape.LEAF), LEAF_RED(Shape.LEAF), LEAF_AMBER(Shape.LEAF), LEAF_RUST(Shape.LEAF), LEAF_FIR(Shape.LEAF),
    PINK_TULIP(Shape.PLANT), ALLIUM(Shape.PLANT), AZURE_BLUET(Shape.PLANT), OXEYE_DAISY(Shape.PLANT), POPPY(Shape.PLANT), VINE(Shape.PLANT), FIRE(Shape.PLANT);

    public enum Shape { NONE, CUBE, GLASS, LEAF, PLANT }

    static final Stuff[] ALL = values();

    public final Shape shape;

    Stuff() { this(Shape.CUBE); }
    Stuff(Shape shape) { this.shape = shape; }

    /** Somebody can stand on it, and nothing goes through it. */
    public boolean full() { return shape == Shape.CUBE || shape == Shape.GLASS; }
    boolean wet() { return this == PACKED_ICE || this == BLUE_ICE || this == WATER || this == SEA || this == SHOAL || this == LAVA || this == MAGMA; }
    boolean grass() { return this == GRASS_SUMMER || this == GRASS_AUTUMN || this == GRASS_SPRING; }
    /** That log ({@code this} being the upright one), lying along x or z. */
    public Stuff along(char axis) { return axis == 'y' ? this : ALL[ordinal() + (axis == 'x' ? 1 : 2)]; }
    boolean rowanwood() { return this == ROWANWOOD_Y || this == ROWANWOOD_X || this == ROWANWOOD_Z; }
}
