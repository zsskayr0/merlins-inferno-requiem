package dev.zsskayr.merlins_inferno.entity.hyde;

/**
 * How a Hyde stands on ground that is not flat: the body lies to most of the slope under it, rises and sinks to it
 * without popping at a step, each paw reads its own block and the tail follows the ground behind. Drawing only, pure
 * Java. Places are its own: blocks to its right and ahead of its middle; heights are over its feet; angles are radians,
 * the pitch nose up and the roll right side up. See the wyvern's WyvernGround, which this follows.
 */
public final class HydeFooting {
    public static final int PAWS = 4;
    /**
     * The body goes by the ground well behind and well ahead of it, the nearer the more: a staircase taken at speed reads
     * as the slope it makes. Readings to each way, how far they reach standing, how much further for each block a tick.
     */
    private static final int READINGS = 8;
    private static final double SPAN = 1.5, SPAN_FAST = 3, SPAN_MOST = 7;
    private static final double ASIDE = .45;
    /** Where the paws are until the drawn body says: front right and left, hind right and left. */
    private static final double[][] NOMINAL = {{.5, .9}, {-.5, .9}, {.42, -.83}, {-.42, -.83}};
    /** The claws reach this far past the middle of a paw: none of it goes into the step ahead. */
    private static final double CLAWS = .3;
    /** What the body takes of the slope, the legs the rest; and the most of it, forward and sideways. */
    private static final double LIES = .85, STEEPEST = .75, SIDEWAYS = .22;
    /** How far a leg stretches down before the body has to come with it, and the most it comes. */
    private static final double GIVE = .1, SINK = .45;
    /** Where the tail's middle is, behind it. */
    private static final double TAIL = 2;
    /** How much of the way to where it should be it goes in a tick, and how much of that it keeps as a climb of its own. */
    private static final double DRAWN = .55, CARRIED = .12;

    /**
     * The ground: the height over the feet of what could be stood on at a place beside and ahead, no further than
     * {@code span} from {@code around}; {@code around - span} where there is nothing to stand on within that.
     */
    @FunctionalInterface public interface Ground { double at(double aside, double ahead, double around, double span); }

    private final double[][] paw = new double[PAWS][];
    private final double[] read = new double[PAWS];
    private final double[] paws = new double[PAWS], pawsO = new double[PAWS];
    private double behind, firm, sunk, climbing, pitch, pitchO, roll, rollO, up, upO, tail, tailO, plant, plantO;

    public HydeFooting() {
        for (int i = 0; i < PAWS; i++) paw[i] = NOMINAL[i].clone();
    }

    /** Where a paw is drawn: its next reading is taken there. */
    public void paw(int i, double aside, double ahead) {
        paw[i][0] = aside;
        paw[i][1] = ahead;
    }

    /**
     * One tick. {@code standing}: the ground bears it. {@code planted}: its paws are its own to set down, not folded
     * under it. {@code climbed}: how far its feet went up in the tick. {@code speed} in blocks a tick.
     */
    public void tick(boolean standing, boolean planted, double scale, double climbed, double speed, Ground ground) {
        pitchO = pitch;
        rollO = roll;
        upO = up;
        tailO = tail;
        plantO = plant;
        System.arraycopy(paws, 0, pawsO, 0, PAWS);
        if (Math.abs(climbed) > 5) climbed = 0; // carried off: on a road it may climb four in a tick
        double quick = clamp(.45 + speed * .8, .45, 1);
        firm += ((standing ? 1 : 0) - firm) * .3;
        if (firm < .01) firm = 0;
        plant += ((standing && planted ? 1 - .6 * clamp(speed - .75, 0, 1) : 0) - plant) * .3;

        double mean = 0, lean = 0, tip = 0;
        if (standing) {
            double span = clamp(SPAN + speed * SPAN_FAST, SPAN, SPAN_MOST) * scale, step = span / READINGS;
            double middle = ground.at(0, 0, 0, 1.3), weights = 1, spread = 0, sum = middle;
            for (int way = -1; way <= 1; way += 2) {
                double last = middle;
                for (int k = 1; k <= READINGS; k++) {
                    double ahead = way * k * step, limit = 1.05 + step * 1.2, found = ground.at(0, ahead, last, limit);
                    // past a wall or a drop there is nothing it walks on to: it reads on as level
                    if (found > last - limit) last = found;
                    double weight = 1 - k / (READINGS + 1.0);
                    weights += weight;
                    sum += weight * last;
                    lean += weight * last * ahead;
                    spread += weight * ahead * ahead;
                }
            }
            mean = sum / weights;
            lean /= spread;
            for (int k = -1; k <= 1; k++) {
                double ahead = k * .8 * scale;
                tip += (ground.at(ASIDE * scale, ahead, 0, 1.3) - ground.at(-ASIDE * scale, ahead, 0, 1.3)) / (6 * ASIDE * scale);
            }
        }
        double rise = clamp(lean * LIES, -STEEPEST, STEEPEST) * firm;
        double side = clamp(tip * .5, -SIDEWAYS, SIDEWAYS) * firm;
        double centre = mean * firm, sink = 0;
        for (int i = 0; i < PAWS; i++) {
            if (standing) read[i] = follow(read[i] - climbed, Math.max(ground.at(paw[i][0], paw[i][1], 0, 1.2),
                    ground.at(paw[i][0], paw[i][1] + CLAWS * scale, 0, 1.2)), quick);
            paws[i] = read[i] * firm;
            double short_ = centre + rise * paw[i][1] + side * paw[i][0] - paws[i];
            if (planted) sink = Math.max(sink, short_ - GIVE * scale);
        }
        // only slow or still: on the run the paws come and go too fast for the body to follow each
        sunk = follow(sunk, Math.min(sink, SINK * scale) * firm * clamp(1 - speed / .5, 0, 1), .25);
        if (standing) behind = follow(behind - climbed, ground.at(0, -TAIL * scale, 0, 1.3), quick);

        if (standing) {
            double room = Math.max(.6, scale), goal = clamp(centre - sunk, -.9 * room, .7 * room);
            double guess = up - climbed + climbing, off = goal - guess;
            up = guess + DRAWN * off;
            climbing += CARRIED * off;
            if (Math.abs(up) > 1.2 * room) { // too far from its own feet: go with them
                up = clamp(up, -1.2 * room, 1.2 * room);
                climbing = climbed;
            }
        } else {
            up *= .6;
            climbing = 0;
        }
        pitch = follow(pitch, Math.atan(rise), .4);
        roll = follow(roll, Math.atan(side), .3);
        double falls = behind * firm - (centre - rise * TAIL * scale);
        tail = follow(tail, clamp(Math.atan2(falls, TAIL * scale), -.35, .5) * firm, .4);
    }

    private static double follow(double now, double to, double share) { return now + (to - now) * share; }

    public double pitch(float partial) { return pitchO + partial * (pitch - pitchO); }
    public double roll(float partial) { return rollO + partial * (roll - rollO); }
    /** How far the body is moved up, in blocks. */
    public double up(float partial) { return upO + partial * (up - upO); }
    /** How far the tail is lifted past what the body's own pitch gives it. */
    public double tail(float partial) { return tailO + partial * (tail - tailO); }
    /** The height of the ground under a paw. */
    public double ground(int i, float partial) { return pawsO[i] + partial * (paws[i] - pawsO[i]); }
    /** 0 to 1: how much its paws are set on the ground they read. */
    public double plant(float partial) { return plantO + partial * (plant - plantO); }

    private static double clamp(double n, double min, double max) { return Math.max(min, Math.min(max, n)); }
}
