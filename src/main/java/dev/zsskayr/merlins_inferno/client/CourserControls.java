package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.client.wyvern.HydeTrip;
import dev.zsskayr.merlins_inferno.client.wyvern.HydeWhere;
import dev.zsskayr.merlins_inferno.client.wyvern.ReinHold;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise.Gait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeGround;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeJourney;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeWay;
import dev.zsskayr.merlins_inferno.network.HydeInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Courser under a rider, by the Hyde's keys: a press of the sprint key and it runs, held it gallops, the walk key slows it, the attack key is the toss of its
 * head and the cruise key holds its pace, round whatever is in the way. Called from HydeControls, which owns the keys; only intent is sent.
 */
final class CourserControls {
    /** The sprint key held this long is a gallop; anything shorter is the press that starts a run. */
    private static final int HOLD = 4;
    private static int held;
    private static boolean running, pressed, begun, carried;
    private static HydeCruise cruise;
    private static CourserEntity on;
    private static HydeGround ground;
    private static HydeWay round;
    private static HydeWhere where;
    private static final ReinHold REINS = new ReinHold();
    private static float course, lastYaw, owed, leftYaw, leftPitch;
    private static int returning;
    /** Ticks until it may bound over a hole on its way again. */
    private static int bound;
    private static final int BOUNDS = 15;

    private CourserControls() {}

    static void left() {
        if (on == null) return;
        HydeTrip.leave();
        REINS.end();
        cruise = null;
        on = null;
        ground = null;
        round = null;
        where = null;
        held = returning = bound = 0;
        running = pressed = begun = carried = false;
    }
    static float letting() { return REINS.progress(); }

    /** What it is asked for: how fast, or to stand, and whether to hold back hard. */
    private record Gaits(boolean goes, boolean walk, boolean run, boolean sprint, boolean brake, float share) {
        static final Gaits STAND = new Gaits(false, false, false, false, false);
        Gaits(boolean goes, boolean walk, boolean run, boolean sprint, boolean brake) { this(goes, walk, run, sprint, brake, 1); }
        static Gaits of(Gait gait) { return gait == null ? STAND : new Gaits(true, gait == Gait.WALK, gait.ordinal() >= Gait.RUN.ordinal(), gait.ordinal() >= Gait.SPRINT.ordinal(), false); }
        /** The gait for a pace, in blocks a tick, of one that goes at {@code speed} now, and what share of that gait it is. */
        static Gaits of(CourserEntity mob, double most, double speed) {
            var t = mob.tuning();
            if (most < .02 || speed > most + .1) return new Gaits(false, false, false, false, speed > .05);
            double top = most <= t.walk() ? t.walk() : most <= t.trot() ? t.trot() : most <= t.run() ? t.run() : t.sprint();
            return new Gaits(true, most <= t.walk(), most > t.trot(), most > t.run(), false, (float) Math.min(1, most / top));
        }
    }

