package dev.zsskayr.merlins_inferno.block.tomb;

import net.minecraft.util.Mth;

/**
 * How the lid of a sealed sarcophagus or coffin moves, from the generated tables ({@link FuneraryShapes}): it slides by
 * {@code t} and turns by {@code r} (degrees about x, then y, then z) around the pivot {@code c}, all in model pixels with
 * the head end to the north. The turn only starts once the slide passes {@code tiltStart}, so a long lid can slide off
 * its rim first and tip over the edge after. Shared by the server (timing, where the dust and the sleeper come out) and
 * the renderer, which applies the same transform to the lid models. A coffin's wooden lid is {@code hinged}: it only
 * turns, and swings quickly instead of grinding.
 */
public final class FuneraryLid {
    public final int openTicks;
    public final int closeTicks;
    private final double tx, ty, tz;
    public final float rx, ry, rz;
    public final double cx, cy, cz;
    private final double tiltStart;
    private final double lift;
    /** The closed lid's bounds in model pixels. */
    public final double x1, y1, z1, x2, y2, z2;
    public final boolean hinged;

    FuneraryLid(double[] v) {
        this.openTicks = (int) v[0];
        this.closeTicks = (int) v[1];
        this.tx = v[2];
        this.ty = v[3];
        this.tz = v[4];
        this.rx = (float) v[5];
        this.ry = (float) v[6];
        this.rz = (float) v[7];
        this.cx = v[8];
        this.cy = v[9];
        this.cz = v[10];
        this.tiltStart = v[11];
        this.lift = v[12];
        this.x1 = v[13];
        this.y1 = v[14];
        this.z1 = v[15];
        this.x2 = v[16];
        this.y2 = v[17];
        this.z2 = v[18];
        this.hinged = v.length > 19 && v[19] == 1;
    }

    /**
     * Progress (0 closed, 1 open, linear in time) to how far the lid has moved: the stone barely creeps while it
     * breaks loose, then slides and slows to rest. Closing runs it backwards, so the lid comes down slowly and settles.
     * A hinged lid catches for a moment as it unsticks, then swings up and settles with a small bounce.
     */
    public float ease(float progress) {
        if (this.hinged) {
            if (progress <= 0.1F) {
                return 0.04F * (progress / 0.1F);
            }
            float u = (progress - 0.1F) / 0.9F;
            float e = 1.0F - (1.0F - u) * (1.0F - u) * (1.0F - u);
            return 0.04F + 0.96F * e + 0.05F * Mth.sin((float) Math.PI * u) * u * u * (1.0F - u) * 4.0F;
        }
        float s = 0.16F;
        if (progress <= s) {
            return 0.025F * (progress / s);
        }
        float u = (progress - s) / (1.0F - s);
        return 0.025F + 0.975F * (u * u * (3.0F - 2.0F * u));
    }

    /** Whether the stone is still breaking loose (or settling, when closing): the slow, grinding part. Never for wood. */
    public boolean isStraining(float progress) {
        return !this.hinged && progress > 0.0F && progress < 0.16F;
    }

    /** How much of the turn applies at this eased slide. */
    public float tilt(float eased) {
        return (float) Mth.clamp((eased - this.tiltStart) / (1.0 - this.tiltStart + 1.0E-6), 0.0, 1.0);
    }

    public double slideX(float eased) {
        return this.tx * eased;
    }

    public double slideY(float eased) {
        return this.ty * eased + this.lift * Math.sin(Math.PI * eased);
    }

    public double slideZ(float eased) {
        return this.tz * eased;
    }

    /** Where a point of the closed lid (model pixels) is at this eased slide: c + T + Rz Ry Rx (p - c). */
    public double[] move(float eased, double x, double y, double z) {
        float k = tilt(eased);
        double px = x - this.cx, py = y - this.cy, pz = z - this.cz;
        double a = Math.toRadians(this.rx * k);
        double ny = py * Math.cos(a) - pz * Math.sin(a);
        double nz = py * Math.sin(a) + pz * Math.cos(a);
        py = ny;
        pz = nz;
        a = Math.toRadians(this.ry * k);
        double nx = px * Math.cos(a) + pz * Math.sin(a);
        nz = -px * Math.sin(a) + pz * Math.cos(a);
        px = nx;
        pz = nz;
        a = Math.toRadians(this.rz * k);
        nx = px * Math.cos(a) - py * Math.sin(a);
        ny = px * Math.sin(a) + py * Math.cos(a);
        return new double[] {nx + this.cx + slideX(eased), ny + this.cy + slideY(eased), pz + this.cz + slideZ(eased)};
    }

    /** Ticks for a full stroke in one direction. */
    public int ticks(boolean opening) {
        return opening ? this.openTicks : this.closeTicks;
    }
}
