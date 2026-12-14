package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.Locale;

/** The four shelters a wild Hyde uses. Weights are design starting points, overridable in the structure JSON. */
public enum HydeDenKind {
    ROCK_SHELTER(45), CLIFFSIDE(30), CAVERN(20), EXPOSED(5);

    public final int defaultWeight;

    HydeDenKind(int weight) { this.defaultWeight = weight; }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static HydeDenKind of(String id) {
        for (HydeDenKind k : values()) if (k.id().equals(id) || k.name().equals(id)) return k;
        return ROCK_SHELTER;
    }
}
