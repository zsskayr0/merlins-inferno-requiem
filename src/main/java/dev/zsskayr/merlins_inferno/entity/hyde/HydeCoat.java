package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.Part;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.Tone;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.util.RandomSource;

/**
 * The colours of one Hyde: two genes for its coat and two for each part, one from each parent, of which the earlier in the
 * table shows; and how much lighter or darker than its kind it is. Written {@code umber-dun.01.2.1.-35}: the coat and the
 * one it carries, the roles of belly, muzzle and paws in the same way, and its shade in hundredths. One with nothing of
 * its own is its coat's name alone. After either comes its {@link Melanin}, when it has any such gene.
 */
public final class HydeCoat implements Coat {
    private static final Part[] PARTS = Part.values();
    private static final int[] ROLES = {40, 38, 22};
    private static final Map<String, HydeCoat> READ = new HashMap<>();

    public final HydePhenotype coat, carried;
    /** From -100, darkest, to 100. */
    public final int shade;
    public final Melanin melanin;
    private final int[] shown = new int[PARTS.length], under = new int[PARTS.length];
    private final String id, look;

    private HydeCoat(HydePhenotype a, HydePhenotype b, int[][] roles, int shade, Melanin melanin) {
        this.melanin = melanin;
        coat = a.compareTo(b) <= 0 ? a : b;
        carried = coat == a ? b : a;
        this.shade = Math.clamp(shade, -100, 100);
        StringBuilder all = new StringBuilder(coat.id()), seen = new StringBuilder(coat.id());
        if (carried != coat) all.append('-').append(carried.id());
        boolean plain = carried == coat && this.shade == 0;
        int[] own = roles(coat);
        for (int i = 0; i < PARTS.length; i++) {
            shown[i] = Math.min(roles[i][0], roles[i][1]);
            under[i] = Math.max(roles[i][0], roles[i][1]);
            plain &= shown[i] == own[i] && under[i] == own[i];
            all.append('.').append(shown[i]);
            if (under[i] != shown[i]) all.append(under[i]);
            seen.append('.').append(shown[i]);
        }
        id = (plain ? coat.id() : all.append('.').append(this.shade).toString()) + melanin.text();
        look = seen.append('.').append(this.shade).append(pigment().look()).toString();
    }
    private static int[] roles(HydePhenotype coat) { return coat.first == null ? new int[PARTS.length] : coat.first; }

    /** The plainest of that coat: for the three there were first, just as they were. */
    public static HydeCoat of(HydePhenotype coat) {
        int[] own = roles(coat);
        return new HydeCoat(coat, coat, new int[][]{{own[0], own[0]}, {own[1], own[1]}, {own[2], own[2]}}, 0, Melanin.NONE);
    }

    public String id() { return id; }
    /** What of it can be seen: two with the same one look the same. */
    public String look() { return look; }
    @Override public Melanin melanin() { return melanin; }
    /** Of a part it is a role that is handed on, told as what it would be in this coat. */
    @Override public List<Hidden> hides() {
        List<Hidden> all = new ArrayList<>();
        Coat.hide(all, pigment(), hidden(coat), hidden(carried));
        for (Part part : PARTS) Coat.hide(all, pigment(), hidden(part, shown(part)), hidden(part, carried(part)));
        return all;
    }
    private static Hidden hidden(HydePhenotype coat) { return new Hidden("part.merlins_inferno.hyde.coat", coat.translationKey(), coat.tone(2)); }
    private Hidden hidden(Part part, int role) {
        Tone tone = coat.of(part).get(role);
        return new Hidden("part.merlins_inferno.hyde." + part.name().toLowerCase(Locale.ROOT), "dye.merlins_inferno." + tone.name().toLowerCase(Locale.ROOT), tone.rgb());
    }
    /** It is called by its coat, or by having no colour or only black. */
    public String translationKey() { return pigment() == Pigment.OWN ? coat.translationKey() : pigment().translationKey(); }
    /** The role of a part's tone among its coat's three. */
    public int shown(Part part) { return shown[part.ordinal()]; }
    public int carried(Part part) { return under[part.ordinal()]; }
    public Tone tone(Part part) { return coat.of(part).get(shown(part)); }
    /** One of the three coats there were first has that part as this one has it. */
    public boolean asFirst(Part part) { return coat.first != null && coat.first[part.ordinal()] == shown(part); }
    /** Its colours are in all those of one of those three. */
    public boolean first() { return coat.first != null && shade == 0 && Arrays.equals(coat.first, shown); }

    /** A colour, in OKLab, on one of that shade, from -1 to 1: lighter and a little warmer, or darker and colder. */
    public static double[] tint(double[] c, double shade) {
        double by = shade * .05;
        return new double[]{Math.clamp(c[0] + by * (.4 + c[0]), 0, .97), c[1], c[2] + by * .12};
    }

