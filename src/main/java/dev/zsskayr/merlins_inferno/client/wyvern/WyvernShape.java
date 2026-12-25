package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.EnumMap;
import java.util.Map;

/**
 * What its age makes of the look of a wyvern, each against the adult's: how long and how thick its parts are for one of its size,
 * how far its horns and its spines have come out of where they grow, and what has become of its colours.
 */
final class WyvernShape {
    enum Of {
        HEAD(1.62, 1.34, 1.13, 1.04, 1, 1.04, 1.13, 1.20, 1.25), EYE(1.34, 1.2, 1.08, 1.03, 1, .95, .89, .85, .81), SNOUT(.70, .84, .95, .99, 1, 1.015, 1.03, 1.045, 1.06),
        NECK(.66, .90, 1, 1.01, 1, 1, 1, 1, 1), NECK_WIDE(1.10, .90, .90, .95, 1, 1.06, 1.12, 1.17, 1.21), TORSO(.86, .93, .97, .99, 1, 1.01, 1.02, 1.03, 1.04), TORSO_WIDE(1.06, .88, .88, .94, 1, 1.07, 1.14, 1.20, 1.25),
        TAIL(.62, .84, .95, .99, 1, 1, 1.01, 1.02, 1.03), TAIL_WIDE(1.12, .92, .90, .95, 1, 1.06, 1.12, 1.17, 1.21), LEG(.84, 1.12, 1.08, 1.03, 1, 1, .99, .98, .97), LEG_WIDE(1.32, 1.08, .95, .97, 1, 1.05, 1.11, 1.16, 1.20),
        FOOT(1.38, 1.28, 1.12, 1.04, 1, 1.01, 1.03, 1.05, 1.07), ARM(.80, 1.02, 1.03, 1.01, 1, 1, 1, 1, 1), ARM_WIDE(1.22, 1.02, .94, .97, 1, 1.05, 1.10, 1.14, 1.18), FINGER(.44, .72, .93, .99, 1, 1.01, 1.02, 1.03, 1.04),
        FINGER_WIDE(.86, .86, .92, .97, 1, 1.05, 1.10, 1.14, 1.18), TOOTH(.30, .52, .80, .94, 1, 1.03, 1.06, 1.08, 1.10), HORN(.12, .38, .70, .90, 1, 1.06, 1.09, 1.12, 1.15), SPINE(.10, .36, .70, .90, 1, 1.14, 1.32, 1.46, 1.58),
        FAN(.50, .74, .92, .98, 1, 1.03, 1.06, 1.09, 1.12);
        private final WyvernAge.Curve curve;
        Of(double... y) { curve = new WyvernAge.Curve(y); }
    }
    /** How much of the dark it is born in is left, how much of its colour has gone, and how worn its skin is. */
    private static final WyvernAge.Curve DARK = new WyvernAge.Curve(1, .15, 0, 0, 0, 0, 0, 0, 0), PALE = new WyvernAge.Curve(0, 0, 0, 0, 0, 0, .103, .196, .272), WORN = new WyvernAge.Curve(0, 0, 0, 0, 0, 0, .34, .68, 1);
    static double dark(double days) { return DARK.at(days); }
    static double pale(double days) { return PALE.at(days); }
    static double worn(double days) { return WORN.at(days); }

    private final Map<Of, Double> is = new EnumMap<>(Of.class);
    WyvernShape(WyvernSpecies kind, double days) {
        for (Of of : Of.values()) is.put(of, of.curve.at(days));
        // the head goes with the horns: the longer they are on an old one, the more of it there is to carry them
        double head = is.get(Of.HEAD) - 1;
        if (days > WyvernAge.ADULT) {
            is.put(Of.HEAD, 1 + head * (kind == WyvernSpecies.BOREAL ? 1.45 : kind == WyvernSpecies.SOLSTICE ? 1 : .6));
            if (kind == WyvernSpecies.BOREAL) is.put(Of.HORN, 1.0);
        } else if (kind == WyvernSpecies.BOREAL) is.put(Of.HEAD, 1 + head * .5);
    }
    double get(Of of) { return is.get(of); }

    /** How thick a bone of this name is, and how long, on one with so many joints in its tail. */
    double[] bone(String name, int tail) {
        int joint = name.matches("(neck|tail)_\\d+.*") ? Integer.parseInt(name.replaceAll("^\\D+(\\d+).*$", "$1")) : 0;
        if (name.matches("(root|body|chest|pelvis|rider|passenger|saddle|armor|web_root|top_root).*"))
            return name.matches(".*(spines|anchor|root_).*") ? both(Of.TORSO_WIDE) : of(Of.TORSO_WIDE, Of.TORSO);
        if (name.startsWith("neck")) {
            double wide = mix(get(Of.TORSO_WIDE), get(Of.NECK_WIDE), smooth(joint / 3.0));
            return new double[]{joint > 3 ? mix(wide, get(Of.HEAD), (joint - 3) * .16) : wide, get(Of.NECK)};
        }
        if (name.matches("(eye|pupil|lid).*")) return both(get(Of.HEAD) * get(Of.EYE));
        if (name.matches("(head|jaw|brow|horns|breath|hood).*")) return both(Of.HEAD);
        if (name.startsWith("petal")) return both(get(Of.HEAD) * get(Of.FAN));
        if (name.startsWith("tail")) return new double[]{mix(get(Of.TORSO_WIDE), get(Of.TAIL_WIDE), smooth(joint * 2.5 / tail)), get(Of.TAIL)};
        if (name.matches("(thigh|shin|ankle).*")) return of(Of.LEG_WIDE, Of.LEG);
        if (name.startsWith("foot")) return both(Of.FOOT);
        if (name.matches(".*(arm|hand)_[RL]") && !name.startsWith("skin"))
            return new double[]{name.startsWith("top_") ? mix(get(Of.ARM_WIDE), get(Of.FINGER_WIDE), .8) : get(Of.ARM_WIDE), get(Of.ARM)};
        if (name.contains("claws")) return both(name.startsWith("top_") ? get(Of.FINGER_WIDE) * .8 : (get(Of.FOOT) + get(Of.ARM_WIDE)) / 2);
        if (name.matches("(top_)?finger.*")) return of(Of.FINGER_WIDE, Of.FINGER);
        if (name.matches("(canard|fin).*")) return both(Of.FAN);
        return both(1);
    }
    private double[] of(Of wide, Of along) { return new double[]{get(wide), get(along)}; }
    private double[] both(Of of) { return both(get(of)); }
    private static double[] both(double k) { return new double[]{k, k}; }
    private static double mix(double a, double b, double t) { return a + (b - a) * t; }
    static double smooth(double t) { t = Math.clamp(t, 0, 1); return t * t * (3 - 2 * t); }
}
