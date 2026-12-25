package dev.zsskayr.merlins_inferno.entity.creature.individuality;

import java.util.Locale;

/**
 * The word a creature's temperament is shown by. The five personalities, and three more that only the scales can tell. It is a
 * name and nothing else: what the creature does comes from its {@link Personality}, or from its scales where it has them.
 */
public enum TemperWord {
    BOLD, CALM, AGGRESSIVE, CAUTIOUS, CURIOUS, PROTECTIVE, INDEPENDENT, PLAYFUL;

    /** Permanent id, saved and synced. */
    public String id() { return name().toLowerCase(Locale.ROOT); }

    public String translationKey() { return "personality.merlins_inferno." + id(); }

    public static TemperWord of(Personality its) {
        return switch (its) {
            case BOLD -> BOLD;
            case CALM -> CALM;
            case AGGRESSIVE -> AGGRESSIVE;
            case CAUTIOUS -> CAUTIOUS;
            case CURIOUS -> CURIOUS;
        };
    }

    public static TemperWord fromId(String id) {
        for (TemperWord w : values()) if (w.id().equals(id)) return w;
        return null;
    }
}
