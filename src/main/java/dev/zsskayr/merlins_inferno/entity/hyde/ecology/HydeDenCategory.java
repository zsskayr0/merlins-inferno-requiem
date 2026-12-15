package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.Locale;

/**
 * What kind of place a den is, which decides how it is fitted to the ground: rock shelters and exposed dens sit on
 * fairly level ground, cliffside dens need a rise behind them and open on a ledge up the face, caverns dig down from a
 * mouth at the surface into a chamber under the hill.
 */
public enum HydeDenCategory {
    ROCK_SHELTER, CLIFFSIDE, CAVERN, EXPOSED;

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public static HydeDenCategory of(String id) {
        for (HydeDenCategory c : values()) if (c.id().equals(id)) return c;
        return ROCK_SHELTER;
    }
}
