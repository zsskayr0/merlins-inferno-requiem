package dev.zsskayr.merlins_inferno.mark.prophet;

/**
 * The Divine Smite's numbers, free of the game.
 * <p>
 * The Smite does not read the weapon in hand when it is called: it echoes the punishment the bearer already dealt the target
 * ({@link EchoLedger}), so swapping to a heavier weapon right before changes nothing, slow and fast weapons come out alike (it is
 * damage over time, not per blow), and arrows count as blows do. In multiplayer the Echo is shared: every
 * Prophet's on the foe is added up and spent together. Whatever the blows already carried (Holy, the Covenant, a
 * route's bonuses) is in the Echo and is not added again.
 */
public final class SmiteMath {
    private SmiteMath() {
    }

    /** The level a Smite counts for a target whose Sanctified has this amplifier: higher levels from other sources stop at the cap. */
    public static int countedLevel(int amplifier, ProphetSettings s) {
        return Math.max(0, Math.min(amplifier + 1, s.smiteLevelCap()));
    }

    /**
     * The Smite's damage before any demon bonus: the Echo (between floor and the Circle's cap) times base + perLevel x level. The
     * Echo is the one shared by every Prophet on the foe, so the cap holds for all of them together, however many they are.
     */
    public static double baseDamage(double echo, int level, int circle, ProphetSettings s) {
        double clamped = Math.max(s.echoFloor(), Math.min(s.echoCap(circle), Double.isFinite(echo) ? echo : 0.0));
        return clamped * (s.smiteBase() + s.smitePerLevel() * Math.max(0, level));
    }

    public static double forTarget(double base, boolean demon, ProphetSettings s) {
        return demon ? base * s.demonMultiplier() : base;
    }

    /** What one leap deals to a foe near the struck one. */
    public static double leap(double base, boolean demon, ProphetSettings s) {
        return forTarget(base * s.chainFraction(), demon, s);
    }

    /** Fervor IV: the light ignores armor. Read from the Fervor held right before the Smite paid. */
    public static boolean pierces(int fervorBefore, ProphetSettings s) {
        return fervorBefore >= s.piercingFervor();
    }

    /** Fervor V, or any Smite on a demon: it leaps. Read from the Fervor held right before the Smite paid. */
    public static boolean leaps(int fervorBefore, boolean demonStruck, ProphetSettings s) {
        return s.chainMaxTargets() > 0 && (fervorBefore >= s.chainFervor() || demonStruck);
    }
}
