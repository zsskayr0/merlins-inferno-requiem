package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeRoute;
import net.minecraft.client.Minecraft;

/**
 * Where a ridden Hyde, or a Courser, is by the time what is asked of it now is done. It runs on the server; here it is drawn some ticks behind,
 * which at a sprint is as many metres: steered by what is seen, it would turn for a trunk when it is already in it.
 */
public final class HydeWhere {
    /** Ticks on the way there and back with nothing between them; and the most made up for. */
    private static final double LATE = 1, LATEST = 6;
    /** Further than this in a tick it was set down somewhere else. */
    private static final double JUMP = 6;

    private final CreatureMount mob;
    /** Its pace is taken over so many ticks: what the server says comes now none and now two at once. */
    private static final int OVER = 4;
    private final double[] wentX = new double[OVER], wentZ = new double[OVER];
    private double toX, toZ, x, y, z, speed;
    private int ticks;
    private boolean known;

    public HydeWhere(CreatureMount mob) { this.mob = mob; }

    /** Once a tick. */
    public void tick(HydeRoute.Land land) {
        double nowX = mob.lerpTargetX(), nowZ = mob.lerpTargetZ(), dx = nowX - toX, dz = nowZ - toZ;
        if (!known || Math.hypot(dx, dz) > JUMP) {
            java.util.Arrays.fill(wentX, 0);
            java.util.Arrays.fill(wentZ, 0);
            dx = dz = 0;
        }
        known = true;
        wentX[ticks % OVER] = dx;
        wentZ[ticks++ % OVER] = dz;
        dx = dz = 0;
        for (int i = 0; i < OVER; i++) {
            dx += wentX[i] / OVER;
            dz += wentZ[i] / OVER;
        }
        speed = Math.hypot(dx, dz);
        toX = nowX;
        toZ = nowZ;
        x = nowX;
        y = mob.lerpTargetY();
        z = nowZ;
        // only as far as there is room to have come
        for (double late = Math.min(LATEST, LATE + ping() / 50.0); late >= .5; late /= 2) {
            double px = nowX + dx * late, pz = nowZ + dz * late, stands = land.stand((int) Math.round(px), (int) Math.round(pz), y);
            if (Double.isNaN(stands)) continue;
            x = px;
            z = pz;
            if (mob.onGround() && Math.abs(stands - y) < 1.1) y = stands;
            break;
        }
    }
    private static int ping() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.hasSingleplayerServer() || mc.player == null) return 0;
        var info = mc.player.connection.getPlayerInfo(mc.player.getUUID());
        return info == null ? 0 : Math.max(0, info.getLatency());
    }
    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return mob.lerpTargetYRot(); }
    /** Blocks a tick. */
    public double speed() { return speed; }
}
