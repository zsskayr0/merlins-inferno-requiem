package dev.zsskayr.merlins_inferno.mark.prophet;

/**
 * The Prophet's Fervor (0 to {@link ProphetSettings#maxFervor}), free of the game so it can be tested on its own;
 * {@link ProphetHandler} keeps it in the player's attachments and shows it as Sanctified on the bearer.
 * <ul>
 *     <li><b>Contact (out of combat only):</b> the relic sets a ceiling (Raw in the inventory I, Raw or Impure in the off hand II,
 *     Refined in the off hand III); below it Fervor climbs one level per interval, above it decays one level per
 *     {@link ProphetSettings#decayTicks}. In combat neither happens: what Fervor there is, is what the bearer earns.</li>
 *     <li><b>Embers (in combat):</b> fresh consecrations give embers; {@link ProphetSettings#embersPerLevel} of them make a level.
 *     This is the only way past III.</li>
 *     <li><b>Spending:</b> a Smite pays {@link ProphetSettings#smiteCost}; an Offering or a killing Smite gives levels back.</li>
 * </ul>
 */
public final class Fervor {
    /** What Lyrium the bearer carries, best first: only the best counts. */
    public enum Relic {
        NONE, INVENTORY, RAW, REFINED
    }

    private int level;
    private int embers;
    /** Game time of the next contact step (climb or decay); 0 when no step is pending. Not saved: it simply restarts. */
    private long nextStepAt;

    public Fervor(int level, int embers, long nextStepAt) {
        this.level = Math.max(0, level);
        this.embers = Math.max(0, embers);
        this.nextStepAt = nextStepAt;
    }

    public static int ceiling(Relic relic, ProphetSettings s) {
        return switch (relic) {
            case NONE -> 0;
            case INVENTORY -> s.inventoryCeiling();
            case RAW -> s.rawRelicCeiling();
            case REFINED -> s.refinedRelicCeiling();
        };
    }

    public static int contactTicks(Relic relic, ProphetSettings s) {
        return relic == Relic.REFINED ? s.refinedContactTicks() : s.rawContactTicks();
    }

    /** One look at the bearer out of combat: climb toward the relic's ceiling, or decay toward it. */
    public void tickOutOfCombat(long now, Relic relic, ProphetSettings s) {
        int ceiling = ceiling(relic, s);
        if (this.level == ceiling) {
            this.nextStepAt = 0L;
            return;
        }
        int interval = this.level < ceiling ? contactTicks(relic, s) : s.decayTicks();
        if (this.nextStepAt == 0L) {
            this.nextStepAt = now + interval;
            return;
        }
        if (now >= this.nextStepAt) {
            this.level += this.level < ceiling ? 1 : -1;
            this.nextStepAt = this.level == ceiling ? 0L : now + interval;
        }
    }

    /** In combat no contact step is pending: the clock starts over once the fight is done. */
    public void enterCombat() {
        this.nextStepAt = 0L;
    }

    /** Embers from a consecration; every {@link ProphetSettings#embersPerLevel} of them make a level, up to the top. */
    public void addEmbers(int amount, ProphetSettings s) {
        if (amount <= 0) {
            return;
        }
        this.embers += amount;
        while (this.embers >= s.embersPerLevel() && this.level < s.maxFervor()) {
            this.embers -= s.embersPerLevel();
            this.level++;
        }
        if (this.level >= s.maxFervor()) {
            this.embers = Math.min(this.embers, s.embersPerLevel() - 1);
        }
    }

    /** Levels given outright (an Offering, a killing Smite), up to the top. */
    public void add(int levels, ProphetSettings s) {
        if (levels > 0) {
            this.level = Math.min(s.maxFervor(), this.level + levels);
        }
    }

    /** Pays {@code levels}; false, paying nothing, if there is not enough. */
    public boolean spend(int levels) {
        if (levels > this.level) {
            return false;
        }
        this.level -= levels;
        return true;
    }

    /** The Silence of El: all of it is gone. */
    public void quench() {
        this.level = 0;
        this.embers = 0;
        this.nextStepAt = 0L;
    }

    public int level() {
        return this.level;
    }

    public int embers() {
        return this.embers;
    }

    public long nextStepAt() {
        return this.nextStepAt;
    }
}
