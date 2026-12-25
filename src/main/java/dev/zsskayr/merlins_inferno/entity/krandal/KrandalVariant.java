package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye.Part;
import java.util.Locale;

/**
 * The three coats there were first. Each is still met whole, and all the others come from one of them: they keep about
 * its colours, part by part. One rig and one animation library for all; only the texture changes.
 */
public enum KrandalVariant {
    BLIGHT(0x2b2c32, 0x282930, 0xa49696, 0x1a1b21, 0x4c4e52, 0x5c4150, 0x6c5747, 0xe99855),
    MIRE(0x434f3c, 0x2b372c, 0xccbd80, 0x3a4229, 0x616c5a, 0x70613d, 0x766644, 0xdeb43d),
    TERRACOTTA(0x5e4034, 0x5b3d33, 0xbf8461, 0x6f3f33, 0x97745a, 0x7b4a3e, 0x6f523d, 0x8bc2ac);

    private static final KrandalVariant[] ALL = values();
    private final int[] colours;

    KrandalVariant(int... colours) { this.colours = colours; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "phenotype.merlins_inferno.krandal." + id(); }
    /** The middle of its colours there. */
    public int colour(Part part) { return colours[part.ordinal()]; }
    /** The markings it wears: the Mire's are banded, the Terracotta's layered, and the Blight has those. */
    public KrandalVariant markings() { return this == MIRE ? MIRE : TERRACOTTA; }

    public static KrandalVariant fromId(String id) {
        for (KrandalVariant variant : ALL) if (variant.id().equals(id)) return variant;
        return BLIGHT;
    }
}
