package dev.zsskayr.merlins_inferno.block.flora;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** The plants of the wild flora. A family is one item; which plant it became is this state of its block. */
public enum FloraSpecies implements StringRepresentable {
    WILD_DAISIES(12), FOXGLOVE(16), WILD_LAVENDER(14), MARSH_IRIS(16), SNOWDROP(9), BRIAR_ROSE(16),
    CROWN(10), BROAD(12), UNFURLING(13), LEANING(10),
    CATTAIL(16), PLUME_REED(16), SOFT_RUSH(16),
    ROUND(15), SPREADING(9), TWIGGY(15), BLOSSOMING(15),
    RIBBON(14), WATER_FEATHER(13), TALL_RIBBON(16),
    IN_BLOOM(5), PADS(1), BUDDING(4), GLOOM_LILY(6), GLOOM_PADS(1), VESTRA_LILY(10), VESTRA_PADS(1);

    // All under one name, "species", so that a stack keeps its plant whichever block of the family holds it.
    public static final EnumProperty<FloraSpecies> WILDFLOWERS = of(WILD_DAISIES, WILD_LAVENDER, MARSH_IRIS, SNOWDROP, BRIAR_ROSE);
    public static final EnumProperty<FloraSpecies> TALL_WILDFLOWERS = of(FOXGLOVE);
    public static final EnumProperty<FloraSpecies> WILD_FERN = of(CROWN, BROAD, UNFURLING, LEANING);
    public static final EnumProperty<FloraSpecies> REEDS = of(CATTAIL, PLUME_REED, SOFT_RUSH);
    public static final EnumProperty<FloraSpecies> WILD_SHRUB = of(ROUND, SPREADING, TWIGGY, BLOSSOMING);
    public static final EnumProperty<FloraSpecies> RIVER_WEED = of(RIBBON, WATER_FEATHER);
    public static final EnumProperty<FloraSpecies> TALL_RIVER_WEED = of(TALL_RIBBON);
    public static final EnumProperty<FloraSpecies> WATER_LILY = of(IN_BLOOM, PADS, BUDDING, GLOOM_LILY, GLOOM_PADS, VESTRA_LILY, VESTRA_PADS);

    private final String name = name().toLowerCase(Locale.ROOT);
    /** Of the outline, in sixteenths of a block; per half for a plant of two blocks. */
    final int height;

    FloraSpecies(int height) {
        this.height = height;
    }

    private static EnumProperty<FloraSpecies> of(FloraSpecies... plants) {
        return EnumProperty.create("species", FloraSpecies.class, plants);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
