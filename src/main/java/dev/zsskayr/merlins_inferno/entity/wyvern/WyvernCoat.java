package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The colours of one wyvern: two genes for each part of its body, one from each parent, of which the dominant shows.
 * Written {@code solstice.charcoal-umber.ash.wine.bone.jet.ember_eyes}: its species, then each of its parts with what
 * shows and, when it is another, what it carries; and after them its {@link Melanin}, when it has any such gene.
 */
public final class WyvernCoat implements Coat {
    private static final List<Part> SIX = List.of(Part.BODY, Part.BELLY, Part.MEMBRANE, Part.HORN, Part.MARKS, Part.EYES), SEVEN = List.of(Part.values());
    private static final Map<String, WyvernCoat> READ = new HashMap<>();

    public final WyvernSpecies species;
    public final Melanin melanin;
    private final WyvernDye[] shown = new WyvernDye[Part.values().length], carried = new WyvernDye[Part.values().length];
    private final String id, look;

    /** Two genes for each of its parts, in their order. */
    WyvernCoat(WyvernSpecies species, WyvernDye[][] genes, Melanin melanin) {
        this.species = species;
        this.melanin = melanin;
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
        id = all.append(melanin.text()).toString();
        look = seen.append(pigment().look()).toString();
    }

    /** Where a species has colour of its own to choose; only the Tempest's tail is stained. */
    public static List<Part> parts(WyvernSpecies species) { return species == WyvernSpecies.TEMPEST ? SEVEN : SIX; }

    public String id() { return id; }
    /** What of it can be seen, without its species: two with the same one look the same. */
    public String look() { return look; }
    @Override public Melanin melanin() { return melanin; }
    @Override public List<Hidden> hides() {
        List<Hidden> all = new ArrayList<>();
        for (Part part : parts(species)) Coat.hide(all, pigment(), hidden(part, shown(part)), hidden(part, carried(part)));
        return all;
    }
    private static Hidden hidden(Part part, WyvernDye dye) { return new Hidden("part.merlins_inferno.wyvern." + part.name().toLowerCase(java.util.Locale.ROOT), dye.translationKey(), dye.colour(part)); }
    public WyvernDye shown(Part part) { return shown[part.ordinal()]; }
    public WyvernDye carried(Part part) { return carried[part.ordinal()]; }
    /** The coat of before the regions that it is all of, as &lt;species&gt;/&lt;name&gt;, or null. */
    public String old() {
        WyvernDye body = shown(Part.BODY);
        for (Part part : parts(species)) if (shown(part) != body) return null;
        return body.old;
    }
    /** It is called by the colour of its body, or by having none or only black. */
    public String translationKey() { return pigment() == Pigment.OWN ? shown(Part.BODY).translationKey() : pigment().translationKey(); }

    /** The same with this part of another colour, of which it carries nothing else. */
    public WyvernCoat with(Part part, WyvernDye dye) { return with(part, dye, melanin); }
    public WyvernCoat with(Melanin melanin) { return with(null, null, melanin); }
    private WyvernCoat with(Part part, WyvernDye dye, Melanin melanin) {
        List<Part> parts = parts(species);
        WyvernDye[][] genes = new WyvernDye[parts.size()][];
        for (int i = 0; i < genes.length; i++) genes[i] = parts.get(i) == part ? new WyvernDye[]{dye, dye} : new WyvernDye[]{shown(parts.get(i)), carried(parts.get(i))};
        return new WyvernCoat(species, genes, melanin);
    }

    /** How often a part takes after neither. */
    private static final double CHANGES = .015;
    /** Of each part, one gene from either; now and then one that neither has. */
    public static WyvernCoat young(WyvernCoat mother, WyvernCoat father, net.minecraft.util.RandomSource random) {
        List<Part> parts = parts(mother.species);
        WyvernDye[][] genes = new WyvernDye[parts.size()][];
        for (int i = 0; i < genes.length; i++) {
            Part part = parts.get(i);
            genes[i] = new WyvernDye[]{random.nextBoolean() ? mother.shown(part) : mother.carried(part), random.nextBoolean() ? father.shown(part) : father.carried(part)};
            if (random.nextDouble() < CHANGES) genes[i][random.nextInt(2)] = WyvernWild.any(mother.species, part, i == 0 ? null : genes[0][0].covers(genes[0][1]) ? genes[0][0] : genes[0][1], random);
        }
        return new WyvernCoat(mother.species, genes, Melanin.young(mother.melanin, father.melanin, random));
    }

    /** The colour of its eyes, which without melanin is that of the blood behind them. */
    public int eyes() {
        int own = shown(Part.EYES).colour(Part.EYES);
        if (pigment() != Pigment.ALBINO) return own;
        double[] c = Oklab.rgb(Pigment.ALBINO.of(Oklab.of(own), Pigment.Part.EYES));
        return (int) (c[0] * 255 + .5) << 16 | (int) (c[1] * 255 + .5) << 8 | (int) (c[2] * 255 + .5);
    }
    /** That colour as light, purer and as bright as it goes: the storm's charge glows in it. */
    public int neon() {
        int c = eyes(), r = c >> 16, g = c >> 8 & 255, b = c & 255, most = Math.max(r, Math.max(g, b)), wide = Math.max(1, most - Math.min(r, Math.min(g, b)));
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
        Melanin melanin = Melanin.after(id);
        if (melanin == null) return null;
        String[] words = Melanin.before(id).split("\\.", -1);
        if (words.length == 1) {
            WyvernDye old = WyvernDye.byId("old_" + words[0]);
            if (old == null) return null;
            WyvernSpecies species = species(old.old.substring(0, old.old.indexOf('/')));
            WyvernDye[][] genes = new WyvernDye[parts(species).size()][];
            java.util.Arrays.fill(genes, new WyvernDye[]{old, old});
            return new WyvernCoat(species, genes, melanin);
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
        return new WyvernCoat(species, genes, melanin);
    }
    private static WyvernSpecies species(String id) {
        for (WyvernSpecies one : WyvernSpecies.values()) if (one.id().equals(id)) return one;
        return null;
    }

    @Override public boolean equals(Object other) { return other instanceof WyvernCoat coat && coat.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return id; }
}
