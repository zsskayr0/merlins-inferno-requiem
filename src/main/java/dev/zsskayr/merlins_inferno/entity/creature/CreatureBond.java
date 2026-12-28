package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * What a mount and its owner are to each other: a scale from 0 to 100 behind five stages, and the stages are what everything
 * else goes by. It grows by what the two live through together, each kind of it only so much a day, and what they did most
 * gives the bond its manner. The same for every species.
 *
 * <p>Time here ("now") is what its owner has played in this world, in ticks: nothing is lost while they are away from it.
 */
public final class CreatureBond {
    public enum Friendship {
        UNEASY(0), TOLERANT(10), FRIENDS(30), LOYAL(60), BONDED(90);
        /** Where on the scale it begins. */
        public final double from;
        Friendship(double from) { this.from = from; }
        double to() { return this == BONDED ? MOST : values()[ordinal() + 1].from; }
    }
    /** What they live through together, and what one time of it is worth before {@link #RATE}. */
    public enum Experience {
        EXPLORE(.25), TRAIN(.1), CARE(.7), DEFEND(.25), PLAY(1);
        final double worth;
        Experience(double worth) { this.worth = worth; }
    }
    /** What kind of bond it has become, from {@link Friendship#LOYAL} on. It makes neither of them stronger. */
    public enum Manner { BATTLE, ROAD, FAMILY, MISCHIEF }

    public static final double MOST = 100;
    /** One day of the owner's play. */
    public static final long DAY = 24000;
    /** The most of one kind of experience that tells in a day, and of all of them together. */
    static final double DAILY = 2, DAILY_ALL = 5;
    /** What a point is worth at each stage: the first ones come easily. Cared for well, Friends takes about 2 h of play and Bonded about 12 h. */
    private static final double[] RATE = {1, 1, .5, .4, .4};
    /** Points under where a stage begins before it is lost. */
    private static final double HOLDS = 5;
    /** The most that can be spoiled in a day. */
    static final double SPOILS = 10;
    /** Days without a thing done together before it cools, by a point a day and so many at the most. It costs no stage, and the first kindness gives it all back. */
    static final double PATIENCE = 10, COOLS = 10;
    /** Share of what gave the bond its manner that is still felt a day later. */
    private static final double LASTS = .95;
    /** What has to have been lived for there to be a manner, and by how much another has to outweigh it to take its place. */
    private static final double TELLS = 4, OUTWEIGHS = 1.15;

    private UUID owner;
    private Friendship friendship = Friendship.UNEASY;
    private double points, spoiled;
    private final double[] today = new double[Experience.values().length], lived = new double[Manner.values().length];
    /** The day today is, and when something was last done together; -1 before the first. */
    private long day = -1, last = -1;
    private Manner manner;

    public UUID owner() { return owner; }
    public Friendship friendship() { return friendship; }
    public double points() { return points; }
    /** Null while it has none. */
    public Manner manner() { return friendship.ordinal() < Friendship.LOYAL.ordinal() ? null : manner; }
    public boolean belongsTo(UUID player) { return player != null && player.equals(owner); }
    public void clear() {
        owner = null;
        fresh();
    }
    public void begin(UUID player) {
        owner = Objects.requireNonNull(player);
        fresh();
    }
    private void fresh() {
        friendship = Friendship.UNEASY;
        points = spoiled = 0;
        java.util.Arrays.fill(today, 0);
        java.util.Arrays.fill(lived, 0);
        day = last = -1;
        manner = null;
    }

    /** A new day: all of it can be lived again, and what is past weighs less. */
    private void turns(long now) {
        long is = Math.floorDiv(now, DAY);
        if (is == day) return;
        if (day >= 0 && is > day) for (int i = 0; i < lived.length; i++) lived[i] *= Math.pow(LASTS, is - day);
        day = is;
        spoiled = 0;
        java.util.Arrays.fill(today, 0);
        if (last > now) last = now; // their time in this world was counted anew
    }

    /** Something was done together, whether or not it is worth anything: it does not cool. */
    public void attend(long now) {
        if (owner != null) last = now;
    }
    /**
     * They lived through something together. {@code weight}: of how many times it is worth; {@code nature}: its temperament, or
     * null for one without. Gives back how much of it told, before the stage's rate: 0 when it had enough of that for today.
     */
    public double live(Experience what, double weight, Temperament nature, long now) {
        if (owner == null || weight <= 0) return 0;
        turns(now);
        attend(now);
        double all = 0;
        for (double had : today) all += had;
        double worth = Math.min(what.worth * weight, Math.min(DAILY - today[what.ordinal()], DAILY_ALL - all));
        if (worth <= 0) return 0;
        today[what.ordinal()] += worth;
        // a fight is both what they strike together and what they win: half of each
        switch (what) {
            case EXPLORE -> lived[Manner.ROAD.ordinal()] += worth;
            case TRAIN, DEFEND -> lived[Manner.BATTLE.ordinal()] += worth / 2;
            case CARE -> lived[Manner.FAMILY.ordinal()] += worth;
            case PLAY -> lived[Manner.MISCHIEF.ordinal()] += worth;
        }
        leans(nature);
        points = Math.min(MOST, points + worth * RATE[friendship.ordinal()] * eagerness(nature));
        while (friendship != Friendship.BONDED && points >= friendship.to()) friendship = Friendship.values()[friendship.ordinal() + 1];
        return worth;
    }
    /** One for company takes to its owner sooner than one that goes its own way. */
    static double eagerness(Temperament nature) { return nature == null ? 1 : .7 + .6 * nature.now(Scale.COMPANIONSHIP) / 100; }
    private static double leaning(Manner to, Temperament nature) {
        if (nature == null) return 1;
        return .8 + .4 / 100 * switch (to) {
            case BATTLE -> (nature.now(Scale.AGGRESSION) + nature.now(Scale.COURAGE)) / 2;
            case ROAD -> nature.now(Scale.CURIOSITY);
            case FAMILY -> nature.now(Scale.COMPANIONSHIP);
            case MISCHIEF -> nature.now(Scale.PLAY);
        };
    }
    private void leans(Temperament nature) {
        double all = 0;
        for (double one : lived) all += one;
        if (all < TELLS) return;
        Manner most = manner;
        double weighs = manner == null ? 0 : lived[manner.ordinal()] * leaning(manner, nature) * OUTWEIGHS;
        for (Manner m : Manner.values()) {
            double w = lived[m.ordinal()] * leaning(m, nature);
            if (m == manner || w <= weighs) continue;
            weighs = w;
            most = m;
        }
        manner = most;
    }

