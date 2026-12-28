package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserTuning;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeGround;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeJourney;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeJourney.Stage;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeSkim;
import dev.zsskayr.merlins_inferno.network.WyvernTripPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Hyde or the Courser under this player on its way to a place by itself, over the ground (see HydeJourney). HydeControls, or CourserControls, asks it instead
 * of the keys; the place that is marked, and what the ribbon says of it, are WyvernTrip's, the same for every mount.
 */
public final class HydeTrip {
    /** Blocks a second it makes on its own over ordinary land, for how long a trip will take; and how near the place is there. */
    private static final double PACE = 22, COURSER_PACE = 14;
    /** How much more it makes sprinting on without a rest. */
    private static final double HURRIED = 1.4;
    /** The same for this one, by how fast it is among its kind. */
    static double pace(CreatureMount mob, boolean hurried) {
        return (hurried ? HURRIED : 1) * (mob instanceof HydeEntity hyde ? PACE * hyde.baseSprint() / (HydeLocomotion.SPRINT_SPEED * 20) * swift(hyde)
                : mob instanceof CourserEntity courser ? COURSER_PACE * courser.tuning().sprint() / CourserTuning.BASE.sprint() : COURSER_PACE);
    }
    static final double RING = 8;
    private static final int LINGER = 80;

    private static HydeTrip now;
    /** Whether the server knows it to be on a trip. */
    private static boolean told;
    /** Ticks since the server told the time, which it does once a second for as long as it runs. */
    private static int quiet;
    private static final int HANGS = 40;
    public static void heard() { quiet = 0; }

    private final CreatureMount mob;
    private TripPlace place;
    private final Level level;
    private final HydeGround ground;
    private final HydeJourney way;
    private final HydeWhere where;
    private double left;
    private boolean hurried;
    /** Its rider lets it burn low where there is room for it: a click takes that from it and gives it back. */
    private boolean burns = true, keyed = true;
    private int done = -1, hurt;
    private float flash;

    private HydeTrip(CreatureMount mob, TripPlace place) {
        this.mob = mob;
        this.place = place;
        level = mob.level();
        ground = ground(mob);
        way = new HydeJourney(ground, place.x(), place.z());
        where = new HydeWhere(mob);
        left = place.far(mob.getX(), mob.getZ());
    }

    /** The land as this one goes over it: only a Hyde goes up walls. */
    public static HydeGround ground(CreatureMount mob) { return mob instanceof HydeEntity hyde ? new HydeGround(hyde) : new HydeGround(mob, () -> false, () -> mob instanceof CourserEntity courser ? courser.legs(2.2) : dev.zsskayr.merlins_inferno.entity.hyde.HydeLegs.HYDE); }
    static void start(CreatureMount mob, TripPlace place) { now = new HydeTrip(mob, place); }
    static TripPlace bound(Entity mob) { return under(mob) ? now.place : null; }
    static void cancel() { if (now != null && now.done < 0) now = null; }
    static void known(TripPlace as) { if (now != null) now.place = as; }
    /** Seconds its breath lasts yet, hurried on: a Hyde's for 100 when it is full, a Courser's for 17. 0 when it is not. */
    static double driven() { return now == null || !now.hurried ? 0 : Math.max(0, breath(now.mob) - .15) * (now.mob instanceof HydeEntity ? 100 : 17); }
    static boolean on() { return now != null; }
    public static boolean under(Entity mob) { return now != null && now.mob == mob && now.done < 0; }
    /** Out of the saddle: the place stays marked for the next time. */
    public static void leave() {
        now = null;
        told = false;
    }

    /** Blocks a tick it goes at, by where the server last had it. */
    public static double speed() { return now == null ? 0 : now.where.speed(); }

