package dev.zsskayr.merlins_inferno.celestial;

import java.util.Locale;

/**
 * Where a named Celestial came from. Only {@link #PERSECUTION} angels have any bearing on the world's pursuit (and only the one
 * the pursuit sent, see {@link CelestialPursuit#isHunter}); an {@link #ALTAR} angel was called at a divine altar to be fought
 * again, and its fall never touches the world's state. A spawn egg or a command makes a {@code PERSECUTION} angel that hunts
 * nobody, as before.
 */
public enum AngelOrigin {
    PERSECUTION,
    ALTAR;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** The origin saved as {@link #id()}; anything unknown (or an angel saved before origins existed) is {@link #PERSECUTION}. */
    public static AngelOrigin byId(String id) {
        for (AngelOrigin origin : values()) {
            if (origin.id().equals(id)) {
                return origin;
            }
        }
        return PERSECUTION;
    }
}
