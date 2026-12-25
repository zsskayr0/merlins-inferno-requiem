package dev.zsskayr.merlins_inferno.entity.wyvern;

import net.minecraft.world.phys.Vec3;

/**
 * One wave of pressed air out of a gust: it runs ahead of the mouth that let it go, which goes on by {@code carried} a tick,
 * and slows as it widens. The side that hurts and the side that draws both read it here.
 */
public record WindPulse(Vec3 from, Vec3 along, Vec3 carried, double reach, double widens) {
    /** Out of a breath of that shape: a wave opens somewhat wider than a stream. */
    public static WindPulse of(Vec3 from, Vec3 along, Vec3 carried, BreathShape shape) { return new WindPulse(from, along, carried, shape.reach(), shape.widens() * 1.3 + .04); }
    /** Ticks from one to the next, and those each takes to be spent. */
    public static final int EVERY = 10, LASTS = 10;

    /** Blocks past the mouth its front has come after so many ticks. */
    public double ahead(double ticks) { return reach * (1 - Math.pow(1 - Math.clamp(ticks / LASTS, 0, 1), 1.7)); }
    public Vec3 mouth(double ticks) { return from.add(carried.scale(ticks)); }
    public Vec3 front(double ticks) { return mouth(ticks).add(along.scale(ahead(ticks))); }
    /** How wide its ring is drawn that far out, and how far from its middle it strikes. */
    public double wide(double ahead) { return .9 + widens * ahead; }
    public double strikes(double ahead) { return 1.8 + widens * .9 * ahead; }
    /** Whether something that far from the mouth, itself {@code wide} to each side, is in the way of the wave at all. */
    public boolean meets(Vec3 to, double wide) {
        double far = to.dot(along);
        return far > -wide && to.subtract(along.scale(far)).length() - wide <= strikes(Math.max(0, far));
    }
    /**
     * Whether its front goes over a thing in the tick that ends at {@code ticks}, the thing being that far from the mouth by
     * then: behind it, when the mouth itself has gone by in the same tick.
     */
    public boolean passes(double far, double ticks) {
        double before = far + Math.max(0, carried.dot(along));
        return far <= ahead(ticks) && before >= Math.max(0, ahead(ticks - 1) - 1);
    }
}
