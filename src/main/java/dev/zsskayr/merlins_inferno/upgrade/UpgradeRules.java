package dev.zsskayr.merlins_inferno.upgrade;

/** The numbers of the six upgrades and the sums made with them, apart from the game. {@code full} is four pieces alike; two or three are weak. */
public final class UpgradeRules {
    private UpgradeRules() {}

    public static final int NONE = 0, WEAK = 1, FULL = 2;
    /** Blocks round whoever is struck that a discharge reaches, and blocks one falls to be charged. */
    public static final double REACH = 4, DROP = 4;
    /** Ticks: how long a fall charges for, how long a run of blows waits for the next, how long roots hold, how long a slowing lasts and how long on a boss. */
    public static final int CHARGED = 60, RUN = 60, HOLD = 20, SLOWED = 60, BOSS_SLOWED = 20;
    /** Share of all their health a blow must take for the cold to answer. */
    public static final float HARD = .2F;

    public static int strength(int pieces) { return pieces >= 4 ? FULL : pieces >= 2 ? WEAK : NONE; }

    // Solstice
    /** Whether they burn now, at such a share of their health: it takes less to begin than to go on. */
    public static boolean ablaze(boolean was, float health, boolean full) { return health <= (was ? full ? .5F : .4F : full ? .35F : .25F); }
    public static int fire(boolean full) { return full ? 80 : 40; }
    public static float onBurning(boolean full) { return full ? 1.1F : 1.05F; }

    /** Ticks before it answers again; none for those that do not wait. */
    public static int wait(UpgradeMaterial material, boolean full) {
        return switch (material) {
            case BOREAL -> full ? 160 : 240;
            case TEMPEST -> full ? 120 : 200;
            case VERDANT -> full ? 160 : 320;
            case KRANDAL -> full ? 200 : 400;
            case SOLSTICE, HYDE -> 0;
        };
    }

    public static boolean hard(float taken, float most) { return taken > 0 && taken >= most * HARD; }

    // Tempest
    public static float discharge(float blow, boolean full) { return blow * (full ? .2F : .1F); }
    public static int struck(boolean full) { return full ? 3 : 1; }

    // Hyde
    /** The blows in a row with this one, from one to three: after the third it starts over. */
    public static int run(int before, boolean same, long since) { return same && since <= RUN && before < 3 ? before + 1 : 1; }
    /** Health a second that the claws draw, and for how many seconds. */
    public static float bleed(float blow, boolean full) { return blow * (full ? .1F : .05F); }
    public static int bleeds(boolean full) { return full ? 4 : 3; }
}