    /** The same with another coat, of which it carries nothing else; likewise for the others. */
    public HydeCoat with(HydePhenotype other) { return new HydeCoat(other, other, genes(), shade, melanin); }
    public HydeCoat with(Part part, int role) {
        int[][] genes = genes();
        genes[part.ordinal()] = new int[]{role, role};
        return new HydeCoat(coat, carried, genes, shade, melanin);
    }
    public HydeCoat with(int shade) { return new HydeCoat(coat, carried, genes(), shade, melanin); }
    public HydeCoat with(Melanin melanin) { return new HydeCoat(coat, carried, genes(), shade, melanin); }
    private int[][] genes() {
        int[][] genes = new int[PARTS.length][];
        for (int i = 0; i < genes.length; i++) genes[i] = new int[]{shown[i], under[i]};
        return genes;
    }

    /** One born in the wild, where each coat is as likely as {@code weights} say, in the table's order. Half of those of the first three coats are just as they were. */
    public static HydeCoat wild(int[] weights, RandomSource random) { return colours(weights, random).with(Melanin.wild(random)); }
    private static HydeCoat colours(int[] weights, RandomSource random) {
        HydePhenotype[] all = HydePhenotype.values();
        HydePhenotype coat = all[pick(weights, 0, random)];
        if (coat.first != null && random.nextBoolean()) return of(coat);
        HydePhenotype carried = random.nextBoolean() ? coat : all[pick(weights, coat.ordinal(), random)];
        int[][] roles = new int[PARTS.length][];
        for (int i = 0; i < roles.length; i++) {
            int role = pick(ROLES, 0, random);
            roles[i] = new int[]{role, random.nextBoolean() ? role : role + random.nextInt(ROLES.length - role)};
        }
        return new HydeCoat(coat, carried, roles, (int) Math.round((random.nextDouble() + random.nextDouble() - 1) * 100), Melanin.NONE);
    }
    /** One of these weights, from {@code from} on; even among them when they are all nothing. */
    private static int pick(int[] weights, int from, RandomSource random) {
        int total = 0;
        for (int i = from; i < weights.length; i++) total += Math.max(0, weights[i]);
        if (total == 0) return from + random.nextInt(weights.length - from);
        int left = random.nextInt(total);
        for (int i = from; i < weights.length; i++) if ((left -= Math.max(0, weights[i])) < 0) return i;
        return from;
    }

    /** Of each pair of genes, one of the mother's and one of the father's; its shade about halfway between theirs. */
    public static HydeCoat young(HydeCoat mother, HydeCoat father, RandomSource random) {
        int[][] roles = new int[PARTS.length][];
        HydePhenotype a = random.nextBoolean() ? mother.coat : mother.carried, b = random.nextBoolean() ? father.coat : father.carried;
        for (int i = 0; i < roles.length; i++)
            roles[i] = new int[]{random.nextBoolean() ? mother.shown[i] : mother.under[i], random.nextBoolean() ? father.shown[i] : father.under[i]};
        HydeCoat even = new HydeCoat(a, b, roles, 0, Melanin.young(mother.melanin, father.melanin, random));
        if (even.first() && mother.shade == 0 && father.shade == 0) return even;
        return even.with((int) Math.round((mother.shade + father.shade) / 2.0 + (random.nextDouble() - .5) * 60));
    }

    /** One written as {@link #id}, or null. */
    public static synchronized HydeCoat read(String id) {
        if (READ.size() > 512) READ.clear();
        return READ.computeIfAbsent(id, HydeCoat::parse);
    }
    /** Whatever it says, a coat. */
    public static HydeCoat byId(String id) {
        HydeCoat coat = read(HydePhenotype.canonicalId(id));
        return coat == null ? of(HydePhenotype.BASALT) : coat;
    }
    private static HydeCoat parse(String written) {
        Melanin melanin = Melanin.after(written);
        HydeCoat coat = melanin == null ? null : colours(Melanin.before(written));
        return coat == null ? null : coat.with(melanin);
    }
    private static HydeCoat colours(String id) {
        String[] words = id.split("\\.", -1), coats = words[0].split("-", -1);
        HydePhenotype a = HydePhenotype.byId(coats[0]), b = coats.length == 1 ? a : HydePhenotype.byId(coats[1]);
        if (a == null || b == null || coats.length > 2) return null;
        if (words.length == 1) return coats.length == 1 ? of(a) : null;
        if (words.length != PARTS.length + 2 || !words[PARTS.length + 1].matches("-?\\d{1,3}")) return null;
        int[][] roles = new int[PARTS.length][];
        for (int i = 0; i < roles.length; i++) {
            String pair = words[i + 1];
            if (!pair.matches("[0-2]{1,2}")) return null;
            roles[i] = new int[]{pair.charAt(0) - '0', pair.charAt(pair.length() - 1) - '0'};
        }
        return new HydeCoat(a, b, roles, Integer.parseInt(words[PARTS.length + 1]), Melanin.NONE);
    }

    @Override public boolean equals(Object other) { return other instanceof HydeCoat it && it.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return id; }
}