    static void tick(Minecraft mc, CourserEntity mob, boolean active) {
        if (on != mob) {
            left();
            on = mob;
        }
        LocalPlayer player = mc.player;
        float forward = active ? (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0) : 0;
        float strafe = active ? (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0) : 0;
        boolean toss = HydeControls.drainClicks(HydeControls.BITE) || HydeControls.BITE.isDown();
        boolean jump = HydeControls.drainClicks(mc.options.keyJump) || mc.options.keyJump.isDown();
        boolean down = HydeControls.sprintHeld(mc), tapped = HydeControls.drainClicks(HydeControls.SPRINT) || down;
        boolean brake = active && HydeControls.BRAKE.isDown(), walks = active && HydeControls.WALK.isDown();
        HydeControls.drainClicks(HydeControls.CHARGE);
        held = down ? held + 1 : 0;
        running = active && forward > 0 && !brake && !mob.mountExhausted() && (running || tapped);
        Gaits gaits = forward > 0 ? new Gaits(true, walks && !running, running, running && held >= HOLD, brake) : new Gaits(false, false, false, false, brake);

        // Held down it clicks again and again: only the first of them is a press.
        boolean press = HydeControls.drainClicks(HydeControls.CRUISE) && active && !pressed;
        pressed = HydeControls.CRUISE.isDown();
        begun &= pressed;
        boolean out = HydeTrip.under(mob), freed = REINS.held(active && (out || cruise != null) ? ending(mc, out) : 0);
        if (freed) REINS.end();
        var trip = HydeTrip.tick(mc, mob, freed, active && down, false);
        if (trip != null) {
            travel(player, mob, trip, active && toss);
            return;
        }
        boolean back = regains(player, mob);
        if (press && cruise == null && !out) {
            Gait gait = gaits.sprint ? Gait.SPRINT : gaits.run ? Gait.RUN : gaits.walk ? Gait.WALK : gaits.goes ? Gait.TROT : coasting(mob);
            if (gait != null) {
                cruise = new HydeCruise(gait);
                ground = HydeTrip.ground(mob);
                round = new HydeWay(ground, true);
                where = new HydeWhere(mob);
                course = mob.getYRot();
                begun = true;
                HydeControls.announce(mc, gait);
            }
        } else if (freed && cruise != null) {
            cruise = null;
            HydeControls.announce(mc, null);
        }
        if (bound > 0) bound--;
        boolean hop = false, paced = false, freely = active && HydeControls.FREE_LOOK.isDown() || back;
        float yaw = player.getYRot();
        if (cruise != null) {
            Gait gait = cruise.tick(HydeTrip.breath(mob), mob.mountExhausted());
            if (active && (mc.options.keyDown.isDown() || brake)) gaits = new Gaits(false, false, false, false, true); // let go before that ends it, it goes on
            else {
                if (!gaits.sprint || gait == null) gaits = Gaits.of(gait);
                ground.tick();
                where.tick(ground);
                if (!freely) course = yaw;
                if (gaits.goes && !mob.swims() && strafe == 0) {
                    // round a trunk or a hole and back on its course; which way that is stays its rider's
                    double most = gaits.sprint ? mob.tuning().sprint() : gaits.run ? mob.tuning().run() : gaits.walk ? mob.tuning().walk() : mob.tuning().trot();
                    double may = most;
                    var aim = round.holds(where.x(), where.y(), where.z(), where.yaw(), where.speed(), course, mob.onGround(), mob.tickCount);
                    if (aim != null && aim.lost()) { // there is no way on: it stands, and is its rider's again
                        cruise = null;
                        HydeControls.announce(mc, null);
                        gaits = Gaits.STAND;
                    } else if (aim != null) {
                        yaw = aim.yaw();
                        freely = false;
                        may = Math.min(may, aim.most());
                        hop = bounds(mob, aim.leaps());
                    } else if (gaits.run && mob.onGround()) may = Math.min(may, HydeJourney.minds(ground, where.x(), where.y(), where.z(), where.yaw(), where.speed()));
                    if (cruise != null && may < most && !hop) gaits = Gaits.of(mob, may, where.speed());
                    paced = true;
                }
            }
        }
        boolean goes = active || cruise != null;
        int flags = !goes ? HydeInputBuffer.CANCEL : flags(gaits) | (active && jump || hop ? 8 : 0) | (paced ? HydeInputBuffer.PACED : 0) | (active && toss ? HydeInputBuffer.BITE : 0) | (freely ? HydeInputBuffer.FREE_LOOK : 0);
        PacketDistributor.sendToServer(new HydeInputPayload(gaits.goes ? gaits.share : cruise == null ? Math.min(0, forward) : 0, strafe, yaw, flags));
    }
    /** One press of the jump for a hole, and none again before it is down. */
    private static boolean bounds(CourserEntity mob, boolean leaps) {
        if (!leaps || bound > 0 || !mob.onGround()) return false;
        bound = BOUNDS;
        return true;
    }
    private static int flags(Gaits gaits) { return (gaits.sprint ? 1 : 0) | (gaits.walk ? 2 : 0) | (gaits.brake ? 4 : 0) | (gaits.run ? HydeInputBuffer.RUN : 0); }
    /** The keys that end the cruise or the trip it is on if they are held, a bit each. Ahead is where it is going already. */
    private static int ending(Minecraft mc, boolean trip) {
        var o = mc.options;
        KeyMapping[] keys = trip ? new KeyMapping[]{HydeControls.CRUISE, o.keyDown, HydeControls.BRAKE, o.keyLeft, o.keyRight, HydeControls.WALK} : new KeyMapping[]{HydeControls.CRUISE, o.keyDown, HydeControls.BRAKE};
        int down = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].isDown()) down |= 1 << i;
        return begun ? down & ~1 : down; // the press that began it is not the one to end it
    }
    /** The pace still being carried when no key is down. */
    private static Gait coasting(CourserEntity mob) {
        double speed = Math.hypot(mob.getX() - mob.xo, mob.getZ() - mob.zo);
        var t = mob.tuning();
        return speed < t.walk() * .5 ? null : speed < t.trot() * .7 ? Gait.WALK : speed < t.run() * .8 ? Gait.TROT : speed < t.sprint() * .85 ? Gait.RUN : Gait.SPRINT;
    }

    /** One tick on its way by itself, a menu open or not: the view is the rider's own, and is carried round with the animal. */
    private static void travel(LocalPlayer player, CourserEntity mob, HydeJourney.Reins reins, boolean toss) {
        cruise = null;
        running = false;
        returning = 0;
        float yaw = mob.getYRot();
        if (!carried) {
            owed = 0;
            lastYaw = yaw;
        }
        carried = true;
        owed += Mth.wrapDegrees(yaw - lastYaw);
        lastYaw = yaw;
        player.setYRot(player.getYRot() + owed * .3F);
        owed *= .7F;
        if (bound > 0) bound--;
        boolean hop = bounds(mob, reins.leap());
        Gaits gaits = hop ? Gaits.of(Gait.RUN) : Gaits.of(mob, reins.pace(), HydeTrip.speed());
        PacketDistributor.sendToServer(new HydeInputPayload(gaits.goes ? gaits.share : 0, 0, reins.yaw(), flags(gaits) | HydeInputBuffer.PACED | (hop ? 8 : 0) | (toss ? HydeInputBuffer.BITE : 0)));
    }
    /** After a trip the view goes back to where it is heading before it leads again; a hand on the mouse takes it at once. */
    private static boolean regains(LocalPlayer player, CourserEntity mob) {
        if (carried) {
            carried = false;
            returning = 30;
        } else if (returning > 0 && (Math.abs(Mth.wrapDegrees(player.getYRot() - leftYaw)) > 1.5F || Math.abs(player.getXRot() - leftPitch) > 1.5F)) returning = 0;
        if (returning == 0) return false;
        float yaw = Mth.wrapDegrees(mob.getYRot() - player.getYRot());
        player.setYRot(player.getYRot() + yaw * .32F);
        leftYaw = player.getYRot();
        leftPitch = player.getXRot();
        if (Math.abs(yaw) < 1) returning = 0;
        else returning--;
        return returning > 0;
    }
}
