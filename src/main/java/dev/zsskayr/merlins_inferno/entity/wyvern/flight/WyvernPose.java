package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

/** The angles of a flying body by part, in degrees, before any bone knows of them. Index 0 of a pair is the right side, 1 the left. */
public final class WyvernPose {
    /** The joints of a wing. */
    public static final int FLAP = 0, SWEEP = 1, TWIST = 2, ELBOW = 3, WRIST = 4, CLOSE = 5, FORE = 6, HAND = 7, TIP = 8, CLAW = 9, SPREAD = 10;
    static final String[] WING = {"flap", "sweep", "twist", "elbow", "wrist", "close", "fore", "hand", "tip", "claw", "spread"};

    public double[] pos = new double[3], rot = new double[3], chest = new double[3], pelvis = new double[3], head = new double[3];
    public double[] np = new double[5], ny = new double[5], nr = new double[5], tp = new double[7], ty = new double[7], leg = new double[4];
    public double nf, headw, jaw, tf, tuck;
    /** How far the fins of the tail and the neck are open, or the hood. */
    public double vane = 1;
    public double[][] legs = new double[2][3], wing = new double[2][11];
    /** Of one with four wings: the lower pair, whose stroke follows the upper one's, and how far the two are opened into an X, 0 to 1. */
    public double[][] under = new double[2][11];
    public double cross;

    public WyvernPose copy() {
        WyvernPose o = new WyvernPose();
        o.pos = pos.clone();
        o.rot = rot.clone();
        o.chest = chest.clone();
        o.pelvis = pelvis.clone();
        o.head = head.clone();
        o.np = np.clone();
        o.ny = ny.clone();
        o.nr = nr.clone();
        o.tp = tp.clone();
        o.ty = ty.clone();
        o.leg = leg.clone();
        o.nf = nf;
        o.headw = headw;
        o.jaw = jaw;
        o.tf = tf;
        o.tuck = tuck;
        o.vane = vane;
        for (int i = 0; i < 2; i++) {
            o.legs[i] = legs[i].clone();
            o.wing[i] = wing[i].clone();
            o.under[i] = under[i].clone();
        }
        o.cross = cross;
        return o;
    }

    /** One channel by the name the gestures were written with: {@code chest.1}, {@code jaw}, {@code wing.-1.flap}, {@code legs.1.0}. */
    interface Channel { void add(WyvernPose pose, double value); }
    static Channel channel(String name) {
        String[] part = name.split("\\.");
        if (part[0].equals("wing") || part[0].equals("legs")) {
            int side = part[1].equals("1") ? 0 : 1;
            if (part[0].equals("legs")) {
                int joint = Integer.parseInt(part[2]);
                return (o, v) -> o.legs[side][joint] += v;
            }
            for (int i = 0; i < WING.length; i++) if (WING[i].equals(part[2])) {
                int joint = i;
                return (o, v) -> {
                    o.wing[side][joint] += v;
                    o.under[side][joint] += v;
                };
            }
            throw new IllegalArgumentException(name);
        }
        if (part.length == 1) return switch (name) {
            case "jaw" -> (o, v) -> o.jaw += v;
            case "nf" -> (o, v) -> o.nf += v;
            case "headw" -> (o, v) -> o.headw += v;
            case "tf" -> (o, v) -> o.tf += v;
            case "tuck" -> (o, v) -> o.tuck += v;
            case "cross" -> (o, v) -> o.cross += v;
            case "vane" -> (o, v) -> o.vane += v;
            default -> throw new IllegalArgumentException(name);
        };
        int i = Integer.parseInt(part[1]);
        return switch (part[0]) {
            case "pos" -> (o, v) -> o.pos[i] += v;
            case "rot" -> (o, v) -> o.rot[i] += v;
            case "chest" -> (o, v) -> o.chest[i] += v;
            case "pelvis" -> (o, v) -> o.pelvis[i] += v;
            case "head" -> (o, v) -> o.head[i] += v;
            case "np" -> (o, v) -> o.np[i] += v;
            case "ny" -> (o, v) -> o.ny[i] += v;
            case "nr" -> (o, v) -> o.nr[i] += v;
            case "tp" -> (o, v) -> o.tp[i] += v;
            case "ty" -> (o, v) -> o.ty[i] += v;
            case "leg" -> (o, v) -> o.leg[i] += v;
            default -> throw new IllegalArgumentException(name);
        };
    }
}
