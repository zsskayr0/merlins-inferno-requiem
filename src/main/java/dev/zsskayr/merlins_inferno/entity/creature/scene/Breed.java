package dev.zsskayr.merlins_inferno.entity.creature.scene;

import dev.zsskayr.merlins_inferno.entity.creature.ties.Life;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.List;
import java.util.Locale;

/** A kind of animal as a scene has to know it: how large it is, what it moves by, and what it does with another of its own. */
public abstract class Breed {
    private final String id;
    /** Where its measures are, among the data of the mod. */
    public final String figures;
    /** The moves its scenes are made of; those it is seen from above in; and those that another one, of any kind, lies down against. */
    public final List<String> moves, prints, hulls;
    /** The days of life at which it was measured. */
    public final int[] days;
    /** The joints of its neck, from its root on. */
    public final String[] neck;

    protected Breed(String id, String figures, List<String> moves, List<String> prints, List<String> hulls, int[] days, String... neck) {
        this.id = id;
        this.figures = figures;
        this.moves = moves;
        this.prints = prints;
        this.hulls = hulls;
        this.days = days;
        this.neck = neck;
    }
    public final String id() { return id; }
    public static Breed of(String id) {
        return id.equals(CourserBreed.COURSER.id()) ? CourserBreed.COURSER : id.equals(HydeBreed.HYDE.id()) ? HydeBreed.HYDE : id.equals(KrandalBreed.KRANDAL.id()) ? KrandalBreed.KRANDAL : WyvernBreed.of(WyvernSpecies.valueOf(id.toUpperCase(Locale.ROOT)));
    }

    /** How much larger than its model it is. */
    public abstract double size(boolean female, double days);
    /** From its snout to the end of its tail, in blocks, as it was modelled. */
    public abstract double length();
    /** Days as its body counts them: many to begin with, and few when it is old. */
    abstract double clock(double days);
    public abstract double seconds(String clip);
    /** Blocks a second at the pace a gait is drawn for, as it was modelled. */
    abstract double pace(String gait);
    /** The day from which it takes part in what the grown ones do; before that it has scenes of its own. */
    public double grows() { return days[0]; }
    /** The day up to which it has those with its parents; 0 for a kind that has none. */
    public double leaves() { return 0; }
    /** The day from which it has them. */
    public double starts() { return 0; }
    /** What there is to tell of a lesson: of the one that gave it, and of the one that had it. */
    Life.Event taught() { return Life.Event.TAUGHT; }
    Life.Event learned() { return Life.Event.LEARNED; }
    /** How one of an age goes: the clip of it, the strides in one round of that and how long it takes, and the blocks that a stride takes it, as it was modelled. */
    public record Gait(String clip, int strides, double seconds, double far) {}
    /** Null for one that goes as the grown ones do. */
    public Gait gait(String gait, double days) { return null; }
    /** The clip that one of an age has for a move. */
    public String called(String move, double days) { return move; }
    public final String plays(String move, double days) {
        Gait own = gait(move, days);
        return own == null ? called(move, days) : own.clip;
    }
    /** The same at an age, and how many times faster than drawn it goes through a gait when it takes its time: the young take small steps, and many. */
    double pace(String gait, double days) {
        Gait own = gait(gait, days);
        return own == null ? pace(gait) : own.far / seconds(gait);
    }
    double often(String gait, double days) {
        Gait own = gait(gait, days);
        return own == null ? 1 : own.strides / own.seconds * seconds(gait);
    }
    /** Blocks from where it stands to where its body turns, as it was modelled. */
    public abstract double ahead();
    /** How far in from its chest and its hips its belly begins, in blocks. */
    double inset() { return 0; }
    /** The move it goes down on its haunches in before it lies down; null for one that just lies down. */
    String sits() { return null; }
    /** How near the middle of one of this size may come to the middle of another as it goes by, in blocks. */
    double girth(double scale) { return 1.5; }
    /** How much longer than others it takes over a turn or a few steps aside, and how much faster than its gait is drawn for it walks up to another. */
    double heavy(double scale) { return 1; }
    double brisk() { return 1; }
    /** How rough the ground may be under it: 1 for one that takes a block in its stride. */
    double rough(double scale) { return 1; }
    /** How many ninths of its length, from its snout on, may come up to another: one with a short neck goes there breast and all. */
    int nears() { return 0; }
    /** Two of them have a way of their own to become a couple. */
    boolean courts() { return false; }
    abstract Stage plan(Scene scene, Scene.Cast cast);

    public static boolean lies(String move) {
        return move.contains("lie") || move.contains("sleep") || move.startsWith("curl") || move.startsWith("roll") || move.startsWith("side") || move.startsWith("doze") || move.startsWith("wake");
    }
}
