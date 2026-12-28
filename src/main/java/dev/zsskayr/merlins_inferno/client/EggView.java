package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera.Pose;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The world while an egg's page is open, after {@link PandoraView}: the look goes to the egg, part of the way round it, until it
 * lies in the middle of the window. It finds its own way back once the page is closed, by whomever.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class EggView {
    /** How far round it goes, and how far over it, the best first. */
    private static final float[] ROUND = {35, -35, 15, -15, 60, -60, 0, 100, -100, 150, -150}, ABOVE = {24, 36, 50, 66};
    private static final double NEAREST = 2.2, FARTHEST = 3, LEAST = 1.1, LENS = .12, RIM = .95;
    private static final float COMES = 900, GOES = 500;

    private static final class Look {
        final EggScreen screen;
        final Vec3 egg;
        /** From 0, the player's own view, to 1. */
        float amount;
        boolean placed;
        float yaw, above;
        double away, tan = 1;
        long then = Util.getMillis();
        Look(EggScreen screen, Vec3 egg) {
            this.screen = screen;
            this.egg = egg;
        }
    }
    private static @Nullable Look look;

    private EggView() {}

    static void open(EggScreen screen, Vec3 egg) { if (look == null || look.screen != screen) look = new Look(screen, egg); }
    static float amount() { return look == null ? 0 : PandoraOpening.ease(look.amount); }

    /** Half the window's height, as a tangent, for something {@code away} blocks off to take {@code share} of that height a block. */
    static double tan(double away, double share) { return 1 / (2 * share * away); }

    /** Where the camera is this frame, or null when it is the player's own affair. */
    public static @Nullable Pose view(BlockGetter level, Entity viewer, Vec3 eye, float yaw, float pitch, float roll, boolean detached) {
        Look s = look;
        if (s == null) return null;
        Minecraft mc = Minecraft.getInstance();
        boolean leaves = mc.screen != s.screen || s.screen.closes();
        float weight = PaperMotion.weight();
        long now = Util.getMillis();
        float passed = Math.min(100, now - s.then);
        s.then = now;
        s.amount = weight == 0 ? leaves ? 0 : 1 : PaperMotion.unit(s.amount + (leaves ? -passed / GOES : passed / COMES) / weight);
        if (mc.player == null || leaves && s.amount <= 0) {
            look = null;
            return null;
        }
        Vec3 from = eye.subtract(s.egg);
        double start = Math.max(1e-3, from.length());
        float fromYaw = (float) Math.toDegrees(Math.atan2(from.x, -from.z)), fromPitch = (float) Math.toDegrees(Math.asin(Mth.clamp(from.y / start, -1, 1)));
        if (!s.placed) place(s, level, viewer, fromYaw, Mth.clamp(start, NEAREST, FARTHEST));
        s.tan = tan(s.away, s.screen.share());

        // round the egg, never through it
        float near = PandoraOpening.ease(s.amount), pathYaw = Mth.rotLerp(near, fromYaw, s.yaw), pathPitch = Mth.lerp(near, fromPitch, s.above);
        Vec3 at = s.egg.subtract(Vec3.directionFromRotation(pathPitch, pathYaw).scale(Mth.lerp(near, start, s.away)));
        float found = PandoraOpening.ease(Math.min(1, near * 1.6F));
        return new Pose(at, Mth.rotLerp(found, yaw, pathYaw), Mth.lerp(found, pitch, pathPitch), roll * (1 - near), detached && near < .3F);
    }
    /** The first way with room enough, or else that with the most. */
    private static void place(Look s, BlockGetter level, Entity viewer, float yaw, double wanted) {
        s.placed = true;
        s.yaw = yaw;
        s.above = ABOVE[1];
        for (float above : ABOVE) for (float round : ROUND) {
            double free = room(level, viewer, s.egg, Vec3.directionFromRotation(above, yaw + round).reverse(), wanted);
            if (free <= s.away + .05) continue;
            s.away = free;
            s.yaw = yaw + round;
            s.above = above;
            if (free >= wanted - .05) return;
        }
        s.away = Math.max(LEAST, s.away);
    }
    /** How far off the egg one may be on that side. What is nearer than the nest's rim is the nest. */
    private static double room(BlockGetter level, Entity viewer, Vec3 egg, Vec3 way, double most) {
        double free = most;
        Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize().scale(LENS);
        for (int beside = -1; beside <= 1; beside += 2) {
            Vec3 from = egg.add(way.scale(RIM)).add(side.scale(beside)), to = egg.add(way.scale(most + LENS)).add(side.scale(beside));
            var hit = level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, RIM + hit.getLocation().distanceTo(from) - LENS);
        }
        return free;
    }

    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut event) { look = null; }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void zoom(ViewportEvent.ComputeFov event) {
        if (look == null || !look.placed || !event.usedConfiguredFov()) return;
        double own = Math.tan(Math.toRadians(event.getFOV() / 2));
        event.setFOV(2 * Math.toDegrees(Math.atan(Mth.lerp(amount(), own, look.tan))));
    }
    // the player's own hands and gauges are no part of this look
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hand(RenderHandEvent event) { if (amount() > .02F) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void outline(RenderHighlightEvent.Block event) { if (look != null) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hud(RenderGuiEvent.Pre event) { if (look != null && Minecraft.getInstance().screen == look.screen) event.setCanceled(true); }
}
