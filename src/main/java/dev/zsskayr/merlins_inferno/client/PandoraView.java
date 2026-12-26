package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera.Pose;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The world while a Box's screen is open. One that stands there stays where it is and the look goes to it, round to its
 * front if need be, until it fills its place in the window. One from the hand is gone from its slot.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class PandoraView {
    /** From over the front, or steeper where something stands before it. */
    private static final double[] ABOVE = {20, 32, 46, 62, 76};
    private static final double NEAREST = 2.2, FARTHEST = 3.6, ENOUGH = 1.6, LENS = .12;

    /** The Box in the window, as the world was last drawn: the sheet's middle, the front rim, and its size against that at rest. */
    record Seen(float x, float rim, float size) {}

    private static @Nullable PandoraBoxScreen screen;
    private static @Nullable PandoraLens lens;
    private static double tan = 1;

    private PandoraView() {}

    static void open(PandoraBoxScreen opened) {
        if (screen != opened) lens = null;
        screen = opened;
    }
    static void close(PandoraBoxScreen closed) { if (screen == closed) screen = null; }
    static boolean tookFromHand() { return screen != null && screen.stands() == null; }

    private static float near() { return screen == null || screen.stands() == null ? 0 : screen.nearness(); }
    private static Direction front(BlockGetter level) {
        return level.getBlockState(screen.stands()).getOptionalValue(BlockStateProperties.HORIZONTAL_FACING).orElse(Direction.NORTH);
    }
    /** The middle of the Box, at the height of its rim. */
    private static Vec3 middle() { return Vec3.atBottomCenterOf(screen.stands()).add(0, PandoraLens.RIM, 0); }

    /** Where the camera is this frame, or null when it is the player's own affair. */
    public static @Nullable Pose view(BlockGetter level, Entity viewer, Vec3 eye, float yaw, float pitch, float roll, boolean detached) {
        float near = near();
        if (near <= 0) return null;
        Direction front = front(level);
        Vec3 out = Vec3.atLowerCornerOf(front.getNormal());
        Vec3 middle = middle(), rim = middle.add(out.scale(PandoraLens.HALF_DEEP));
        if (lens == null) lens = choose(level, viewer, rim, out, Mth.clamp(eye.distanceTo(rim), NEAREST, FARTHEST));
        lens = PandoraLens.fit(lens.away(), lens.above(), screen.below(), screen.unit());

        float homeYaw = front.getOpposite().toYRot();
        Vec3 from = eye.subtract(middle);
        double start = from.length();
        // round the Box, never through it
        float fromYaw = (float) Math.toDegrees(Math.atan2(from.x, -from.z)), fromPitch = (float) Math.toDegrees(Math.asin(Mth.clamp(from.y / Math.max(start, 1e-3), -1, 1)));
        Vec3 goal = rim.add(way(out, lens.above()).scale(lens.away())).subtract(middle);
        float goalPitch = (float) Math.toDegrees(Math.asin(Mth.clamp(goal.y / goal.length(), -1, 1)));
        float pathYaw = Mth.rotLerp(near, fromYaw, homeYaw), pathPitch = Mth.lerp(near, fromPitch, goalPitch);
        Vec3 at = middle.subtract(Vec3.directionFromRotation(pathPitch, pathYaw).scale(Mth.lerp(near, start, goal.length())));

        // the Box is found first, and what is still missing to its place in the window comes on the way
        float look = PandoraOpening.ease(Math.min(1, near * 1.6F));
        float lookYaw = Mth.rotLerp(look, yaw, pathYaw), lookPitch = Mth.lerp(look, pitch, pathPitch + ((float) lens.pitch() - goalPitch) * near);
        return new Pose(at, lookYaw, lookPitch, roll * (1 - near), detached && near < .3F);
    }

    /** From the front rim towards the camera. */
    private static Vec3 way(Vec3 out, double above) {
        double up = Math.toRadians(above);
        return out.scale(Math.cos(up)).add(0, Math.sin(up), 0);
    }
    private static PandoraLens choose(BlockGetter level, Entity viewer, Vec3 rim, Vec3 out, double wanted) {
        double best = 0, above = ABOVE[0];
        for (double tried : ABOVE) {
            double free = room(level, viewer, rim.add(out.scale(.03)), way(out, tried), wanted);
            if (free <= best + .05) continue;
            best = free;
            above = tried;
            if (free >= ENOUGH) break;
        }
        return PandoraLens.fit(Math.max(.4, best), above, screen.below(), screen.unit());
    }
    private static double room(BlockGetter level, Entity viewer, Vec3 from, Vec3 way, double most) {
        double free = most;
        Vec3 side = way.cross(new Vec3(0, 1, 0)).normalize();
        for (double beside : new double[]{-LENS, LENS}) {
            Vec3 goal = from.add(way.scale(most)).add(side.scale(-beside));
            var hit = level.clip(new ClipContext(from, goal, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, hit.getLocation().distanceTo(from) - LENS);
        }
        return free;
    }

    /** Null while it is not before the camera. */
    static @Nullable Seen seen(int width, int height) {
        var level = Minecraft.getInstance().level;
        Direction front = front(level);
        Vec3 out = Vec3.atLowerCornerOf(front.getNormal()), middle = middle();
        Vector3f sheet = project(middle, width, height), rim = project(middle.add(out.scale(PandoraLens.HALF_DEEP)), width, height);
        if (sheet == null || rim == null || lens == null) return null;
        return new Seen(sheet.x, rim.y, sheet.z / (float) lens.unit(PandoraLens.HALF_DEEP));
    }
    /** In the window, and as z the units a block takes there. */
    private static @Nullable Vector3f project(Vec3 point, int width, int height) {
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vector3f to = camera.rotation().conjugate(new Quaternionf()).transform(point.subtract(camera.getPosition()).toVector3f());
        if (to.z > -.1F) return null;
        float unit = (float) (height / 2D / tan / -to.z);
        return new Vector3f(width / 2F + to.x * unit, height / 2F - to.y * unit, unit);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST) static void zoom(ViewportEvent.ComputeFov event) {
        if (screen == null || !event.usedConfiguredFov()) return;
        double own = Math.tan(Math.toRadians(event.getFOV() / 2));
        tan = lens == null ? own : Mth.lerp(near(), own, lens.tan(screen.height));
        event.setFOV(2 * Math.toDegrees(Math.atan(tan)));
    }

    // the player's own hands and gauges are no part of this look
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hand(RenderHandEvent event) { if (near() > .02F) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void outline(RenderHighlightEvent.Block event) { if (screen != null) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hud(RenderGuiEvent.Pre event) { if (screen != null && screen.stands() != null) event.setCanceled(true); }
}
