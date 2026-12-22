package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * What a blow does when it lands.
 *
 * @param damage    raw health before any mitigation
 * @param kind      physical blows and celestial manifestations pierce armour differently
 * @param knockback strength of the push away from the blow (the victim's own resistance still applies)
 * @param heavy     a blocked heavy blow deals nothing but breaks the guard
 * @param group     within one move, a victim is struck once per group (a fist and its own shockwave share one)
 */
public record Hit(float damage, Kind kind, double knockback, boolean heavy, int group) {
    public enum Kind { PHYSICAL, CELESTIAL }

    public static Hit physical(float damage) {
        return new Hit(damage, Kind.PHYSICAL, 0, false, 0);
    }

    public static Hit celestial(float damage) {
        return new Hit(damage, Kind.CELESTIAL, 0, false, 0);
    }

    public Hit knockback(double strength) {
        return new Hit(damage, kind, strength, heavy, group);
    }

    /** Makes it a heavy blow. */
    public Hit heavyBlow() {
        return new Hit(damage, kind, knockback, true, group);
    }

    public Hit group(int id) {
        return new Hit(damage, kind, knockback, heavy, id);
    }
}
