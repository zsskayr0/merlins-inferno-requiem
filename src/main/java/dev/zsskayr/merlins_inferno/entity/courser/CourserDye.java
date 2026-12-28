package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A colour a Courser may have somewhere: one of the wyverns' table, or the one a breed was drawn in, which has in each
 * part the very colours that coat has there.
 */
public final class CourserDye {
    /** The claws and what the feathers end in go with the feathers. {@code common}: what is likelier there, by name. */
    public enum Part {
        COAT("umber chestnut tawny slate sand ash charcoal copper"), BELLY("bone sand ivory ash silver tawny"), FEATHERS("moss olive pine umber charcoal rust slate steel wine storm"),
        HORNS("bone ivory sand ash umber"), EYES("amber_eyes gold_eyes green_eyes blue_eyes silver_eyes");
        private final List<String> common;
        Part(String common) { this.common = List.of(common.split(" ")); }
    }

    private static final List<CourserDye> BODY = natural(WyvernDye.Part.BODY), EYES = natural(WyvernDye.Part.EYES);
    private static final Map<CourserKind, CourserDye> FIRST = new EnumMap<>(CourserKind.class);
    static { for (CourserKind coat : CourserKind.values()) FIRST.put(coat, new CourserDye(coat.ordinal(), null, 0, coat)); }

    private final int at, rgb;
    private final WyvernDye dye;
    /** The first coat it is, or null. */
    public final CourserKind first;

    private CourserDye(int at, WyvernDye dye, int rgb, CourserKind first) {
        this.at = at;
        this.dye = dye;
        this.rgb = rgb;
        this.first = first;
    }
    private static List<CourserDye> natural(WyvernDye.Part part) {
        List<CourserDye> all = new ArrayList<>();
        for (WyvernDye dye : WyvernDye.of(part)) all.add(new CourserDye(all.size(), dye, dye.colour(part), null));
        return List.copyOf(all);
    }

    public String id() { return first == null ? dye.id() : first.id(); }
    public String translationKey() { return first == null ? dye.translationKey() : first.translationKey(); }
    public boolean rare() { return first == null && dye.rare(); }
    public boolean common(Part part) { return first == null && part.common.contains(dye.id()); }
    public int colour(Part part) { return first == null ? rgb : first.colour(part); }
    /** What feathers of it end in: the same, lighter. */
    public int tips() {
        if (first != null) return first.tips();
        double[] c = Oklab.rgb(new double[]{Math.min(.92, Oklab.of(rgb)[0] + .16), Oklab.of(rgb)[1] * .9, Oklab.of(rgb)[2] * .9 + .012});
        int out = 0;
        for (double v : c) out = out << 8 | (int) Math.round(Math.clamp(v, 0, 1) * 255);
        return out;
    }
    double[] lab(Part part) { return Oklab.of(colour(part)); }

    /** Of two genes, whether it is the one to show there: what is common there, then the other natural colours, the first coats and the rare ones. */
    public boolean covers(CourserDye other, Part part) { return rank(part) <= other.rank(part); }
    private int rank(Part part) { return at + (first != null ? 200 : common(part) ? 0 : rare() ? 300 : 100); }

    public static CourserDye of(CourserKind coat) { return FIRST.get(coat); }
    /** The table's colours for a part, without the first coats. */
    public static List<CourserDye> of(Part part) { return part == Part.EYES ? EYES : BODY; }
    /** The colour of the cloth for what {@link CourserEntity#callCoat} says. */
    public static int cloth(String coat) {
        CourserDye dye = byId(Part.COAT, coat.substring(coat.indexOf('/') + 1));
        return dye == null ? CourserKind.SPRING.colour(Part.COAT) : dye.colour(Part.COAT);
    }
    /** By name, or null. */
    static CourserDye byId(Part part, String id) {
        for (CourserDye dye : of(part)) if (dye.id().equals(id)) return dye;
        for (CourserDye dye : FIRST.values()) if (dye.id().equals(id)) return dye;
        return null;
    }
}
