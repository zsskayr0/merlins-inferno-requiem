package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;

/** What those of a nest make of one who comes near it, free of the game: first they only watch, then they warn, then they go for them. */
final class NestAlarm {
    enum Stage { CALM, WATCHED, WARNED, FOE }

    /** Blocks past the edge of the nest up to which somebody is watched; from a bed, up to which they are warned; and up to which their patience runs out. */
    static final double EDGE = 24, WARNS = 40, CLOSE = 16;
    /** Blocks past the edge up to which they go after them, and after one who has an egg of theirs. */
    static final double CHASES = 48, HUNTS = 160;
    /** From how far off one of them sees somebody, in blocks; and what is left of that at night, for one who sneaks, and for one there is nothing to see of. So near to a bed nobody goes unnoticed. */
    static final double SIGHT = 96, NIGHT = .6, SNEAKS = .4, HIDDEN = .15, BESIDE = 6;
    /** Seconds without a sight of them after which they are forgotten, and those who have an egg or drew blood. */
    private static final double FORGETS = 12, REMEMBERS = 40;

    private Stage stage = Stage.CALM;
    /** Seconds close to a bed, since they were last seen, and since they became a foe. */
    private double close, unseen, fought;
    private boolean thief;
    /** Another wyvern on their land: it is met further out, shown whose land that is, and not attacked for being there. For how many seconds it has been met. */
    private final boolean rival;
    private double met;
    /** Blocks past the edge from which a rival is met; seconds until it is warned, and after which they have made up their minds about it. */
    static final double LAND = 64, SHOWN = 5, SETTLED = 45;

    NestAlarm() { this(false); }
    NestAlarm(boolean rival) { this.rival = rival; }
    boolean rival() { return rival; }
    /** A rival that has been here for long enough, and did nothing. */
    boolean settled() { return rival && stage != Stage.FOE && met > SETTLED; }

    Stage stage() { return stage; }
    boolean thief() { return thief; }
    /** It took an egg, or it drew blood: no more warnings. */
    void wronged(boolean egg) {
        thief |= egg;
        unseen = 0;
        foe();
    }
    /** What they went after them for was given back of their own will: they are only warned off now. */
    void appeased() {
        thief = false;
        close = 0;
        if (stage == Stage.FOE) stage = Stage.WARNED;
    }
    /** They have no egg any more, and are still to be driven off. */
    void robbed() { thief = false; }
    private void foe() {
        if (stage == Stage.FOE) return;
        stage = Stage.FOE;
        fought = 0;
    }

    static double sees(boolean night, boolean sneaks, boolean hidden) { return SIGHT * (night ? NIGHT : 1) * (sneaks ? SNEAKS : 1) * (hidden ? HIDDEN : 1); }
    /** Seconds somebody may stay close to its bed. */
    static double patience(Personality one) {
        return switch (one) {
            case AGGRESSIVE -> 2;
            case BOLD -> 4;
            case CAUTIOUS -> 7;
            case CURIOUS -> 9;
            case CALM -> 13;
        };
    }

    /** After {@code dt} seconds: {@code edge} blocks past the edge of the nest (less than 0 within it), {@code bed} blocks from the nearest bed. */
    void tick(double dt, double edge, double bed, boolean seen, double patience) {
        unseen = seen ? 0 : unseen + dt;
        fought += dt;
        if (stage == Stage.FOE) {
            if (unseen > (thief ? REMEMBERS : FORGETS * 1.5) || edge > (thief ? HUNTS : CHASES)) {
                stage = Stage.CALM;
                close = 0;
                thief = false;
            }
            return;
        }
        if (rival) {
            if (stage == Stage.CALM && (!seen || edge > LAND)) return;
            met += dt;
            if (unseen > FORGETS || edge > LAND * 1.15) {
                stage = Stage.CALM;
                met = 0;
            } else stage = met > SHOWN ? Stage.WARNED : Stage.WATCHED;
            return;
        }
        close = seen && bed < CLOSE ? close + dt : Math.max(0, close - dt * .4);
        if (stage == Stage.CALM && !seen) return;
        if (unseen > FORGETS || edge > EDGE * 1.4) stage = Stage.CALM;
        else if (close > patience) foe();
        else if (seen && bed < WARNS) stage = Stage.WARNED;
        else if (edge < EDGE && (stage != Stage.WARNED || bed > WARNS * 1.25)) stage = Stage.WATCHED;
    }

    // ---- how many go for them

    /** Seconds after which one more comes to the call. */
    static final double COMES = 8;
    /** How many are to be at it by now: the two of the bed at first, then more and more of the others, and never so many that nobody could stand against them. */
    int wanted(int beds, boolean strong, boolean hurt) {
        if (stage != Stage.FOE) return 0;
        int more = (int) (fought / COMES) + (strong ? 1 : 0) + (hurt ? 1 : 0);
        return Math.min(2 + more, most(beds) + (thief ? 1 : 0));
    }
    static int most(int beds) { return 2 + beds / 2; }
}