    /** Its owner did it wrong. It can cost a stage, and never more than so much a day. Gives back what it cost. */
    public double harm(double by, long now) {
        if (owner == null || by <= 0) return 0;
        turns(now);
        double cost = Math.min(Math.min(by, SPOILS - spoiled), points);
        if (cost <= 0) return 0;
        spoiled += cost;
        points -= cost;
        while (friendship != Friendship.UNEASY && points < friendship.from - HOLDS) friendship = Friendship.values()[friendship.ordinal() - 1];
        return cost;
    }

    /** Some of what was spoiled is made good again, whatever it has lived through today. */
    public void mend(double by) {
        if (owner == null || by <= 0) return;
        points = Math.min(MOST, points + by);
        while (friendship != Friendship.BONDED && points >= friendship.to()) friendship = Friendship.values()[friendship.ordinal() + 1];
    }

    /** How much it has cooled for want of company. */
    double cooled(long now) { return owner == null || last < 0 ? 0 : Math.clamp((now - last) / (double) DAY - PATIENCE, 0, COOLS); }
    public double progress(long now) { return progress(now, true); }
    /** From this stage to the next, 0 to 1; of the last one, to the end of the scale. {@code cools}: whether its cooling shows. */
    public double progress(long now, boolean cools) {
        return Math.clamp((points - (cools ? cooled(now) : 0) - friendship.from) / (friendship.to() - friendship.from), 0, 1);
    }
    /** The first look at the time, for one whose bond is older than this scale. */
    public void starts(long now) { if (last < 0 || last > now) attend(now); }

    /** One whole stage up. */
    public boolean advance() {
        if (owner == null || friendship == Friendship.BONDED) return false;
        set(Friendship.values()[friendship.ordinal() + 1]);
        return true;
    }
    /** Straight to a stage, up or down: the Beast Editor's. How far it was towards the next one is kept only if nothing changes. */
    public void set(Friendship stage) {
        if (owner == null || friendship == stage) return;
        friendship = stage;
        points = stage.from;
    }
    /** So many points more or fewer, whatever the day: for testing. */
    public void add(double by) {
        if (owner == null) return;
        points = Math.clamp(points + by, 0, MOST);
        friendship = Friendship.UNEASY;
        for (Friendship f : Friendship.values()) if (points >= f.from) friendship = f;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Version", 3);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("Friendship", friendship.name());
        tag.putDouble("Points", points);
        tag.putDouble("Spoiled", spoiled);
        tag.putLong("Day", day);
        tag.putLong("Last", last);
        tag.put("Today", list(today));
        tag.put("Lived", list(lived));
        if (manner != null) tag.putString("Manner", manner.name());
        return tag;
    }
    public void load(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        fresh();
        if (owner == null) return;
        for (Friendship f : Friendship.values()) if (f.name().equals(tag.getString("Friendship"))) friendship = f;
        if (!tag.contains("Points", Tag.TAG_ANY_NUMERIC)) { // before the scale: a stage, and which experiences towards the next it had had
            int had = Integer.bitCount(tag.getInt("Experiences") & 15), wanted = friendship.ordinal() < 2 ? 2 : 3;
            points = friendship == Friendship.BONDED ? MOST : friendship.from + (friendship.to() - friendship.from) * Math.min(.9, had / (double) wanted);
            return;
        }
        points = Math.clamp(tag.getDouble("Points"), 0, MOST);
        spoiled = tag.getDouble("Spoiled");
        day = tag.getLong("Day");
        last = tag.getLong("Last");
        read(tag, "Today", today);
        read(tag, "Lived", lived);
        for (Manner m : Manner.values()) if (m.name().equals(tag.getString("Manner"))) manner = m;
    }
    private static ListTag list(double[] all) {
        ListTag list = new ListTag();
        for (double one : all) list.add(DoubleTag.valueOf(one));
        return list;
    }
    private static void read(CompoundTag tag, String name, double[] into) {
        ListTag list = tag.getList(name, Tag.TAG_DOUBLE);
        for (int i = 0; i < Math.min(into.length, list.size()); i++) into[i] = Math.max(0, list.getDouble(i));
    }
}
