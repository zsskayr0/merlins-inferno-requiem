package dev.zsskayr.merlins_inferno.entity.combat.kernel;

/**
 * What the body knows about its fight this tick. Free of the world, so choices can be tested.
 *
 * @param distance     horizontal, centre to centre
 * @param gap          horizontal, between the two hitboxes
 * @param bearing      degrees from the body's facing to the target: 0 ahead, positive to its right
 * @param heightDiff   target feet minus the body's feet
 * @param sight        direct line of sight
 * @param corridor     the body fits all the way along the straight line to the target
 * @param sky          room to rise, and a clear fall onto the target's ground
 * @param targetGround the target stands on (or just above) solid ground
 * @param leftFree     room for a sidestep to the body's left
 * @param rightFree    and to its right
 * @param backFree     room to hop back
 * @param airborne     the body itself is flying
 * @param crowd        enemies within arm's reach
 * @param phase        1, 2 or 3
 * @param read         what the target has been doing lately
 */
public record Situation(double distance, double gap, double bearing, double heightDiff, boolean sight, boolean corridor,
                        boolean sky, boolean targetGround, boolean leftFree, boolean rightFree, boolean backFree,
                        boolean airborne, int crowd, int phase, TargetRead.View read) {
    public boolean ahead(double halfDeg) {
        return Math.abs(bearing) <= halfDeg;
    }

    public boolean level(double tolerance) {
        return Math.abs(heightDiff) <= tolerance;
    }
}
