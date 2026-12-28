package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import net.minecraft.nbt.CompoundTag;

/**
 * What two mounts are to each other, whatever their kinds and whoever they belong to: how close they have grown, and what there is between them.
 * The two go up and down on their own, and together they make the one word it is told by. Pure, no game in it.
 *
 * <p>Time is the world's own, in ticks: a day is twenty minutes of it, and it goes on without their owners.
 */
public final class Tie {
    /** From here on the last three are what they are at odds by. */
    public enum Word {
        STRANGERS, WARY, FAMILIAR, FRIENDS, STRAINED, RIVALS, FEUDING;
        public boolean rivals() { return this == RIVALS || this == FEUDING; }
    }
    /** What puts one against the other. */
    public enum Cause { HOUSE, FOOD, JEALOUSY }

    public static final long DAY = CreatureBond.DAY;
    /** Looks at them in a day in which they are together all the time. */
    static final double MINUTES = DAY / 1200.0;
    /** Days together until they are friends: for two that keep to themselves, and for two that love company. */
    static final double SLOW = 8, QUICK = 5;
    /** Closeness at which they know each other, and under which two friends no longer are. */
    static final double KNOWN = .3, LOST = .7;
    /** Friction at which they are at odds, rivals, and at each other's throats; and how far under that it has to go to be over. */
    static final double STRAINS = 25, RIVALS = 50, FEUDS = 85, HOLDS = 12, FEUD_HOLDS = 25;
    /** The most friction there can be in a day, and up to where two that both want to rule one house get by that alone. */
    static final double DAILY = 15, HOUSE_MOST = 60;
    /** Friction a look: for the house, and for one's place at its owner's side. */
    static final double HOUSE = .7, JEALOUSY = .4;
    /** Friction that goes by itself: a look when nothing is the matter, and a day apart. */
    static final double SETTLES = .3, APART = 4;
    /** Days a fight or a game at each other's side is worth, and the most of that in a day. */
    static final double SIDE = .1, SIDE_MOST = .5;

    /** Days more until two friends are a couple: for two that keep to themselves, and for two that love company; and how much longer for close kin. */
    static final double SHY = 4, FOND = 2, KIN = 2;

    /** Days after which nothing more comes of it. */
    private static final int LONG = 60;

    private double closeness, friction, strained, sided, courted;
    private boolean friends;
    /** They grew up as one family, and they are a couple. */
    private boolean kin, mates;
    /** Their owner knows they are friends. */
    private boolean told;
    private Word word = Word.STRANGERS;
    private Cause cause;
    /** The day {@link #strained} and {@link #sided} are of, when it was last looked at, and the day of their last brawl. */
    private long day = -1, last = -1, brawled = -1;

    /** How long two such take to be friends, in days. */
    static double days(Temperament a, Temperament b) {
        return Temperament.ramp((company(a) + company(b)) / 2, 30, SLOW, 70, QUICK);
    }
    private static double company(Temperament one) { return one == null ? 50 : one.now(Scale.COMPANIONSHIP); }

    /** How long two friends take to be a couple, in days. */
    static double courtship(Temperament a, Temperament b) { return Temperament.ramp((company(a) + company(b)) / 2, 30, SHY, 70, FOND); }

    /** Two that have only just met. {@code apart}: days more that it takes for not being of one kind. */
    static Tie met(double days, double apart) {
        Tie tie = new Tie();
        tie.closeness = -apart / days;
        tie.settle();
        return tie;
    }
    /** Two of one nest, or a mother and her young: they have never been anything but friends. */
    static Tie kin() {
        Tie tie = new Tie();
        tie.closeness = 1;
        tie.told = tie.kin = true;
        tie.settle();
        return tie;
    }

    public Word word() { return word; }
    public Cause cause() { return cause; }
    public double closeness() { return closeness; }
    public double friction() { return friction; }
    public boolean friends() { return friends; }
    public boolean mates() { return mates; }
    /** So much of a day more that two who may be a couple have had as friends. Whether they are one now, and were not. */
    boolean courts(double lived, double days) {
        if (!friends || mates || word != Word.FRIENDS) return false;
        courted += lived / days / (kin ? KIN : 1);
        return mates = courted >= .9999;
    }
    /** A couple at once: for testing. */
    void pair() {
        closeness = 1;
        friction = 0;
        settle();
        mates = true;
    }
    /** They are a couple no more. */
    void leaves() {
        mates = false;
        courted = 0;
    }
    /** Whether one would miss the other. */
    public boolean known() { return closeness >= KNOWN; }
    /** Whether it is news that they are friends; once. */
    boolean news() {
        boolean news = friends && !told;
        told |= friends;
        return news;
    }
    /** When the two were last looked at together, or -1. */
    long last() { return last; }
    long day(long now) { return Math.floorDiv(now, DAY); }
    boolean brawledToday(long now) { return brawled == day(now); }

