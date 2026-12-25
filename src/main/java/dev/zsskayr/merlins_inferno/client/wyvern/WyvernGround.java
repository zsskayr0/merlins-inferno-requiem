package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.function.DoubleBinaryOperator;

/**
 * How a wyvern stands on ground that is not flat. The body lies to most of the slope under it and comes down onto it,
 * each foot and each hand of the wings finds its own block, the tail follows the ground behind and the head stays level.
 * Drawing only. Places are in its own frame, blocks right and back of its feet; heights are over its feet.
 */
public final class WyvernGround {
    /** The model's middle is this far ahead of where it turns, in the model's units. */
    private static final double TURNS = -3;
    /** Where the slope is read, back from its middle, on both sides; and the middle of those. */
    private static final double[] ALONG = {-23, -15, -7, 1, 9, 17};
    private static final double ASIDE = 10, MIDDLE = -3, SPREAD = 1120 / 6.0;
    /** What the body takes of the slope; the legs take the rest. And the most of it. */
    private static final double LIES = .8, STEEPEST = .6, SIDEWAYS = .22;
    /** How far a leg reaches below where it stands before the body has to come down, in its own size. */
    private static final double GIVE = .4;
    /**
     * How a tail finds the ground: at its middle and at its end, so far behind the feet, on so long a lever each, by the joints
     * of its first half and of its second.
     */
    private record Tail(double middle, double end, double root, double rest, String[] first, String[] second) {}
    private static final Tail SHORT = new Tail(37, 61, 26, 24, new String[]{"tail_1", "tail_2"}, new String[]{"tail_4", "tail_5"}),
            LONG = new Tail(78, 126, 48, 48, new String[]{"tail_1", "tail_2", "tail_3", "tail_4"}, new String[]{"tail_7", "tail_8", "tail_9", "tail_10"});
    private static Tail of(WyvernModel model) { return model.jointed("tail_14") ? LONG : SHORT; }
    /** From the middle of a foot to its claws, in the model's units. */
    private static final double CLAWS = 5;

    private final double[][] read = new double[ALONG.length][2];
    private final double[] behind = new double[2], off = new double[4], offO = new double[4];
    private double firm, rise, riseO, side, sideO, sunk, sunkO, tail, tailO, end, endO, level, levelO;

    public void clear() {
        for (double[] r : read) r[0] = r[1] = 0;
        behind[0] = behind[1] = 0;
        java.util.Arrays.fill(off, 0);
        java.util.Arrays.fill(offO, 0);
        firm = rise = riseO = side = sideO = sunk = sunkO = tail = tailO = end = endO = level = levelO = 0;
    }

