package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye.Part;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.RandomSource;

/**
 * The colours of one Krandal: two genes for its markings and two for each part of it, of which the dominant shows.
 * Written {@code mire-terracotta.slate-moss.pine...}: whose markings it has, then each part with what shows and, when it is
 * another, what it carries. One of the first three coats, whole, is that coat's name alone. After either comes its
 * {@link Melanin}, when it has any such gene.
 */
public final class KrandalCoat implements Coat {
    private static final Part[] PARTS = Part.values();
    private static final Map<String, KrandalCoat> READ = new HashMap<>();

    /** Whose markings: the Mire's or the Terracotta's. */
    public final KrandalVariant markings, carriedMarkings;
    public final Melanin melanin;
    private final KrandalDye[] shown = new KrandalDye[PARTS.length], carried = new KrandalDye[PARTS.length];
    private final String id, look;

    KrandalCoat(KrandalVariant a, KrandalVariant b, KrandalDye[][] genes, Melanin melanin) {
        this.melanin = melanin;
        markings = a.compareTo(b) <= 0 ? a : b;
        carriedMarkings = markings == a ? b : a;
        StringBuilder all = new StringBuilder(markings.id()), seen = new StringBuilder(markings.id());
        if (carriedMarkings != markings) all.append('-').append(carriedMarkings.id());
        KrandalVariant one = genes[0][0].first;
        boolean whole = one != null && markings == one.markings() && carriedMarkings == markings;
        for (int i = 0; i < PARTS.length; i++) {
            boolean first = genes[i][0].covers(genes[i][1], PARTS[i]);
            shown[i] = genes[i][first ? 0 : 1];
            carried[i] = genes[i][first ? 1 : 0];
            whole &= shown[i].first == one && carried[i].first == one;
            all.append('.').append(shown[i].id());
            if (carried[i] != shown[i]) all.append('-').append(carried[i].id());
            seen.append('.').append(shown[i].id());
        }
        id = (whole ? one.id() : all.toString()) + melanin.text();
        look = seen.append(pigment().look()).toString();
    }

    /** One of the first three coats, whole. */
    public static KrandalCoat of(KrandalVariant coat) {
        KrandalDye[][] genes = new KrandalDye[PARTS.length][];
        java.util.Arrays.fill(genes, new KrandalDye[]{KrandalDye.of(coat), KrandalDye.of(coat)});
        return new KrandalCoat(coat.markings(), coat.markings(), genes, Melanin.NONE);
    }

    public String id() { return id; }
    /** What of it can be seen: two with the same one look the same. */
    public String look() { return look; }
    @Override public Melanin melanin() { return melanin; }
    @Override public List<Hidden> hides() {
        List<Hidden> all = new ArrayList<>();
        for (Part part : PARTS) Coat.hide(all, pigment(), hidden(part, shown(part)), hidden(part, carried(part)));
        Coat.hide(all, pigment(), hidden(markings), hidden(carriedMarkings));
        return all;
    }
    private static Hidden hidden(Part part, KrandalDye dye) { return new Hidden("part.merlins_inferno.krandal." + part.name().toLowerCase(Locale.ROOT), dye.translationKey(), dye.colour(part)); }
    private static Hidden hidden(KrandalVariant markings) { return new Hidden("part.merlins_inferno.krandal.markings", "markings.merlins_inferno." + markings.id(), -1); }
    public KrandalDye shown(Part part) { return shown[part.ordinal()]; }
    public KrandalDye carried(Part part) { return carried[part.ordinal()]; }
    /** The first coat that it looks in all as, or null. */
    public KrandalVariant first() {
        KrandalVariant one = shown[0].first;
        if (one == null || markings != one.markings()) return null;
        for (KrandalDye dye : shown) if (dye.first != one) return null;
        return one;
    }
    /** It is called by the colour of its hide, or by having none or only black; its banners are of the hide it would have. */
    public String translationKey() { return pigment() == Pigment.OWN ? shown(Part.HIDE).translationKey() : pigment().translationKey(); }
    public String cloth() { return shown(Part.HIDE).id(); }

