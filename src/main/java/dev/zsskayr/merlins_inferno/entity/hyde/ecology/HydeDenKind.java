package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.Locale;

/** How big a den is. Each template belongs to one size; the structure JSON weighs the templates themselves. */
public enum HydeDenKind {
    SMALL, MEDIUM, LARGE;

    public String id() { return name().toLowerCase(Locale.ROOT); }

    /** Unknown ids, including the procedural kinds of older worlds, read as small. */
    public static HydeDenKind of(String id) {
        for (HydeDenKind k : values()) if (k.id().equals(id) || k.name().equals(id)) return k;
        return SMALL;
    }
}