    /**
     * One tick. {@code climbed}: how far its feet went up in it, so a step is taken smoothly and not in one jump.
     * {@code upright}: its neck is its own to hold level, not laid down on the ground.
     */
    public void tick(boolean firmly, boolean upright, double size, double climbed, DoubleBinaryOperator height, WyvernModel model, double[][] mats) {
        double k = size / 16;
        riseO = rise;
        sideO = side;
        sunkO = sunk;
        tailO = tail;
        endO = end;
        levelO = level;
        System.arraycopy(off, 0, offO, 0, 4);
        firm += ((firmly ? 1 : 0) - firm) * .25;
        if (firm < .01) firm = 0;
        DoubleBinaryOperator ground = (x, z) -> Vec.clamp(height.applyAsDouble(x, z), -1.6 * size, 1.2 * size);
        if (Math.abs(climbed) > 2) climbed = 0;
        double mean = 0, slope = 0, tip = 0;
        for (int i = 0; i < ALONG.length; i++) for (int j = 0; j < 2; j++) {
            if (firmly) read[i][j] = ease(read[i][j] - climbed, ground.applyAsDouble((j == 0 ? ASIDE : -ASIDE) * k, ALONG[i] * k));
            mean += read[i][j] / 12;
            slope -= read[i][j] * (ALONG[i] - MIDDLE) / (12 * SPREAD * k);
            tip += read[i][j] * (j == 0 ? 1 : -1) / (12 * ASIDE * k);
        }
        rise = Vec.clamp(slope * LIES, -STEEPEST, STEEPEST) * firm;
        side = Vec.clamp(tip * .5, -SIDEWAYS, SIDEWAYS) * firm;
        level += ((upright ? 1 : 0) - level) * .15;
        double want = mean * firm + rise * MIDDLE * k, down = 0;
        double[] miss = new double[4];
        if (mats != null) for (int i = 0; i < 4; i++) {
            int bone = model.bone(WyvernModel.HOLDS[i]);
            double[] p = WyvernModel.at(mats[bone], model.pivot[bone][0], model.pivot[bone][1], model.pivot[bone][2] - 3);
            double x = p[0] * k, z = (p[2] - TURNS) * k;
            // heel or claws, whichever stands higher: none of it goes into the step ahead
            miss[i] = firmly ? Math.max(ground.applyAsDouble(x, z), ground.applyAsDouble(x, z - CLAWS * k)) - (want - rise * z + side * x) : 0;
            if (i < 2) down = Math.max(down, -miss[i] - GIVE * size);
        }
        double was = sunk;
        sunk = ease(sunk - climbed * firm, want - Math.min(down, .5 * size) * firm);
        if (firm == 0) sunk = was * .5;
        for (int i = 0; i < 4; i++) off[i] += (Vec.clamp(miss[i] + want - sunk, -1.2 * size, 1.1 * size) * firm - off[i]) * .5;
        Tail t = of(model);
        for (int i = 0; i < 2; i++) if (firmly) behind[i] = ease(behind[i] - climbed, Vec.clamp(height.applyAsDouble(0, (i == 0 ? t.middle : t.end) * k), -1.6 * size, 2.5 * size));
        double root = behind[0] * firm - (sunk - rise * t.middle * k), tipEnd = behind[1] * firm - (sunk - rise * t.end * k);
        tail = Vec.clamp(Math.atan2(root, t.root * k), -.3, 1) * firm;
        end = Vec.clamp(Math.atan2(tipEnd - root, t.rest * k), -.4, .6) * firm;
    }
    private static double ease(double now, double to) { return now + (to - now) * .4; }

    /** Which way is up from its back: right, up, back. */
    public double[] normal(double partial) { return Vec.unit(new double[]{-mix(sideO, side, partial), 1, mix(riseO, rise, partial)}); }
    /** How far the body is moved up, in blocks. */
    public double up(double partial) { return mix(sunkO, sunk, partial); }

    /** The neck gives back most of what the slope takes from the head. */
    public void raise(WyvernModel model, double[][] L, double partial) {
        double by = Math.atan(mix(riseO, rise, partial)) * mix(levelO, level, partial) * .25;
        if (Math.abs(by) > .001) for (int i = 1; i <= 3; i++) model.tip(L, "neck_" + i, by);
    }
    /** Limbs and tail onto the ground; {@code turn} is how the whole animal is turned. */
    public void settle(WyvernModel model, double[][] L, double[] turn, double size, double partial) {
        for (int i = 0; i < 4; i++) {
            double by = mix(offO[i], off[i], partial) * 16 / size;
            if (Math.abs(by) > .05) model.hold(L, i, new double[]{turn[3] * by, turn[4] * by, turn[5] * by}); // straight up in the world
        }
        double a = mix(tailO, tail, partial), b = mix(endO, end, partial) - a;
        if (Math.abs(a) + Math.abs(b) < .004) return;
        Tail t = of(model);
        for (String joint : t.first) model.tip(L, joint, a / t.first.length);
        for (String joint : t.second) model.tip(L, joint, b / t.second.length);
    }
    private static double mix(double a, double b, double t) { return a + (b - a) * t; }
}
