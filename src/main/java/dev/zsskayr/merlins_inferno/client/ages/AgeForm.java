package dev.zsskayr.merlins_inferno.client.ages;

import static dev.zsskayr.merlins_inferno.client.ages.Turn.*;

import java.util.HashMap;
import java.util.Map;

/** Which part of an animal goes by which of its curves: how thick and how long each bone is, how far a tooth or a plate is out. */
enum AgeForm {
    HYDE {
        private static final double EYE = -24;

        /** {thick, long}, or {x, y, z} for a skin that has no direction of its own. */
        @Override double[] bone(String n, Map<String, Double> g) {
            double torso = g.get("torso"), torsoG = g.get("torsoG"), leg = g.get("leg"), legG = g.get("legG");
            if (n.equals("root")) return both(1);
            if (n.equals("body") || n.contains("anchor")) return new double[]{torsoG, torso};
            if (n.equals("pelvis")) return new double[]{g.get("rump"), torso};
            if (n.equals("neck")) return new double[]{lerp(g.get("neckG"), g.get("head"), .35), g.get("neck")};
            if (n.equals("head") || n.equals("jaw")) return both(g.get("head"));
            if (n.startsWith("ear")) return both(g.get("head") * g.get("ear"));
            if (n.startsWith("spread")) return both(legG);
            if (n.startsWith("front") || n.startsWith("hind")) return new double[]{legG, leg};
            if (n.startsWith("forearm") || n.startsWith("shin") || n.startsWith("hock")) return new double[]{legG * (1 + .04 * Math.min(1, Math.abs(legG - 1) * 10)), leg};
            if (n.startsWith("hand") || n.startsWith("foot")) return both(g.get("foot") * lerp(legG, 1, .5));
            if (n.startsWith("patagium")) return new double[]{1, leg, torso};
            if (n.startsWith("tail")) return new double[]{g.get("tailG"), g.get("tail")};
            return both(1);
        }
        @Override double[] part(String kind, Map<String, Double> g) {
            return switch (kind) {
                case "mane" -> new double[]{g.get("mane"), g.get("mane")};
                case "eye" -> new double[]{g.get("eye") * lerp(1, g.get("eye"), .45), g.get("eye")};
                case "tooth" -> new double[]{g.get("tooth"), lerp(g.get("tooth"), 1, .7)};
                case "claw" -> new double[]{g.get("claw"), lerp(g.get("claw"), 1, .5)};
                default -> both(g.get(kind));
            };
        }
        /** The muzzle of a young one is short and slight; the rest of its head is as it is. */
        @Override double[] warp(String n, double[] p, Map<String, Double> g) { return muzzle(n, p, g, EYE, 2, 5, 22.4); }
        @Override Map<String, Double> whole(Map<String, Double> g) { return null; }
    },
    KRANDAL {
        private static final double EYE = -62;

        @Override double[] bone(String n, Map<String, Double> g) {
            double torso = g.get("torso"), torsoG = g.get("torsoG"), neckG = g.get("neckG"), leg = g.get("leg"), legG = g.get("legG"), head = g.get("head"), fore = g.get("fore");
            if (n.equals("root")) return both(1);
            if (n.equals("body") || n.equals("mount_anchor") || n.equals("pelvis")) return new double[]{torsoG, torso};
            if (n.equals("thorax")) return new double[]{lerp(torsoG, neckG, lerp(.7, .25, fore)), torso};
            if (n.equals("neck")) return new double[]{lerp(neckG, head, .35), g.get("neck")};
            if (n.equals("nape")) return new double[]{lerp(neckG, head, .7), g.get("neck")};
            if (n.equals("head") || n.equals("jaw")) return both(head);
            if (n.startsWith("operculum")) return both(head * g.get("gill"));
            boolean arm = n.startsWith("scapula") || n.startsWith("upper_arm") || n.startsWith("forearm") || n.startsWith("hand") || n.startsWith("fore_");
            double out = arm ? fore : g.get("hind");
            if (n.startsWith("scapula")) return both(lerp(torsoG, legG, .5) * lerp(.35, 1, out));
            if (n.startsWith("upper_arm") || n.startsWith("forearm") || n.startsWith("thigh") || n.startsWith("shin") || n.startsWith("hock")) return new double[]{legG * out, leg * out};
            if (n.startsWith("hand") || n.startsWith("foot") || n.startsWith("fore_digits") || n.startsWith("hind_digits")) return both(g.get("foot") * lerp(legG, 1, .4) * out);
            if (n.startsWith("tail")) return new double[]{lerp(torsoG, g.get("tailG"), ease((n.charAt(n.length() - 1) - '0') / 3.0)), g.get("tail")};
            if (n.startsWith("fin")) return both(g.get("tailG") * g.get("fin"));
            return both(1);
        }
        @Override double[] part(String kind, Map<String, Double> g) {
            double v = g.get(kind);
            return switch (kind) {
                case "scute" -> new double[]{v, lerp(1, v, v > 1 ? .12 : .45)};
                case "fin" -> new double[]{v, 1};
                case "tusk" -> new double[]{v, lerp(v, 1, .4 * ease((v - .04) / .2))};
                case "tooth" -> new double[]{v, lerp(v, 1, .5 * ease((v - .05) / .3))};
                case "eye" -> new double[]{v * lerp(1, v, .5), lerp(1, v, .55)};
                case "brow" -> new double[]{v, lerp(1, v, .4)};
                default -> both(v);
            };
        }
        @Override double[] warp(String n, double[] p, Map<String, Double> g) { return muzzle(n, p, g, EYE, 3, 12, 19); }
        /** Where its body rides is not a matter of legs it has not got yet. */
        @Override Map<String, Double> whole(Map<String, Double> g) {
            if (g.get("hind") >= 1 && g.get("fore") >= 1) return null;
            Map<String, Double> all = new HashMap<>(g);
            all.put("hind", 1D);
            all.put("fore", 1D);
            return all;
        }
    };

    abstract double[] bone(String name, Map<String, Double> stage);
    /** {how far it is out, how wide it is}. */
    abstract double[] part(String kind, Map<String, Double> stage);
    abstract double[] warp(String bone, double[] point, Map<String, Double> stage);
    /** The stage it is set on the ground as, where that is not its own. */
    abstract Map<String, Double> whole(Map<String, Double> stage);

    private static double[] both(double v) { return new double[]{v, v}; }
    private static double[] muzzle(String n, double[] p, Map<String, Double> g, double eye, double over, double wide, double middle) {
        if (!n.equals("head") && !n.equals("jaw") || p[2] > eye + over) return p;
        double t = lerp(1, g.get("thin"), ease((eye + over - p[2]) / wide));
        return new double[]{p[0] * t, middle + (p[1] - middle) * t, p[2] < eye ? eye + (p[2] - eye) * g.get("snout") : p[2]};
    }
}