    private void turns(long now) {
        if (day(now) == day) return;
        day = day(now);
        strained = sided = 0;
    }
    /** A minute of it with the other one near. {@code weight}: more when they go somewhere together. */
    void live(double days, double weight, boolean calm, long now) {
        turns(now);
        if (last >= 0 && now - last > 2400) friction -= APART * (now - last) / DAY;
        last = now;
        if (calm) friction -= SETTLES * weight;
        friction = Math.max(0, friction);
        if (!word.rivals()) closeness = Math.min(1, closeness + weight / (days * MINUTES));
        settle();
    }
    /**
     * All the time until now since they were last looked at, when they were left at each other's side and their land has lain
     * still. {@code house}: both want to rule it; {@code pairs}: they may be a couple, in so many days. Whether they have become one.
     */
    boolean passes(double days, boolean house, boolean pairs, double courtship, long now) {
        boolean couple = false;
        for (long at = Math.max(last + 1200, now - LONG * DAY); at < now; at += 1200) {
            live(days, 1, !house, at);
            if (house) strains(Cause.HOUSE, HOUSE, at);
            if (pairs) couple |= courts(1 / MINUTES, courtship);
        }
        return couple;
    }
    /** They were at something at each other's side: a fight, a game, a night. */
    void sides(double days, long now) {
        turns(now);
        double worth = Math.min(SIDE, SIDE_MOST - sided);
        if (worth <= 0) return;
        sided += worth;
        closeness = Math.min(1, closeness + worth / days);
        friction = Math.max(0, friction - 3);
        settle();
    }
    /** Something is the matter between them; friends let half of it go. */
    void strains(Cause why, double by, long now) {
        turns(now);
        double worth = Math.min(friends ? by / 2 : by, DAILY - strained);
        if (why == Cause.HOUSE) worth = Math.min(worth, HOUSE_MOST - friction);
        if (worth <= 0) return;
        strained += worth;
        friction = Math.min(100, friction + worth);
        Word was = word;
        settle();
        if (word != was || cause == null) cause = why;
    }
    void eases(double by) {
        friction = Math.max(0, friction - by);
        settle();
    }
    /** They had it out. */
    void fought(long now) {
        brawled = day(now);
        eases(20);
    }
    /** So many days together, or so much friction, all at once: for testing. */
    void put(double lived, double strain) {
        closeness = Math.clamp(closeness + lived, -1, 1);
        friction = Math.clamp(friction + strain, 0, 100);
        settle();
        if (cause == null && (word == Word.STRAINED || word.rivals())) cause = Cause.HOUSE;
    }

    private void settle() {
        boolean feud = friction >= (word == Word.FEUDING ? FEUDS - FEUD_HOLDS : FEUDS),
                rivals = feud || friction >= (word.rivals() ? RIVALS - HOLDS : RIVALS),
                strain = rivals || friction >= (word == Word.STRAINED || word.rivals() ? STRAINS - HOLDS : STRAINS);
        // two at odds do not become friends before that is over
        friends = !rivals && (friends ? closeness >= LOST : closeness >= .9999 && !strain);
        if (!friends) told = false;
        if (rivals) {
            closeness = Math.min(closeness, .6);
            leaves();
        }
        word = feud ? Word.FEUDING : rivals ? Word.RIVALS : strain ? Word.STRAINED : friends ? Word.FRIENDS
                : closeness < 0 ? Word.WARY : closeness >= KNOWN ? Word.FAMILIAR : Word.STRANGERS;
        if (!strain) cause = null;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("Closeness", closeness);
        tag.putDouble("Friction", friction);
        tag.putDouble("Strained", strained);
        tag.putDouble("Sided", sided);
        tag.putBoolean("Friends", friends);
        tag.putBoolean("Told", told);
        tag.putDouble("Courted", courted);
        tag.putBoolean("Mates", mates);
        tag.putBoolean("Kin", kin);
        tag.putString("Word", word.name());
        if (cause != null) tag.putString("Cause", cause.name());
        tag.putLong("Day", day);
        tag.putLong("Seen", last);
        tag.putLong("Brawled", brawled);
        return tag;
    }
    static Tie load(CompoundTag tag) {
        Tie tie = new Tie();
        tie.closeness = Math.clamp(tag.getDouble("Closeness"), -1, 1);
        tie.friction = Math.clamp(tag.getDouble("Friction"), 0, 100);
        tie.strained = tag.getDouble("Strained");
        tie.sided = tag.getDouble("Sided");
        tie.friends = tag.getBoolean("Friends");
        tie.told = tag.getBoolean("Told");
        tie.courted = tag.getDouble("Courted");
        tie.mates = tag.getBoolean("Mates");
        tie.kin = tag.getBoolean("Kin");
        for (Word w : Word.values()) if (w.name().equals(tag.getString("Word"))) tie.word = w;
        for (Cause c : Cause.values()) if (c.name().equals(tag.getString("Cause"))) tie.cause = c;
        if (!tag.contains("Seen")) return tie; // it went by what its owner had played
        tie.day = tag.getLong("Day");
        tie.last = tag.getLong("Seen");
        tie.brawled = tag.getLong("Brawled");
        return tie;
    }
}
