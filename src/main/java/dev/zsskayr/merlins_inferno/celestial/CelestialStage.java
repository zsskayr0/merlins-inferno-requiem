package dev.zsskayr.merlins_inferno.celestial;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The handoff's {@code currentTarget}: who the heavens send next, in order. It only ever moves forward. */
public enum CelestialStage implements StringRepresentable {
    /** Gevri'el, the Messenger. */
    GEVRIEL("gevriel"),
    /** Mîkha'el, the Unanswered. */
    MIKHAEL("mikhael"),
    /** Both have fallen: the heavens send no more named angels (the lesser ones are future content). */
    DONE("done");

    public static final Codec<CelestialStage> CODEC = StringRepresentable.fromEnum(CelestialStage::values);

    private final String name;

    CelestialStage(String name) {
        this.name = name;
    }

    public boolean isNamed() {
        return this != DONE;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
