package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye.Part;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.RandomSource;

/**
 * What one Courser looks like: two genes for its breed and two for each part of its colours, of which the dominant shows.
 * Written {@code winter-spring.slate-moss.bone...}: its breed, then each part with what shows and, when it is another, what it
 * carries. A breed in the coat it was drawn in, whole, is that breed's name alone. After either comes its {@link Melanin}, when it has any such gene.
 */
public final class CourserCoat implements Coat {
    private static final Part[] PARTS = Part.values();
    private static final Map<String, CourserCoat> READ = new HashMap<>();

    /** Its build, and the one it carries. */
    public final CourserKind breed, carriedBreed;
    public final Melanin melanin;
    private final CourserDye[] shown = new CourserDye[PARTS.length], carried = new CourserDye[PARTS.length];
    private final String id, look;

    CourserCoat(CourserKind a, CourserKind b, CourserDye[][] genes, Melanin melanin) {
        this.melanin = melanin;
        breed = a.compareTo(b) <= 0 ? a : b;
        carriedBreed = breed == a ? b : a;
        StringBuilder all = new StringBuilder(breed.id()), seen = new StringBuilder(breed.id());
        if (carriedBreed != breed) all.append('-').append(carriedBreed.id());
        CourserKind one = genes[0][0].first;
        boolean whole = one != null && breed == one && carriedBreed == breed;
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

    /** A breed in the coat it was drawn in. */
    public static CourserCoat of(CourserKind coat) {
        CourserDye[][] genes = new CourserDye[PARTS.length][];
        java.util.Arrays.fill(genes, new CourserDye[]{CourserDye.of(coat), CourserDye.of(coat)});
        return new CourserCoat(coat, coat, genes, Melanin.NONE);
    }

    public String id() { return id; }
    /** What of it can be seen: two with the same one look the same. */
    public String look() { return look; }
    @Override public Melanin melanin() { return melanin; }
    @Override public List<Hidden> hides() {
        List<Hidden> all = new ArrayList<>();
        for (Part part : PARTS) Coat.hide(all, pigment(), hidden(part, shown(part)), hidden(part, carried(part)));
        Coat.hide(all, pigment(), hidden(breed), hidden(carriedBreed));
        return all;
    }
    private static Hidden hidden(Part part, CourserDye dye) { return new Hidden("part.merlins_inferno.courser." + part.name().toLowerCase(Locale.ROOT), dye.translationKey(), dye.colour(part)); }
    private static Hidden hidden(CourserKind breed) { return new Hidden("part.merlins_inferno.courser.breed", breed.breedKey(), -1); }
    public CourserDye shown(Part part) { return shown[part.ordinal()]; }
    public CourserDye carried(Part part) { return carried[part.ordinal()]; }
    /** The first coat that it looks in all as, or null. */
    public CourserKind first() {
        CourserKind one = shown[0].first;
        if (one == null || breed != one) return null;
        for (CourserDye dye : shown) if (dye.first != one) return null;
        return one;
    }
    /** It is called by the colour of its coat, or by having none or only black; its banners are of the coat it would have. */
    public String translationKey() { return pigment() == Pigment.OWN ? shown(Part.COAT).translationKey() : pigment().translationKey(); }
    public String cloth() { return shown(Part.COAT).id(); }

    /** The same with this part of another colour, of which it carries nothing else; likewise for its breed. */
    public CourserCoat with(Part part, CourserDye dye) {
        CourserDye[][] genes = genes();
        genes[part.ordinal()] = new CourserDye[]{dye, dye};
        return new CourserCoat(breed, carriedBreed, genes, melanin);
    }
    public CourserCoat with(CourserKind breed) { return new CourserCoat(breed, breed, genes(), melanin); }
    public CourserCoat with(Melanin melanin) { return new CourserCoat(breed, carriedBreed, genes(), melanin); }
    private CourserDye[][] genes() {
        CourserDye[][] genes = new CourserDye[PARTS.length][];
        for (int i = 0; i < genes.length; i++) genes[i] = new CourserDye[]{shown[i], carried[i]};
        return genes;
    }

    /** How often a part takes after neither. */
    private static final double CHANGES = .015;
    /** Of its breed and of each part, one gene from either; now and then one that neither has. */
    public static CourserCoat young(CourserCoat mother, CourserCoat father, RandomSource random) {
        CourserCoat stray = CourserWild.roll(random);
        CourserDye[][] genes = new CourserDye[PARTS.length][];
        for (int i = 0; i < genes.length; i++) {
            genes[i] = new CourserDye[]{random.nextBoolean() ? mother.shown[i] : mother.carried[i], random.nextBoolean() ? father.shown[i] : father.carried[i]};
            if (random.nextDouble() < CHANGES) genes[i][random.nextInt(2)] = stray.shown[i];
        }
        return new CourserCoat(random.nextBoolean() ? mother.breed : mother.carriedBreed, random.nextBoolean() ? father.breed : father.carriedBreed, genes,
                Melanin.young(mother.melanin, father.melanin, random));
    }

    /** One written as {@link #id}, or null. The name of a colour alone is one with a coat of it, always the same. */
    public static synchronized CourserCoat read(String id) {
        if (READ.size() > 512) READ.clear();
        return READ.computeIfAbsent(id, CourserCoat::parse);
    }
    /** Whatever it says, a coat. */
    public static CourserCoat byId(String id) {
        CourserCoat coat = read(id);
        return coat == null ? of(CourserKind.SPRING) : coat;
    }
    private static CourserCoat parse(String written) {
        Melanin melanin = Melanin.after(written);
        CourserCoat coat = melanin == null ? null : colours(Melanin.before(written));
        return coat == null ? null : coat.with(melanin);
    }
    private static CourserCoat colours(String id) {
        String[] words = id.split("\\.", -1);
        if (words.length == 1) {
            CourserDye hide = CourserDye.byId(Part.COAT, id);
            return hide == null ? null : hide.first != null ? of(hide.first) : CourserWild.with(hide, RandomSource.create(id.hashCode()));
        }
        String[] drawn = words[0].split("-", -1);
        CourserKind a = breed(drawn[0]), b = drawn.length == 1 ? a : breed(drawn[1]);
        if (a == null || b == null || drawn.length > 2 || words.length != PARTS.length + 1) return null;
        CourserDye[][] genes = new CourserDye[PARTS.length][];
        for (int i = 0; i < genes.length; i++) {
            String[] pair = words[i + 1].split("-", -1);
            CourserDye top = CourserDye.byId(PARTS[i], pair[0]), under = pair.length == 1 ? top : CourserDye.byId(PARTS[i], pair[1]);
            if (top == null || under == null || pair.length > 2) return null;
            genes[i] = new CourserDye[]{top, under};
        }
        return new CourserCoat(a, b, genes, Melanin.NONE);
    }
    private static CourserKind breed(String id) { return CourserKind.byId(id); }

    @Override public boolean equals(Object other) { return other instanceof CourserCoat it && it.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return id; }
}
