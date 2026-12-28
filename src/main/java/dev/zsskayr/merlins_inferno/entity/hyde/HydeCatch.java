package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Called by an owner on the run it does not come up to them and stand: it comes as fast as it can, onto their course, and runs
 * along; as they jump it takes them on its back and goes on with them. The wyverns do the same in the air (see FlightCatch).
 * Server only and never saved.
 */
public final class HydeCatch {
    /** How near it takes them, on top of half its own width, and how near it is beside them, in blocks. */
    static final double TAKES = 2.5, NEAR = 5;
    /** What counts as running, in blocks a tick, and ticks either is still believed of them between two strides or two jumps. */
    static final double RUNS = .18;
    private static final int RUNNING = 12, JUMPING = 15;
    /** How far off their course it may face as it takes them, in degrees, and the ticks beside them after which it takes them as they come. */
    static final double ALONG = 60;
    static final int PATIENCE = 20;
    /** In front of them it lets them come up, from so near. */
    private static final double BEFORE = 14;
    /** How far to their side it runs while they do not jump, and what it adds to their pace for each block it is behind. */
    private static final double BESIDE = 2.2, CLOSES = .14;
    /** It lights its fire for the way from so far off, and puts it out this near. */
    private static final double LIGHTS = 20, DIES = 12;
    /** Ticks it goes on by itself at most, until its rider has the reins. */
    private static final int CARRIES = 20;

    private final HydeEntity mob;
    private Vec3 was;
    private double goingX, goingZ;
    private int seen = -100, running, jumping, near, carries;
    private boolean lit;
    private float yaw;

    HydeCatch(HydeEntity mob) { this.mob = mob; }

    /** Where to run to now, in the world, and how fast, in blocks a tick. */
    public record Lead(double x, double z, double pace) {}
    /**
     * The way onto the course of somebody running from {@code px}, {@code pz}, so many blocks a tick each way, for one at {@code x},
     * {@code z}: from behind it comes up with them, from in front it turns round before them and lets them come.
     */
    public static Lead lead(double x, double z, double px, double pz, double goingX, double goingZ, boolean jumps, double fastest) {
        double theirs = Math.max(1e-6, Math.hypot(goingX, goingZ)), ux = goingX / theirs, uz = goingZ / theirs;
        double rx = x - px, rz = z - pz, off = Math.hypot(rx, rz), ahead = rx * ux + rz * uz, side = rx * -uz + rz * ux;
        double aside = jumps ? 0 : side < 0 ? -BESIDE : BESIDE;
        if (ahead > 1 && off < BEFORE)
            return new Lead(px + ux * (ahead + 8) - uz * aside, pz + uz * (ahead + 8) + ux * aside, theirs * Math.clamp(1 - ahead / 8, .15, .85));
        double pace = theirs + Math.max(0, off - (jumps ? 1 : TAKES)) * CLOSES;
        if (jumps) pace = Math.max(pace, HydeLocomotion.RUN_SPEED);
        pace = Math.min(pace, fastest);
        double on = ahead > 1 ? 6 : 3 + theirs * Math.min(40, off / Math.max(.2, pace - theirs));
        return new Lead(px + ux * on - uz * aside, pz + uz * on + ux * aside, pace);
    }
    /** Whether it takes them now, {@code off} blocks away: {@code turned} is how far it faces from their course, in degrees. */
    public static boolean takes(double off, double half, double turned, int near) { return off < TAKES + half && (Math.abs(turned) < ALONG || near >= PATIENCE); }

    /** Once a tick while it is called: whether they are on the run, and it is to take them as they go. */
    boolean after(Player owner) {
        if (mob.tickCount - seen > 2) forget();
        seen = mob.tickCount;
        Vec3 at = owner.position();
        if (was != null) {
            // it comes in packets, some ticks none and some two at once
            goingX += (at.x - was.x - goingX) * .25;
            goingZ += (at.z - was.z - goingZ) * .25;
        }
        was = at;
        if (owner.isSprinting() && Math.hypot(goingX, goingZ) > RUNS) running = RUNNING;
        else if (running > 0) running--;
        if (aloft(owner)) jumping = JUMPING;
        else if (jumping > 0) jumping--;
        return running > 0 && Math.hypot(goingX, goingZ) > RUNS / 2 && willing(owner);
    }
    private static boolean aloft(Player owner) { return !owner.onGround() && !owner.isInWater() && !owner.isInLava() && !owner.onClimbable(); }
    /** As the wyverns, only one that is Bonded does it; and only for somebody on their own legs, with room over them. */
    private boolean willing(Player owner) {
        return mob.friendship() == CreatureBond.Friendship.BONDED && mob.rideable() && !mob.down() && !mob.isVehicle() && !mob.isPassenger() && !mob.isInWater()
                && mob.mayRide(owner) && owner.isAlive() && !owner.isPassenger() && !owner.isSpectator() && !owner.isShiftKeyDown() && !owner.isFallFlying()
                && !owner.getAbilities().flying && !owner.isInWater()
                && owner.level().noCollision(owner, owner.getBoundingBox().expandTowards(0, 1.45 * mob.getScale(), 0));
    }
    /** Where to go now; {@code sprint} and {@code low}: the most it does on its legs, and alight. */
    Lead lead(Player owner, double sprint, double low) {
        return lead(mob.getX(), mob.getZ(), owner.getX(), owner.getZ(), goingX, goingZ, jumping > 0, lit ? low : sprint);
    }
    /** Whether it burns low to be there sooner: it gives breath for that, never blood. */
    boolean lights(double off, boolean may, int breath, int most) { return lit = may && off > (lit ? DIES : LIGHTS) && HydeFlame.kindles(lit, HydeFlame.Burn.LOW, breath, most); }

    /** Takes them if it can now, and keeps the pace the two of them have. */
    boolean take(Player owner, double most) {
        double off = mob.distanceTo(owner);
        near = off < NEAR ? near + 1 : 0;
        float course = HydeJourney.yaw(goingX, goingZ);
        if (!aloft(owner) || !takes(off, mob.getBbWidth() / 2, HydeLocomotion.wrap(course - mob.getYRot()), near) || !mob.hasLineOfSight(owner)) return false;
        double pace = Math.min(most, Math.max(HydeLocomotion.RUN_SPEED, Math.max(mob.groundSpeed(), Math.hypot(goingX, goingZ))));
        if (!mob.carryOff(owner)) return false;
        yaw = course;
        carries = CARRIES;
        double[] on = HydeJourney.ahead(course);
        mob.setYRot(course);
        mob.setDeltaMovement(on[0] * pace, mob.getDeltaMovement().y, on[1] * pace);
        forget();
        return true;
    }
    /** Once a tick. */
    void tick() { if (carries > 0 && (--carries == 0 || !mob.isVehicle())) carries = 0; }
    /** Its rider is up and nothing has come from them yet: it goes on as they went. */
    public boolean carries() { return carries > 0; }
    public HydeInputBuffer.Sample reins() { return new HydeInputBuffer.Sample(HydeEscape.run(yaw), false, false, Jump.NONE); }

    private void forget() {
        was = null;
        goingX = goingZ = 0;
        running = jumping = near = 0;
        lit = false;
    }
}
