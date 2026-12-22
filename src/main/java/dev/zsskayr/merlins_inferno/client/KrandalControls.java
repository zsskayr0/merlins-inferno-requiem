package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.network.HydeInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Krandal under a rider: the Hyde's keys and the Hyde's intent channel, read for an animal that swims. Sprint is
 * the fast swim (pressed again at speed, the burst), jump rises and breaches, the walk key dives in lava and creeps on
 * land, and the charge key is the roll. Called from HydeControls, which owns the keys; only intent is sent.
 */
final class KrandalControls {
    private static KrandalEntity cruised;
    private static boolean cruiseFast;

    private KrandalControls() {}

    private static boolean drain(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }

    private static boolean looking;
    private static float lookPitch, leftYaw, leftPitch;
    private static int returning;

    static void tick(Minecraft mc, KrandalEntity krandal, boolean active) {
        if (cruised != null && cruised != krandal) cruised = null;
        float forward = active ? (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0) : 0;
        float strafe = active ? (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0) : 0;
        boolean bite = drain(HydeControls.BITE) || HydeControls.BITE.isDown();
        boolean jump = drain(mc.options.keyJump) || mc.options.keyJump.isDown();
        boolean sprint = drain(HydeControls.SPRINT) || HydeControls.SPRINT.isDown();
        boolean low = HydeControls.WALK.isDown() || HydeControls.DRIFT.isDown();
        boolean brake = HydeControls.BRAKE.isDown();
        boolean roll = drain(HydeControls.CHARGE) || HydeControls.CHARGE.isDown();
        // The cruise holds the pace it was given, the fast swim only while there is breath for it.
        if (drain(HydeControls.CRUISE) && active) {
            if (cruised == null && (forward > 0 || krandal.pace() > .05)) {
                cruised = krandal;
                cruiseFast = sprint;
                announce(mc, true);
            } else if (cruised != null) {
                cruised = null;
                announce(mc, false);
            }
        } else if (cruised != null && active && (mc.options.keyDown.isDown() || brake)) {
            cruised = null;
            announce(mc, false);
        }
        boolean cruising = cruised != null;
        if (cruising) {
            forward = 1;
            // In lava the sprint key lifts it, so a cruise never holds that key for the rider.
            sprint |= cruiseFast && !krandal.medium().lava() && !krandal.mountExhausted();
        }
        // Looking about freely, the view is only a view. Let go, it is the view that comes back to where the animal
        // is going, swung round quickly and eased in; the animal is still held to its line until it is there.
        boolean free = active && HydeControls.FREE_LOOK.isDown();
        if (free) {
            if (!looking) lookPitch = mc.player.getXRot();
            looking = true;
            returning = 0;
        } else if (looking) {
            looking = false;
            returning = 30;
            leftYaw = mc.player.getYRot();
            leftPitch = mc.player.getXRot();
        }
        // A hand on the mouse takes the view back: where it is no longer where it was left, the return is over.
        if (returning > 0 && (Math.abs(net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - leftYaw)) > 1.5F
                || Math.abs(mc.player.getXRot() - leftPitch) > 1.5F)) returning = 0;
        if (returning > 0) {
            float yaw = net.minecraft.util.Mth.wrapDegrees(krandal.getYRot() - mc.player.getYRot()), pitch = lookPitch - mc.player.getXRot();
            mc.player.setYRot(mc.player.getYRot() + yaw * .32F);
            mc.player.setXRot(mc.player.getXRot() + pitch * .32F);
            leftYaw = mc.player.getYRot();
            leftPitch = mc.player.getXRot();
            if (--returning == 0 || !active || Math.abs(yaw) < 1 && Math.abs(pitch) < 1) returning = 0;
            else free = true;
        }
        int flags;
        if (!active && !cruising) flags = HydeInputBuffer.CANCEL;
        else flags = (sprint ? 1 : 0) | (active && low ? 2 : 0) | (active && brake ? 4 : 0) | (active && jump ? 8 : 0)
                | (active && bite ? HydeInputBuffer.BITE : 0) | (active && roll ? HydeInputBuffer.CHARGE : 0)
                | (free ? HydeInputBuffer.FREE_LOOK : 0);
        // On land the walk key is the creep; in lava it is the dive and the pace stays whole.
        float pace = low && !krandal.medium().lava() && !cruising ? .5F : 1F;
        PacketDistributor.sendToServer(new HydeInputPayload(forward * pace, strafe, mc.player.getYRot(), flags));
    }

    static void left() { cruised = null; }

    private static void announce(Minecraft mc, boolean on) {
        mc.gui.setOverlayMessage(Component.translatable("message.merlins_inferno.krandal.cruise_" + (on ? "on" : "off")), false);
    }
}
