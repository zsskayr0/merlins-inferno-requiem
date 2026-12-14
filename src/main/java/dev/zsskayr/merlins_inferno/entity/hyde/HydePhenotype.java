package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.Locale;

/** Expressed coat only. No spawn weights, ancestry, attributes or breeding rules. */
public enum HydePhenotype {
    BASALT("basalt"), QUARTZ("quartz"), CARMITE("carmite");

    private final String id;

    HydePhenotype(String id) { this.id = id; }

    public String id() { return id; }

    public static HydePhenotype fromId(String value) {
        return switch (canonicalId(value)) {
            case "quartz" -> QUARTZ;
            case "carmite" -> CARMITE;
            default -> BASALT;
        };
    }

    /** Preserve unknown nonempty save IDs for a future reader. Rendering has its own fallback. */
    public static String canonicalId(String value) {
        if (value == null || value.isBlank()) return BASALT.id;
        return switch (value.strip().toLowerCase(Locale.ROOT)) {
            case "basalt" -> BASALT.id;
            case "ashen", "quartz" -> QUARTZ.id;
            case "fawn", "carmite" -> CARMITE.id;
            default -> value;
        };
    }
}