    /** The same with this part of another colour, of which it carries nothing else; likewise for its markings. */
    public KrandalCoat with(Part part, KrandalDye dye) {
        KrandalDye[][] genes = genes();
        genes[part.ordinal()] = new KrandalDye[]{dye, dye};
        return new KrandalCoat(markings, carriedMarkings, genes, melanin);
    }
    public KrandalCoat with(KrandalVariant markings) { return new KrandalCoat(markings.markings(), markings.markings(), genes(), melanin); }
    public KrandalCoat with(Melanin melanin) { return new KrandalCoat(markings, carriedMarkings, genes(), melanin); }
    private KrandalDye[][] genes() {
        KrandalDye[][] genes = new KrandalDye[PARTS.length][];
        for (int i = 0; i < genes.length; i++) genes[i] = new KrandalDye[]{shown[i], carried[i]};
        return genes;
    }

    /** How often a part takes after neither. */
    private static final double CHANGES = .015;
    /** Of its markings and of each part, one gene from either; now and then one that neither has. */
    public static KrandalCoat young(KrandalCoat mother, KrandalCoat father, RandomSource random) {
        KrandalCoat stray = KrandalWild.roll(random);
        KrandalDye[][] genes = new KrandalDye[PARTS.length][];
        for (int i = 0; i < genes.length; i++) {
            genes[i] = new KrandalDye[]{random.nextBoolean() ? mother.shown[i] : mother.carried[i], random.nextBoolean() ? father.shown[i] : father.carried[i]};
            if (random.nextDouble() < CHANGES) genes[i][random.nextInt(2)] = stray.shown[i];
        }
        return new KrandalCoat(random.nextBoolean() ? mother.markings : mother.carriedMarkings, random.nextBoolean() ? father.markings : father.carriedMarkings, genes,
                Melanin.young(mother.melanin, father.melanin, random));
    }

    /** One written as {@link #id}, or null. The name of a hide's colour alone is one that has it, always the same. */
    public static synchronized KrandalCoat read(String id) {
        if (READ.size() > 512) READ.clear();
        return READ.computeIfAbsent(id, KrandalCoat::parse);
    }
    /** Whatever it says, a coat. */
    public static KrandalCoat byId(String id) {
        KrandalCoat coat = read(id);
        return coat == null ? of(KrandalVariant.BLIGHT) : coat;
    }
    private static KrandalCoat parse(String written) {
        Melanin melanin = Melanin.after(written);
        KrandalCoat coat = melanin == null ? null : colours(Melanin.before(written));
        return coat == null ? null : coat.with(melanin);
    }
    private static KrandalCoat colours(String id) {
        String[] words = id.split("\\.", -1);
        if (words.length == 1) {
            KrandalDye hide = KrandalDye.byId(Part.HIDE, id);
            return hide == null ? null : hide.first != null ? of(hide.first) : KrandalWild.with(hide, RandomSource.create(id.hashCode()));
        }
        String[] drawn = words[0].split("-", -1);
        KrandalVariant a = markings(drawn[0]), b = drawn.length == 1 ? a : markings(drawn[1]);
        if (a == null || b == null || drawn.length > 2 || words.length != PARTS.length + 1) return null;
        KrandalDye[][] genes = new KrandalDye[PARTS.length][];
        for (int i = 0; i < genes.length; i++) {
            String[] pair = words[i + 1].split("-", -1);
            KrandalDye top = KrandalDye.byId(PARTS[i], pair[0]), under = pair.length == 1 ? top : KrandalDye.byId(PARTS[i], pair[1]);
            if (top == null || under == null || pair.length > 2) return null;
            genes[i] = new KrandalDye[]{top, under};
        }
        return new KrandalCoat(a, b, genes, Melanin.NONE);
    }
    private static KrandalVariant markings(String id) {
        return id.equals("mire") ? KrandalVariant.MIRE : id.equals("terracotta") ? KrandalVariant.TERRACOTTA : null;
    }

    @Override public boolean equals(Object other) { return other instanceof KrandalCoat it && it.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return id; }
}
