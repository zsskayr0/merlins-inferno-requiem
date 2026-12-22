package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * What the target has been doing over the last couple of seconds, fed once a tick. It is the difference between choosing a
 * blow at random and answering the fight: someone backing off is chased, a raised shield is broken, a drawn bow is evaded.
 * Nothing here reads an input before it shows in the world; every answer still plays its whole warning.
 */
public final class TargetRead {
    /** A snapshot for {@link Situation}. */
    public record View(boolean retreating, boolean circling, boolean blocking, boolean healing, boolean ranged,
                       boolean airborne, int hiddenTicks, int unreachableTicks) {
        public static final View NONE = new View(false, false, false, false, false, false, 0, 0);
    }

    private static final int SPAN = 40;
    private final double[] distances = new double[SPAN];
    private final double[] bearings = new double[SPAN];
    private int samples, cursor;
    private int blocking, healing, ranged, airborne, hidden, unreachable;

    public void reset() {
        samples = cursor = blocking = healing = ranged = airborne = hidden = unreachable = 0;
    }

    /**
     * @param worldBearing direction from the body to the target in world degrees (not relative to its facing), so
     *                     circling is told apart from the body turning
     */
    public void feed(double distance, double worldBearing, boolean isBlocking, boolean isHealing, boolean isRanged,
                     boolean offGround, boolean sight, boolean reachable) {
        distances[cursor] = distance;
        bearings[cursor] = worldBearing;
        cursor = (cursor + 1) % SPAN;
        samples = Math.min(SPAN, samples + 1);
        blocking = isBlocking ? blocking + 1 : 0;
        healing = isHealing ? healing + 1 : 0;
        ranged = isRanged ? ranged + 1 : Math.max(0, ranged - 1);
        airborne = offGround ? airborne + 1 : 0;
        hidden = sight ? 0 : hidden + 1;
        unreachable = reachable || sight ? 0 : unreachable + 1;
    }

    private double ago(double[] ring, int ticks) {
        return ring[Math.floorMod(cursor - 1 - ticks, SPAN)];
    }

    public View view() {
        boolean retreating = false, circling = false;
        if (samples >= 20) {
            retreating = ago(distances, 0) - ago(distances, 19) >= 2;
            circling = Math.abs(Contacts.wrap(ago(bearings, 0) - ago(bearings, 19))) >= 35 && ago(distances, 0) < 10;
        }
        return new View(retreating, circling, blocking >= 10, healing >= 8, ranged >= 5, airborne >= 15, hidden, unreachable);
    }
}
