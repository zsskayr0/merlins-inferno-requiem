package dev.zsskayr.merlins_inferno.client.combat;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Frame;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.RootMotion;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatActor;

/**
 * The warnings a fight on the combat engine leaves on the ground, for any {@link CombatActor} in view. Nothing here is
 * authored: each shape is the move's own window, read from the same table the server resolves it with and placed by
 * the aim it synced, so what is drawn is exactly the space that will hurt and exactly when.
 * <p>
 * A warning fills as its blow nears and flashes while the window is open. Blows read from the body alone (a fist, a
 * wing) have no warning here: those are the animation's to tell.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class TelegraphRenderer {
    private static final float[] GOLD = {1f, .82f, .42f}, WHITE = {1f, .97f, .9f}, STEEL = {.75f, .82f, 1f};
    private static final double LIFT = .06;

    private TelegraphRenderer() {
    }

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Painter paint = null;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof CombatActor actor) || !entity.isAlive()) continue;
            MoveDef move = actor.move();
            if (move == null || actor.moveAborted()) continue;
            float t = actor.moveElapsed(partial);
            for (Window window : move.windows) {
                if (!window.told(t)) continue;
                if (paint == null) paint = new Painter(event.getPoseStack().last().pose(), buffers.getBuffer(Light.TYPE), camera);
                draw(paint, entity, actor, move, window, t, partial);
            }
        }
        if (paint != null) buffers.endBatch(Light.TYPE);
    }

    private static void draw(Painter paint, Entity entity, CombatActor actor, MoveDef move, Window window, float t, float partial) {
        boolean open = t >= window.from();
        // 0 when the warning appears, 1 when the blow lands.
        float charge = open ? 1 : Mth.clamp((t - window.tellFrom()) / Math.max(1f, window.from() - window.tellFrom()), 0, 1);
        float[] colour = window.hit().kind() == Hit.Kind.CELESTIAL ? GOLD : STEEL;
        float pulse = .75f + .25f * Mth.sin(t * 1.3f);
        float alpha = open ? .85f : (.22f + .4f * charge) * pulse;
        Vec3 feet = entity.getPosition(partial);
        float yaw = actor.aimLocked() ? actor.lockedYaw() : entity.getViewYRot(partial);
        Frame frame = new Frame(feet, yaw);
        switch (window.volume()) {
            case Volume.Disc disc -> {
                Vec3 centre = actor.aim(disc.aim());
                if (centre == null) return;
                Vec3 floor = centre.add(0, LIFT, 0);
                float radius = (float) disc.radius();
                paint.ring(floor, radius, .22f, colour, Math.min(1, alpha + .25f));
                paint.flatDisk(floor, radius * charge, open ? WHITE : colour, open ? .7f : alpha * .7f);
                // Unlocked, the mark still follows: a second ring says so.
                if (!actor.aimLocked() && move.trailFrom >= 0) paint.ring(floor, radius * 1.25f, .08f, WHITE, .5f * pulse);
            }
            case Volume.Ring ring -> {
                Vec3 centre = actor.aim(ring.aim());
                if (centre == null) return;
                Vec3 floor = centre.add(0, LIFT, 0);
                if (!open) {
                    // Where the wave will stop, so its reach is known before it starts.
                    paint.ring(floor, (float) ring.maxRadius(), .1f, colour, alpha * .8f);
                } else {
                    float front = (float) Math.min(ring.maxRadius(), ring.startRadius() + ring.speed() * (t - window.from()));
                    paint.ring(floor, front - (float) ring.thickness() / 2, (float) ring.thickness(), WHITE, .8f);
                    paint.ring(floor, (float) ring.maxRadius(), .1f, colour, .35f);
                }
            }
            case Volume.Cone cone -> {
                Vec3 origin = frame.world(new Vec3(0, 0, cone.originForward()));
                Vec3 aim = actor.aim(1);
                Vec3 direction = move.aim == MoveDef.Aim.TARGET_BODY && aim != null && aim.subtract(origin).horizontalDistanceSqr() > .01
                        ? aim.subtract(origin).multiply(1, 0, 1).normalize() : frame.forward();
                double floorY = aim != null && move.aim == MoveDef.Aim.TARGET_BODY ? Math.min(feet.y, aim.y - .9) : feet.y;
                Vec3 apex = new Vec3(origin.x, floorY + LIFT, origin.z);
                paint.sector(apex, Frame.yawOf(direction), (float) cone.halfDeg(), (float) (cone.length() * charge), open ? WHITE : colour, alpha * .6f);
                paint.sectorEdge(apex, Frame.yawOf(direction), (float) cone.halfDeg(), (float) cone.length(), colour, Math.min(1, alpha + .2f));
            }
            case Volume.Beam beam -> {
                // The lane the light will take, on the floor under it.
                Vec3 origin = frame.world(new Vec3(0, 0, beam.originForward()));
                Vec3 aim = actor.aim(1);
                Vec3 direction = move.aim == MoveDef.Aim.TARGET_BODY && aim != null && aim.subtract(origin).horizontalDistanceSqr() > .01
                        ? aim.subtract(origin).multiply(1, 0, 1).normalize() : frame.forward();
                paint.lane(new Vec3(origin.x, feet.y + LIFT, origin.z), direction, (float) beam.length(), (float) beam.radius(), colour,
                        alpha * (open ? .35f : .55f), charge);
            }
            case Volume.Arc arc -> {
                double centreDeg = move.is(MoveDef.Flag.SIDED) && actor.moveSide() < 0 ? -arc.centreDeg() : arc.centreDeg();
                Vec3 apex = feet.add(0, LIFT, 0);
                // Bearings run to the right; yaw runs the same way.
                paint.sector(apex, (float) (yaw + centreDeg), (float) arc.halfDeg(), (float) (arc.radius() * charge), open ? WHITE : colour, alpha * .6f);
                paint.sectorEdge(apex, (float) (yaw + centreDeg), (float) arc.halfDeg(), (float) arc.radius(), colour, Math.min(1, alpha + .2f));
            }
            case Volume.Body body -> {
                // A charge: the lane it will take, known once the aim is frozen; until then it swings with him.
                double length = 0;
                for (RootMotion motion : move.motions) if (motion instanceof RootMotion.Dash dash) length = dash.max();
                Vec3 aim = actor.aim(1);
                Vec3 direction = frame.forward();
                if (aim != null) {
                    Vec3 to = aim.subtract(feet).multiply(1, 0, 1);
                    if (to.lengthSqr() > .01) {
                        direction = to.normalize();
                        for (RootMotion motion : move.motions) {
                            if (motion instanceof RootMotion.Dash dash) length = Math.min(dash.max(), to.length() + dash.overshoot());
                        }
                    }
                }
                if (length <= 0 || open) return;
                float half = (float) (entity.getBbWidth() / 2 + body.inflate());
                paint.lane(feet.add(0, LIFT, 0), direction, (float) length, half, colour, alpha * .55f, charge);
            }
            case Volume.Sweep sweep -> {
            }
        }
    }

    /** Additive, unlit, double-sided light that writes colour only and is hidden by blocks in front of it. */
    private static final class Light extends RenderType {
        static final RenderType TYPE = RenderType.create("merlins_inferno_combat_telegraph", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 4096, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setWriteMaskState(COLOR_WRITE)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setOutputState(WEATHER_TARGET)
                        .createCompositeState(false));

        private Light(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                      Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }

    /** Camera-relative quads laid flat on the ground. Every point given to it is in world space. */
    private static final class Painter {
        private final Matrix4f pose;
        private final VertexConsumer out;
        private final Vec3 camera;

        Painter(Matrix4f pose, VertexConsumer out, Vec3 camera) {
            this.pose = pose;
            this.out = out;
            this.camera = camera;
        }

        private void vertex(Vec3 world, float[] c, float alpha) {
            out.addVertex(pose, (float) (world.x - camera.x), (float) (world.y - camera.y), (float) (world.z - camera.z))
                    .setColor(c[0], c[1], c[2], Math.clamp(alpha, 0, 1));
        }

        private static Vec3 along(float yawDeg) {
            double r = Math.toRadians(yawDeg);
            return new Vec3(-Math.sin(r), 0, Math.cos(r));
        }

        void flatDisk(Vec3 centre, float radius, float[] c, float alpha) {
            if (radius <= 0 || alpha <= 0) return;
            int segments = 24;
            for (int i = 0; i < segments; i++) {
                Vec3 d0 = along(i * 360f / segments), d1 = along((i + 1) * 360f / segments);
                vertex(centre, c, alpha);
                vertex(centre, c, alpha);
                vertex(centre.add(d1.scale(radius)), c, alpha * .6f);
                vertex(centre.add(d0.scale(radius)), c, alpha * .6f);
            }
        }

        void ring(Vec3 centre, float radius, float width, float[] c, float alpha) {
            band(centre, 0, 180, radius, width, c, alpha);
        }

        /** A band {@code width} deep centred on {@code radius}, over {@code halfDeg} either side of {@code yawDeg}. */
        private void band(Vec3 centre, float yawDeg, float halfDeg, float radius, float width, float[] c, float alpha) {
            if (alpha <= 0 || radius <= 0) return;
            float r0 = Math.max(0, radius - width / 2), r1 = radius + width / 2;
            int segments = Math.max(4, (int) (halfDeg / 6));
            for (int i = 0; i < segments; i++) {
                Vec3 d0 = along(yawDeg - halfDeg + i * 2 * halfDeg / segments), d1 = along(yawDeg - halfDeg + (i + 1) * 2 * halfDeg / segments);
                vertex(centre.add(d0.scale(r0)), c, alpha);
                vertex(centre.add(d0.scale(r1)), c, alpha);
                vertex(centre.add(d1.scale(r1)), c, alpha);
                vertex(centre.add(d1.scale(r0)), c, alpha);
            }
        }

        /** A filled wedge from {@code apex}, {@code halfDeg} either side of {@code yawDeg}. */
        void sector(Vec3 apex, float yawDeg, float halfDeg, float radius, float[] c, float alpha) {
            if (alpha <= 0 || radius <= 0) return;
            int segments = Math.max(3, (int) (halfDeg / 6));
            for (int i = 0; i < segments; i++) {
                Vec3 d0 = along(yawDeg - halfDeg + i * 2 * halfDeg / segments), d1 = along(yawDeg - halfDeg + (i + 1) * 2 * halfDeg / segments);
                vertex(apex, c, alpha * .4f);
                vertex(apex, c, alpha * .4f);
                vertex(apex.add(d1.scale(radius)), c, alpha);
                vertex(apex.add(d0.scale(radius)), c, alpha);
            }
        }

        /** The wedge's outline: its far edge and, short of a full circle, its two sides. */
        void sectorEdge(Vec3 apex, float yawDeg, float halfDeg, float radius, float[] c, float alpha) {
            band(apex, yawDeg, halfDeg, radius, .14f, c, alpha);
            if (halfDeg >= 179) return;
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 d = along(yawDeg + sign * halfDeg);
                Vec3 side = new Vec3(-d.z, 0, d.x).scale(.07);
                Vec3 end = apex.add(d.scale(radius));
                vertex(apex.subtract(side), c, alpha);
                vertex(apex.add(side), c, alpha);
                vertex(end.add(side), c, alpha);
                vertex(end.subtract(side), c, alpha);
            }
        }

        /** A straight lane from {@code from}: its two edges, and a fill that runs down it as the blow nears. */
        void lane(Vec3 from, Vec3 direction, float length, float half, float[] c, float alpha, float charge) {
            Vec3 side = new Vec3(-direction.z, 0, direction.x);
            Vec3 end = from.add(direction.scale(length)), filled = from.add(direction.scale(length * charge));
            vertex(from.subtract(side.scale(half)), c, alpha);
            vertex(from.add(side.scale(half)), c, alpha);
            vertex(filled.add(side.scale(half)), c, alpha * .5f);
            vertex(filled.subtract(side.scale(half)), c, alpha * .5f);
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec3 edge = side.scale(sign * half), thin = side.scale(sign * (half + .12));
                vertex(from.add(edge), c, alpha + .3f);
                vertex(from.add(thin), c, alpha + .3f);
                vertex(end.add(thin), c, alpha + .3f);
                vertex(end.add(edge), c, alpha + .3f);
            }
        }
    }
}
