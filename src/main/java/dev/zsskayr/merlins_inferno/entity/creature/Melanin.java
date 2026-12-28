package dev.zsskayr.merlins_inferno.entity.creature;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * The two genes that take all of an animal's colours or drown them in black, of each of which it has two and that show only
 * when both are there: how many it has of the one that leaves it white, and of the one that leaves it black. Without
 * melanin there is no black either. Written after its coat, as {@code +a}, {@code +am} or {@code +aamm}; one that has
 * neither, as all had before there were any, has nothing written.
 */
public record Melanin(int white, int black) {
    public static final Melanin NONE = new Melanin(0, 0), ALBINO = new Melanin(2, 0), MELANISTIC = new Melanin(0, 2);
    /** Of the genes in the wild. About 6 in 100 carry either one, and 1 in 1,100 is born white, and as many black. */
    private static final double RARE = .03;

    public Pigment shown() { return white == 2 ? Pigment.ALBINO : black == 2 ? Pigment.MELANISTIC : Pigment.OWN; }

    /** What it carries of the two and does not show: two that do have young that do. */
    public List<Pigment> hides() {
        List<Pigment> all = new ArrayList<>();
        if (white > 0 && shown() != Pigment.ALBINO) all.add(Pigment.ALBINO);
        if (black > 0 && shown() != Pigment.MELANISTIC) all.add(Pigment.MELANISTIC);
        return all;
    }

    public static Melanin wild(RandomSource random) { return new Melanin(rare(random) + rare(random), rare(random) + rare(random)); }
    private static int rare(RandomSource random) { return random.nextDouble() < RARE ? 1 : 0; }
    /** Of each, one of the mother's and one of the father's. */
    public static Melanin young(Melanin mother, Melanin father, RandomSource random) {
        return new Melanin(one(mother.white, random) + one(father.white, random), one(mother.black, random) + one(father.black, random));
    }
    private static int one(int of, RandomSource random) { return random.nextInt(2) < of ? 1 : 0; }

    public String text() { return this.equals(NONE) ? "" : "+" + "a".repeat(white) + "m".repeat(black); }
    /** What is written after this coat, or null when it is nothing of the kind. */
    public static Melanin after(String coat) {
        int at = coat.indexOf('+');
        if (at < 0) return NONE;
        String genes = coat.substring(at + 1);
        int white = genes.indexOf('m') < 0 ? genes.length() : genes.indexOf('m');
        return genes.matches("(?=.)a{0,2}m{0,2}") ? new Melanin(white, genes.length() - white) : null;
    }
    /** The coat alone. */
    public static String before(String coat) { return coat.indexOf('+') < 0 ? coat : coat.substring(0, coat.indexOf('+')); }
}
