package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** What a mount that was let wander keeps to: its home while it is within reach of that, or else its owner, unless it has lost sight of them (see {@link WyvernHome}). */
public final class Roaming {
    private static final String HOMED = "MountHomed", HOMING = "MountHoming";
    /** Blocks from its home at which one that was sent there has arrived, and from its owner up to which the land it crosses on its way is kept alive. */
    static final double ARRIVED = 12, SEEN = 320;
    private final CreatureMount mob;
    private boolean homed, with, alone;
    /** On its way back within reach. */
    private boolean back;
    /** Sent home, from however far, and not there yet. */
    private boolean homing;

    public Roaming(CreatureMount mob) { this.mob = mob; }

    /** Every tick; it only looks about it now and then. */
    public void tick(boolean wanders) {
        if (mob.tickCount % 10 != 0 && (!wanders || homed || with)) return;
        // a wild one keeps to the nest it was born to, if it has one
        if (!wanders || mob.ridden() || !mob.owned() && mob.home() == null) {
            stop();
            return;
        }
        var home = mob.home();
        boolean here = home != null && home.dimension() == mob.level().dimension();
        double away = here ? away(Vec3.atBottomCenterOf(home.pos())) : 0;
        homing &= here && away > ARRIVED;
        homed = homing || here && (!mob.owned() || WyvernHome.keeps(away, mob.reach(), homed));
        with = !homed && mob.owned();
        alone = with && mob.note.lost();
    }
    public void stop() { homed = with = alone = back = homing = false; }
    /** Let wander, it goes to its home first, all the way. */
    public void sendHome() {
        stop();
        homed = homing = true;
    }
    public boolean homing() { return homing; }
    /** Whether it goes about with its owner, wherever they are. */
    public boolean with() { return with; }

    /** The middle of where it wanders, and null when that is only where it was last left. */
    public Vec3 about() {
        if (mob.coming() || !homed && !with) return null;
        if (homed && mob.home() != null) return Vec3.atBottomCenterOf(mob.home().pos());
        return !alone && mob.owned() && mob.getOwner() instanceof Player owner && !owner.isSpectator() && owner.level() == mob.level() ? owner.position() : null;
    }
    public double away(Vec3 from) { return apart(mob.position(), from); }
    static double apart(Vec3 a, Vec3 b) { return Math.hypot(a.x - b.x, a.z - b.z); }
    /** Blocks it is further off than it likes. */
    public double beyond(Vec3 about) { return away(about) - (homing ? ARRIVED : mob.reach()); }
    /** Whether the land it goes over has to be alive: for it to come after its owner, for them to see it off, or because it always is. */
    boolean lights(Vec3 about) {
        return with && beyond(about) > 0 || homing && mob.getOwner() instanceof Player owner && owner.level() == mob.level() && away(owner.position()) < SEEN || WyvernCalls.kept(mob);
    }
    /** For one that walks: whether it is to go back now. Once it does, it comes a good way in. */
    public boolean returns(Vec3 about) {
        double beyond = beyond(about);
        back = beyond > 0 || back && beyond > -Math.min(24, mob.reach() * .4);
        if (mob.tickCount % 10 == 0 && lights(about)) WyvernCalls.light(mob);
        return back;
    }
    /** Whether it may go there: within reach, and in land that is alive. */
    public boolean open(Vec3 about, Vec3 to) { return apart(about, to) <= mob.reach() && alive(to, WyvernCalls.kept(mob)); }
    private boolean alive(Vec3 at, boolean kept) { return kept || mob.level() instanceof ServerLevel level && level.isPositionEntityTicking(BlockPos.containing(at)); }
    /** Somewhere about there to go to, this far inside its reach, in land that is alive. */
    public Vec3 spot(Vec3 about, double inside) {
        if (homing) return about;
        double most = Math.max(0, mob.reach() - inside);
        boolean kept = WyvernCalls.kept(mob);
        for (int i = 0; i < 8; i++) {
            double a = mob.getRandom().nextDouble() * Math.PI * 2, r = Math.sqrt(mob.getRandom().nextDouble()) * most;
            Vec3 to = about.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            if (alive(to, kept)) return to;
        }
        return about;
    }

    public void save(CompoundTag tag) { 
        tag.putBoolean(HOMED, homed);
        if (homing) tag.putBoolean(HOMING, true);
    }
    public void load(CompoundTag tag) {
        stop();
        homed = tag.getBoolean(HOMED) || tag.getBoolean("WyvernHomed");
        homing = tag.getBoolean(HOMING);
    }
}
