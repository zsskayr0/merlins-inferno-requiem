package dev.zsskayr.merlins_inferno.entity.krandal;

import java.util.Locale;

/** The three coats. One rig and one animation library for all; only the texture changes. */
public enum KrandalVariant {
    BLIGHT, MIRE, TERRACOTTA;

    private static final KrandalVariant[] ALL = values();

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "phenotype.merlins_inferno.krandal." + id(); }

    public static KrandalVariant fromId(String id) {
        for (KrandalVariant variant : ALL) if (variant.id().equals(id)) return variant;
        return BLIGHT;
    }
    public static KrandalVariant pick(int roll) { return ALL[Math.floorMod(roll, ALL.length)]; }
}
