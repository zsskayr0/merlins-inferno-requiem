package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.client.HydeControls;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.network.HydeInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A wyvern under a rider: the Krandal's keys for the air. The view is the way, Space drives it on, the walk key dives and
 * lands and the sprint key climbs; on its feet the sprint key runs and Space takes off. What is walked and struck goes to
 * the server as intent; what is flown is worked out here (WyvernPilot).
 */
public final class WyvernControls {
    private static WyvernEntity cruised;
    private static boolean cruiseFast, looking, away, sent, firm;
    private static float lookPitch, leftYaw, leftPitch;
    private static int returning;
    private static final ReinHold REINS = new ReinHold();
    private static final WyvernCourse COURSE = new WyvernCourse();
    /** Ticks the view stays free on foot after an item was used, and those left of them. */
    private static final int HANDS_FULL = 12;
    private static int handsFull;
    /** The cruise key is still down from before, and whether that press is the one that began a cruise. */
    private static boolean pressed, begun;
    /** How far the hold that ends a cruise has come, for the HUD; -1 with none. */
    private static float letting = -1;
    private static final WyvernPace PACE = new WyvernPace();
    private static WyvernEntity paced;

    private WyvernControls() {}

    private static boolean drain(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }
    private static boolean down(KeyMapping key) { return drain(key) || key.isDown(); }
    /** The view is on its way back to the animal's heading: what it looks at meanwhile is not an order. */
    static boolean regaining() { return returning > 0; }
    /** In a cruise the keys that slow it do nothing until they have been held long enough to end it. */
    static boolean cruises(WyvernEntity mob) { return cruised == mob; }

