package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The colours of one wyvern: two genes for each part of its body, one from each parent, of which the dominant shows.
 * Written {@code solstice.charcoal-umber.ash.wine.bone.jet.ember_eyes}: its species, then each of its parts with what
 * shows and, when it is another, what it carries.
 */
public final class WyvernCoat {
    private static final List<Part> SIX = List.of(Part.BODY, Part.BELLY, Part.MEMBRANE, Part.HORN, Part.MARKS, Part.EYES), SEVEN = List.of(Part.values());
    private static final Map<String, WyvernCoat> READ = new HashMap<>();

    public final WyvernSpecies species;
    private final WyvernDye[] shown = new WyvernDye[Part.values().length], carried = new WyvernDye[Part.values().length];
    private final String id, look;

    /** Two genes for each of its parts, in their order. */
    WyvernCoat(WyvernSpecies species, WyvernDye[][] genes) {
        this.species = species;
        StringBuilder all = new StringBuilder(species.id()), seen = new StringBuilder();
        List<Part> parts = parts(species);
        for (int i = 0; i < parts.size(); i++) {
            WyvernDye a = genes[i][0], b = genes[i][1], top = a.covers(b) ? a : b, under = top == a ? b : a;
            shown[parts.get(i).ordinal()] = top;
            carried[parts.get(i).ordinal()] = under;
            all.append('.').append(top.id());
            if (under != top) all.append('-').append(under.id());
            seen.append(i == 0 ? "" : ".").append(top.id());
        }
        id = all.toString();
        look = seen.toString();
    }

    /** Where a species has colour of its own to choose; only the Tempest's tail is stained. */
    public static List<Part> parts(WyvernSpecies species) { return species == WyvernSpecies.TEMPEST ? SEVEN : SIX; }

    public String id() { return id; }
    /** What of it can be seen, without its species: two with the same one look the same. */
    public String look() { return look; }
    public WyvernDye shown(Part part) { return shown[part.ordinal()]; }
    public WyvernDye carried(Part part) { return carried[part.ordinal()]; }
    /** The coat of before the regions that it is all of, as &lt;species&gt;/&lt;name&gt;, or null. */
    public String old() {
        WyvernDye body = shown(Part.BODY);
        for (Part part : parts(species)) if (shown(part) != body) return null;
        return body.old;
    }
    /** It is called by the colour of its body. */
    public String translationKey() { return shown(Part.BODY).translationKey(); }

    /** The same with this part of another colour, of which it carries nothing else. */
    public WyvernCoat with(Part part, WyvernDye dye) {
        List<Part> parts = parts(species);
        WyvernDye[][] genes = new WyvernDye[parts.size()][];
        for (int i = 0; i < genes.length; i++) genes[i] = parts.get(i) == part ? new WyvernDye[]{dye, dye} : new WyvernDye[]{shown(parts.get(i)), carried(parts.get(i))};
        return new WyvernCoat(species, genes);
    }

    /** The colour of its eyes as light, purer and as bright as it goes: the storm's charge glows in it. */
    public int neon() {
        int c = shown(Part.EYES).colour(Part.EYES), r = c >> 16, g = c >> 8 & 255, b = c & 255, most = Math.max(r, Math.max(g, b)), wide = Math.max(1, most - Math.min(r, Math.min(g, b)));
        double pure = Math.min(1, 1.2 * wide / most) / wide;
        return lit(most - r, pure) << 16 | lit(most - g, pure) << 8 | lit(most - b, pure);
    }
    private static int lit(int short_, double pure) { return (int) (255 * (1 - short_ * pure) + .5); }

    /** One written as {@link #id}, or the name of one of the coats there were before the regions; null when it is neither. */
    public static synchronized WyvernCoat read(String id) {
        if (READ.size() > 512) READ.clear();
        return READ.computeIfAbsent(id, WyvernCoat::parse);
    }
    /** The plainest of a species, for one that has none. */
    public static WyvernCoat of(WyvernSpecies species) {
        return read(switch (species) {
            case SOLSTICE -> "sand";
            case TEMPEST -> "maple";
            case BOREAL -> "boreal.slate.ivory.midnight.bone.jet.blue_eyes";
            case VERDANT -> "verdant.pine.bone.rosewood.bone.moss.gold_eyes";
        });
    }
    /** Whatever it says, a coat. */
    public static WyvernCoat byId(String id) {
        WyvernCoat coat = read(id);
        return coat == null ? read("sand") : coat;
    }
    private static WyvernCoat parse(String id) {
        String[] words = id.split("\\.", -1);
        if (words.length == 1) {
            WyvernDye old = WyvernDye.byId("old_" + id);
            if (old == null) return null;
            WyvernSpecies species = species(old.old.substring(0, old.old.indexOf('/')));
            WyvernDye[][] genes = new WyvernDye[parts(species).size()][];
            java.util.Arrays.fill(genes, new WyvernDye[]{old, old});
            return new WyvernCoat(species, genes);
        }
        WyvernSpecies species = species(words[0]);
        if (species == null || words.length != parts(species).size() + 1) return null;
        WyvernDye[][] genes = new WyvernDye[words.length - 1][];
        for (int i = 0; i < genes.length; i++) {
            Part part = parts(species).get(i);
            String[] pair = words[i + 1].split("-", -1);
            WyvernDye a = WyvernDye.byId(pair[0]), b = pair.length == 1 ? a : WyvernDye.byId(pair[1]);
            if (pair.length > 2 || a == null || b == null || !a.fits(part) || !b.fits(part)) return null;
            genes[i] = new WyvernDye[]{a, b};
        }
        return new WyvernCoat(species, genes);
    }
    private static WyvernSpecies species(String id) {
        for (WyvernSpecies one : WyvernSpecies.values()) if (one.id().equals(id)) return one;
        return null;
    }

    @Override public boolean equals(Object other) { return other instanceof WyvernCoat coat && coat.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return id; }
}