    /** Once a tick in the saddle: what it wants to do, or null when its rider has the reins. */
    public static HydeJourney.Reins tick(Minecraft mc, CreatureMount mob, boolean taken, boolean hurry, boolean key) {
        WyvernTrip.follow(mob);
        HydeJourney.Reins reins = null;
        if (now != null) {
            if (now.mob != mob || now.level != mob.level() || !mob.isAlive() || !mob.mayTravel() || taken && now.done < 0) now = null;
            else reins = now.tick(mc, hurry, key);
        }
        if (under(mob) != told) PacketDistributor.sendToServer(WyvernTripPayload.travels(mob, told = !told));
        return reins;
    }
    private HydeJourney.Reins tick(Minecraft mc, boolean hurry, boolean key) {
        hurried = hurry;
        if (key && !keyed) burns = !burns;
        keyed = key;
        if (mob.hurtTime > hurt) flash = 1;
        hurt = mob.hurtTime;
        flash = Math.max(0, flash - .06F);
        if (done >= 0) {
            if (++done > LINGER) {
                now = null;
                WyvernTrip.there();
            }
            return null;
        }
        left = place.far(mob.getX(), mob.getZ());
        ground.tick();
        if (++quiet > HANGS) way.unheard();
        boolean skims = skims(mob, where.speed());
        ground.skims(skims || burns && fords(mob, where.speed()));
        where.tick(ground);
        var state = mob instanceof HydeEntity hyde ? hyde.movementState() : null;
        boolean swims = swims(mob), stands = mob.onGround() || swims;
        var reins = way.steer(new HydeJourney.Body(where.x(), where.y(), where.z(), where.yaw(), where.speed(), stands, state != null && state.climbing(),
                !stands && state == HydeMovementState.GLIDE, stands ? 0 : over(), breath(mob), mob.mountExhausted(), sprint(mob),
                burns && !swims ? low(mob) : 0, over(mob, where.speed())), hurry);
        if (way.stage() == Stage.THERE) done = 0;
        else if (way.stage() == Stage.LOST) {
            now = null;
            mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.wyvern.trip_over"), true);
            return null;
        }
        return reins;
    }
    /** Blocks between it and what is under it, as far as that matters. */
    private double over() {
        var at = new BlockPos.MutableBlockPos();
        for (int down = 0; down < 12; down++) {
            at.set(mob.getBlockX(), mob.getBlockY() - down, mob.getBlockZ());
            var block = level.getBlockState(at);
            if (!block.getFluidState().isEmpty() || !block.getCollisionShape(level, at).isEmpty()) return Math.max(0, mob.getY() - at.getY() - 1);
        }
        return 12;
    }
    public static double breath(CreatureMount mob) { return mob.mountStamina() / (double) Math.max(1, mob.mountMaxStamina()); }
    /** How much faster than others of its build it goes, with its age and what it runs on. */
    public static double swift(HydeEntity mob) { return mob.getAttributeValue(Attributes.MOVEMENT_SPEED) / .26; }
    /** What it makes burning low, blocks a tick; 0 for one that is not Bonded and never does. */
    public static double low(CreatureMount mob) { return mob instanceof HydeEntity && mob.friendship() == CreatureBond.Friendship.BONDED ? sprint(mob) * HydeLocomotion.LOW_BOOST : 0; }
    /** Whether water bears it just now. */
    public static boolean skims(CreatureMount mob, double speed) { return mob instanceof HydeEntity hyde && hyde.flame() != HydeFlame.Burn.OFF && speed >= HydeSkim.SLOWEST; }
    /** Whether it is in the water and not running over it. Drawn between two heights of a stream it dips in for a moment, and swims no more than before. */
    public static boolean swims(CreatureMount mob) { return mob.isInWater() && !skims(mob, Math.hypot(mob.getX() - mob.xo, mob.getZ() - mob.zo)); }
    /** Whether it runs over water just now. */
    public static boolean over(CreatureMount mob, double speed) { return skims(mob, speed) && mob.level().getFluidState(BlockPos.containing(mob.getX(), mob.getY() - .2, mob.getZ())).is(FluidTags.WATER); }
    /** Whether it could catch fire for water on its way: it goes fast enough, and has the breath to get across. */
    public static boolean fords(CreatureMount mob, double speed) { return low(mob) > 0 && speed >= HydeLocomotion.RUN_SPEED * .8 && breath(mob) > HydeCruise.EASE_AT; }
    /** What it sprints at here, blocks a tick. */
    public static double sprint(CreatureMount mob) { return mob instanceof HydeEntity hyde ? hyde.sprintsAt() * swift(hyde) : mob instanceof CourserEntity courser ? courser.tuning().sprint() : 1; }

    /** How much of the way is behind it, or -1 when it is not on one; and what the ribbon says. */
    static float progress(Entity mount, double whole) {
        if (now == null || now.mob != mount) return -1;
        boolean there = now.done >= 0;
        double rest = Math.max(0, now.left - RING);
        WyvernTrip.say(new WyvernTrip.Sign(now.place.name(), there ? Component.translatable("gui.merlins_inferno.mount_hud.arrived").getString()
                : now.way.stage() == Stage.RESTS ? Component.translatable("gui.merlins_inferno.mount_hud.resting").getString()
                : TripPlace.told(now.left, WyvernTrip.time()), there, now.flash));
        return there ? 1 : (float) Math.clamp(1 - rest / Math.max(1, whole - RING), 0, .99);
    }
}