    public static float letting(net.minecraft.world.entity.Entity mount) { return mount == paced ? letting : -1; }
    /** The keys that end the cruise it is in if they are held, a bit each. */
    private static int ending(Minecraft mc, WyvernEntity mob, boolean trip) {
        var o = mc.options;
        KeyMapping[] keys = trip ? new KeyMapping[]{HydeControls.CRUISE, o.keyDown, HydeControls.BRAKE, o.keyLeft, o.keyRight, HydeControls.WALK, HydeControls.SPRINT, o.keyUp}
                : new KeyMapping[]{HydeControls.CRUISE, o.keyDown, HydeControls.BRAKE};
        int held = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].isDown()) held |= 1 << i;
        if (begun) held &= ~1; // the press that began it is not the one to end it
        return trip && WyvernPilot.flying(mob) ? held & ~128 : held; // W is the way it is going already
    }

    public static void tick(Minecraft mc, WyvernEntity mob, boolean active) {
        if (cruised != null && cruised != mob) cruised = null;
        var player = mc.player;
        boolean flying = mob.flying();
        float forward = active ? (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0) : 0;
        float strafe = active ? (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0) : 0;
        boolean bite = down(HydeControls.BITE), jump = down(mc.options.keyJump), sprint = down(HydeControls.SPRINT), struck = drain(HydeControls.CHARGE), charge = struck || HydeControls.CHARGE.isDown();
        boolean blown = drain(HydeControls.BREATH), breath = blown || HydeControls.BREATH.isDown(), low = HydeControls.WALK.isDown(), brake = HydeControls.BRAKE.isDown();
        // Held down it clicks again and again: only the first of them is a press.
        boolean cruise = drain(HydeControls.CRUISE) && active && !pressed;
        pressed = HydeControls.CRUISE.isDown();
        begun &= pressed;
        // On a trip it is the wyvern that knows the way. Out of that, or of a cruise, it only comes by a key held long enough.
        boolean out = WyvernTrip.under(mob), freed = REINS.held(active && (out || cruised != null) ? ending(mc, mob, out) : 0);
        letting = REINS.progress();
        if (freed) REINS.end();
        boolean leap = WyvernTrip.tick(mc, mob, freed), trip = WyvernTrip.under(mob) || mob.escaping();
        if (trip) {
            cruised = null;
            forward = strafe = 0;
            sprint = low = brake = struck = charge = false;
        } else if (freed && !out) {
            cruised = null;
            announce(mc, false);
        } else if (cruise && !out && cruised == null) {
            cruised = mob;
            cruiseFast = sprint && !flying;
            begun = pressed;
            announce(mc, true);
        }
        boolean cruising = cruised != null, back = !cruising && mc.options.keyDown.isDown();
        if (cruising) {
            brake = false;
            forward = 1;
            sprint |= cruiseFast && !flying;
        }
        // A menu takes the hands off the keys, not the animal out of its pace.
        boolean fresh = paced != mob;
        if (fresh) PACE.end();
        paced = mob;
        FlightState now = mob.moment();
        if (active) PACE.ridden(forward > 0, flying ? jump : forward > 0 && sprint, back || brake,
                flying && now != null && now.hover < .5 ? Vec.len(now.v) : 0);
        else {
            PACE.left(mob.mountStamina() / (double) Math.max(1, mob.mountMaxStamina()));
            if (PACE.ahead()) forward = 1;
            sprint |= PACE.fast() && !flying;
        }
        boolean kept = !active && PACE.ahead();

        // Out of a figure or a faint the animal points where it points: the view is brought round to it.
        boolean taken = now != null && (now.has(FlightState.FIGURE) || now.has(FlightState.BLACKOUT));
        if (away && !taken && now != null) {
            returning = 14;
            lookPitch = (float) -Math.toDegrees(Math.asin(Math.clamp(now.forward()[1], -.93, .93)));
            leftYaw = player.getYRot();
            leftPitch = player.getXRot();
        }
        away = taken;
        boolean free = trip || active && HydeControls.FREE_LOOK.isDown();
        // On its feet it is led by the keys alone while its rider aims or uses something.
        handsFull = active && !flying && player.isUsingItem() ? HANDS_FULL : Math.max(0, handsFull - 1);
        free |= !flying && !trip && handsFull > 0 && (forward > 0 || looking);
        if (sent && !trip && flying) {
            // the reins are back in hand: the view goes to where it is heading before it leads again
            free = looking = false;
            firm = true;
            returning = 30;
            lookPitch = Mth.clamp(mob.getXRot(), -30, 30);
        }
        sent = trip;
        if (mob.escaping()) mob.carried();
        double[] on = fresh && flying ? mob.carried() : null;
        if (on != null) WyvernPilot.goesOn(on); // out of their own flight: the view stays where it was going
        else if (fresh && flying && !mob.escaping()) { // caught out of a fall: the view comes up from the ground with it
            free = looking = false;
            firm = true;
            returning = 30;
            lookPitch = 4;
            WyvernPilot.caught = true;
        }
        if (free) {
            if (!looking) lookPitch = player.getXRot();
            looking = true;
            returning = 0;
        } else if (looking) {
            looking = false;
            returning = 30;
            leftYaw = player.getYRot();
            leftPitch = player.getXRot();
        }
        // A hand on the mouse takes the view back at once.
        if (returning > 0 && !firm && (Math.abs(Mth.wrapDegrees(player.getYRot() - leftYaw)) > 1.5F || Math.abs(player.getXRot() - leftPitch) > 1.5F)) returning = 0;
        if (returning > 0) {
            float yaw = Mth.wrapDegrees(mob.getYRot() - player.getYRot()), pitch = lookPitch - player.getXRot();
            player.setYRot(player.getYRot() + yaw * .32F);
            player.setXRot(player.getXRot() + pitch * .32F);
            leftYaw = player.getYRot();
            leftPitch = player.getXRot();
            if (--returning == 0 || Math.abs(yaw) < 1 && Math.abs(pitch) < 1) returning = 0;
            else free = true;
        }
        if (returning == 0) firm = false;

        float yaw = player.getYRot();
        boolean led = !flying && !trip && forward > 0;
        if (led) {
            float turned = COURSE.turn(strafe, sprint, free, mob.getYRot(), yaw);
            if (turned != 0) player.setYRot(yaw + turned);
            yaw = COURSE.yaw(player.getYRot());
            strafe = 0;
        } else COURSE.end();

        int flags = !active && !cruising && !kept && !trip ? HydeInputBuffer.CANCEL : (sprint && (active || !flying) ? 1 : 0)
                | (active && low ? 2 : 0) | (active && brake ? 4 : 0) | (active && jump ? 8 : 0) | (active && breath ? 16 : 0)
                | (active && bite ? HydeInputBuffer.BITE : 0) | (active && charge ? HydeInputBuffer.CHARGE : 0) | (free && !led ? HydeInputBuffer.FREE_LOOK : 0);
        PacketDistributor.sendToServer(new HydeInputPayload(forward, strafe, yaw, flags));
        WyvernPilot.tick(mc, mob, active, cruising || kept || trip, kept && PACE.fast(), free, active && jump && !trip || leap, active && struck, active && blown);
    }
    public static void left() {
        WyvernPilot.leave();
        cruised = paced = null;
        PACE.end();
        returning = 0;
        WyvernPilot.caught = false;
        WyvernPilot.carried = null;
        looking = away = sent = firm = pressed = begun = false;
        letting = -1;
        REINS.end();
        COURSE.end();
        handsFull = 0;
        WyvernTrip.leave();
    }
    private static void announce(Minecraft mc, boolean on) {
        mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.krandal.cruise_" + (on ? "on" : "off")), true);
    }
}
