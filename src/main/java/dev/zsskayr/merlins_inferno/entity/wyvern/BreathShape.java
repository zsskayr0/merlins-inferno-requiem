package dev.zsskayr.merlins_inferno.entity.wyvern;

import net.minecraft.world.phys.Vec3;

/**
 * The room a held breath takes up: how far it goes, how wide it leaves the mouth, how much it widens with every block, and how
 * hard it strikes. On the wing it is wide and goes far, so that nothing has to be flown up to; on the ground it is narrow and
 * strikes harder. The side that hurts and the side that draws both read it here.
 */
public record BreathShape(double reach, double mouth, double widens, float force) {
    /** How much further it goes on the wing: held, and as a single shot. */
    public static final double FURTHER = 2.5, SHOT_FURTHER = 1.8;
    /** How much harder it strikes on the ground. */
    public static final float HARDER = 1.5F;
    /** How far to a side of its way a single shot still finds something, on the ground and on the wing. */
    static final double SHOT_WIDE = .9, SHOT_WIDER = 2.4;

    /** {@code reach} as it is on the ground. */
    public static BreathShape of(double reach, boolean flying) {
        return flying ? new BreathShape(reach * FURTHER, 1.4, .17, 1) : new BreathShape(reach, .9, .07, HARDER);
    }
    /** From its middle to its edge, so far from the mouth. */
    public double wide(double far) { return mouth + widens * Math.max(0, far); }
    /** Whether something that far from the mouth, itself {@code half} to each side, is in it. */
    public boolean holds(Vec3 to, Vec3 along, double half) {
        double far = to.dot(along);
        return far >= 0 && far <= reach + half && to.subtract(along.scale(far)).length() - half <= wide(far);
    }
}
