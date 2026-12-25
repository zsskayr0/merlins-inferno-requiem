package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A colour a Krandal may have somewhere: one of the wyverns' table, or one of the three first coats, which has in each
 * part the very colours that coat has there.
 */
public final class KrandalDye {
    /** The tail's fin goes with the plates, the gills with the webs. {@code common}: what is likelier there, by name. */
    public enum Part {
        HIDE("charcoal slate moss pine olive umber chestnut"), BANDS("jet charcoal pine umber midnight"), FLECKS("bone ash sage ivory sand"),
        PLATES("jet charcoal olive moss umber chestnut rust"), BELLY("ash sage bone silver tawny"), WEBS("plum wine olive rosewood rust"),
        CLAWS("umber bone charcoal"), EYES("amber_eyes gold_eyes ember_eyes green_eyes silver_eyes");
        private final List<String> common;
        Part(String common) { this.common = List.of(common.split(" ")); }
    }

    private static final List<KrandalDye> BODY = natural(WyvernDye.Part.BODY), EYES = natural(WyvernDye.Part.EYES);
    private static final Map<KrandalVariant, KrandalDye> FIRST = new EnumMap<>(KrandalVariant.class);
    static { for (KrandalVariant coat : KrandalVariant.values()) FIRST.put(coat, new KrandalDye(coat.ordinal(), null, 0, coat)); }

    private final int at, rgb;
    private final WyvernDye dye;
    /** The first coat it is, or null. */
    public final KrandalVariant first;

    private KrandalDye(int at, WyvernDye dye, int rgb, KrandalVariant first) {
        this.at = at;
        this.dye = dye;
        this.rgb = rgb;
        this.first = first;
    }
    private static List<KrandalDye> natural(WyvernDye.Part part) {
        List<KrandalDye> all = new ArrayList<>();
        for (WyvernDye dye : WyvernDye.of(part)) all.add(new KrandalDye(all.size(), dye, dye.colour(part), null));
        return List.copyOf(all);
    }

    public String id() { return first == null ? dye.id() : first.id(); }
    public String translationKey() { return first == null ? dye.translationKey() : first.translationKey(); }
    public boolean rare() { return first == null && dye.rare(); }
    public boolean common(Part part) { return first == null && part.common.contains(dye.id()); }
    public int colour(Part part) { return first == null ? rgb : first.colour(part); }
    double[] lab(Part part) { return Oklab.of(colour(part)); }

    /** Of two genes, whether it is the one to show there: what is common there, then the other natural colours, the first coats and the rare ones. */
    public boolean covers(KrandalDye other, Part part) { return rank(part) <= other.rank(part); }
    private int rank(Part part) { return at + (first != null ? 200 : common(part) ? 0 : rare() ? 300 : 100); }

    public static KrandalDye of(KrandalVariant coat) { return FIRST.get(coat); }
    /** The table's colours for a part, without the first coats. */
    public static List<KrandalDye> of(Part part) { return part == Part.EYES ? EYES : BODY; }
    /** By name, or null. */
    static KrandalDye byId(Part part, String id) {
        for (KrandalDye dye : of(part)) if (dye.id().equals(id)) return dye;
        for (KrandalDye dye : FIRST.values()) if (dye.id().equals(id)) return dye;
        return null;
    }
}
