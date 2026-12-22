package dev.zsskayr.merlins_inferno.client.gevriel;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion;
import dev.zsskayr.merlins_inferno.entity.celestial.gevriel.BladePath;
import dev.zsskayr.merlins_inferno.entity.celestial.gevriel.GevrielAction;
import dev.zsskayr.merlins_inferno.entity.celestial.gevriel.GevrielTempo;
import dev.zsskayr.merlins_inferno.entity.celestial.gevriel.GevrielTuning;

/**
 * The light of Gevri'el's actions, rebuilt every frame from the synced action alone: the beam's core, rings and seal, the
 * blade with its warning on the far side of a wall and the scar it leaves, the descent's disc and the phase's ring.
 * Geometry carries the silhouettes; particles only add a few sparks and follow the player's particle setting.
 * <p>
 * Everything is drawn with depth testing, so walls hide the blade inside them and the boss is never revealed through the
 * world; the blade's warning is drawn on the floor where it will land, in the target's own space.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class GevrielEffects {
    // Palette: luminous white, light blue, sapphire, deep blue and silver. No gold, no fire.
    private static final float[] WHITE = {1, 1, 1}, LIGHT = {.62f, .82f, 1}, SAPPHIRE = {.16f, .38f, .98f},
            DEEP = {.07f, .14f, .62f}, SILVER = {.8f, .85f, .92f};
    private static final Vector3f DUST_WHITE = new Vector3f(.9f, .95f, 1f), DUST_SAPPHIRE = new Vector3f(.2f, .4f, .98f);

    private record CachedBlade(int serial, BladePath path) {}

    private static final Map<Integer, CachedBlade> BLADES = new HashMap<>();

    private GevrielEffects() {
    }

    // --- shared timeline ---

    /** An authored duration at the fight's tempo. */
    private static float t(float authored) {
        return authored / GevrielTempo.TEMPO;
    }

    private static float elapsed(GevrielEntity boss, float partial) {
        return boss.level().getGameTime() - boss.actionStart() + partial;
    }

    private static Vec3 vec(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }

    private static Vec3 palm(GevrielEntity boss, float partial) {
        if (boss.renderedPalm != null && boss.tickCount - boss.renderedPalmTick <= 1) return boss.renderedPalm;
        return GevrielTuning.palmOrigin(boss.getPosition(partial), boss.getViewYRot(partial));
    }

    private static BladePath blade(GevrielEntity boss) {
        if (boss.aimLength() < 0) return null;
        CachedBlade cached = BLADES.get(boss.getId());
        if (cached != null && cached.serial == boss.actionSerial()) return cached.path;
        Vec3 origin = vec(boss.aimA()), lock = vec(boss.aimB());
        Vec3 flat = lock.subtract(origin).multiply(1, 0, 1);
        if (flat.lengthSqr() < 1e-4) return null;
        BladePath path = BladePath.trace(BladePath.terrain(boss.level()), origin.x, origin.y, origin.z, flat.x, flat.z,
                flat.length(), lock.y, GevrielTuning.BLADE_RANGE);
        BLADES.put(boss.getId(), new CachedBlade(boss.actionSerial(), path));
        return path;
    }

    private static double bladeStop(GevrielEntity boss, BladePath path) {
        return Math.min(Math.min(boss.aimLength(), GevrielTuning.BLADE_RANGE), path.length());
    }

    // --- drawing ---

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
            if (!(entity instanceof GevrielEntity boss) || boss.action() == null) continue;
            if (paint == null) paint = new Painter(event.getPoseStack().last().pose(), buffers.getBuffer(Light.TYPE), camera);
            float e = elapsed(boss, partial);
            switch (boss.action()) {
                case BEAM -> beam(paint, boss, e, partial);
                case BLADE -> blade(paint, boss, e, partial);
                case PALM -> palmStrike(paint, boss, e, partial);
                case DESCENT -> descent(paint, boss, e);
                case PHASE_SHIFT -> phase(paint, boss, e, partial);
                case STEP -> {
                }
            }
        }
        if (paint != null) buffers.endBatch(Light.TYPE);
    }

    private static void beam(Painter p, GevrielEntity boss, float e, float partial) {
        Vec3 hand = palm(boss, partial);
        float charge = GevrielMotion.fade(e / t(36));
        boolean locked = boss.aimLength() >= 0 && e >= GevrielTuning.BEAM_LOCK;
        Vec3 origin = locked ? vec(boss.aimA()) : hand;
        Vec3 axis = locked ? vec(boss.aimB()).subtract(origin).normalize() : Vec3.directionFromRotation(0, boss.getViewYRot(partial));
        float spin = e * .09f;
        if (e < GevrielTuning.BEAM_ACTIVE_START) {
            // The core compresses between two rings; a brief silence after the release, then the crack.
            float squeeze = e >= GevrielTuning.BEAM_RELEASE ? 1 - .3f * GevrielMotion.fade((e - GevrielTuning.BEAM_RELEASE) / t(8)) : 1;
            float r = (.1f + .32f * charge) * squeeze;
            p.disk(hand, r * 2.8f, SAPPHIRE, .4f * charge, 0);
            p.disk(hand, r, WHITE, .95f, .25f);
            p.ring(hand, axis, .55f + .1f * (1 - charge), .05f, LIGHT, .8f * charge, spin);
            p.ring(hand, axis, .85f, .04f, SAPPHIRE, .7f * charge, -spin * 1.3f);
            if (locked) {
                Vec3 end = origin.add(axis.scale(boss.aimLength()));
                p.ribbon(origin, end, .07f, WHITE, .75f, LIGHT, .6f);
            }
            return;
        }
        float length = Math.max(0, boss.aimLength());
        if (e <= GevrielTuning.BEAM_EMIT_END + t(8)) {
            float out = e < GevrielTuning.BEAM_EMIT_END ? 1 : 1 - (e - GevrielTuning.BEAM_EMIT_END) / t(8);
            float grow = GevrielMotion.fade((e - GevrielTuning.BEAM_ACTIVE_START + 1) / 3.5f);
            float flicker = 1 + .06f * (float) Math.sin(e * 2.1f);
            float w = out * flicker;
            Vec3 end = origin.add(axis.scale(length * grow));
            p.ribbon(origin, end, 1.7f * w, DEEP, .35f, DEEP, .25f);
            p.ribbon(origin, end, 1.05f * w, SAPPHIRE, .55f, SAPPHIRE, .45f);
            p.ribbon(origin, end, .55f * w, LIGHT, .8f, LIGHT, .75f);
            p.ribbon(origin, end, .22f * w, WHITE, 1, WHITE, 1);
            // A cross-section ribbon too, so the beam keeps its body seen from any side.
            p.ribbonAround(origin, end, axis, .9f * w, SAPPHIRE, .3f);
            for (float d = (e * .9f) % 3; d < length * grow; d += 3) {
                p.ring(origin.add(axis.scale(d)), axis, .95f * w, .07f, LIGHT, .5f * w, spin + d);
            }
            if (grow > .9f) {
                p.disk(end, 1.4f * w, WHITE, .9f, 0);
                p.ring(end, axis, 1.15f * w, .1f, LIGHT, .8f * w, -spin * 2);
            }
            if (hand.distanceToSqr(origin) < 9) p.ribbon(hand, origin, .22f * w, WHITE, .9f, WHITE, 1);
        }
        // The emission stays at the fixed point as a seal of light while the hand lowers, then the rings come undone.
        float seal = e < GevrielTuning.BEAM_EMIT_END ? 1 : 1 - (e - GevrielTuning.BEAM_EMIT_END) / t(22);
        if (seal > 0) {
            p.disk(origin, .7f * seal, WHITE, .9f * seal, 0);
            p.ring(origin, axis, .9f + (1 - seal) * .8f, .06f, LIGHT, .7f * seal, spin);
            p.ring(origin, axis, 1.2f + (1 - seal) * 1.1f, .04f, SILVER, .5f * seal, -spin);
        }
    }

    private static void blade(Painter p, GevrielEntity boss, float e, float partial) {
        if (e < GevrielTuning.BLADE_LAUNCH) {
            // The light in the palm narrows into a vertical stroke.
            Vec3 hand = palm(boss, partial);
            float t = GevrielMotion.fade(e / t(30));
            p.ribbon(hand.add(0, -.45 * t, 0), hand.add(0, .45 * t, 0), .05f + .07f * t, WHITE, .95f, LIGHT, .9f);
            p.disk(hand, .3f * t, SAPPHIRE, .45f * t, 0);
        }
        BladePath path = e >= GevrielTuning.BLADE_LOCK ? blade(boss) : null;
        if (path == null) return;
        Vec3 origin = vec(boss.aimA()), lock = vec(boss.aimB());
        double lockDist = Math.hypot(lock.x - origin.x, lock.z - origin.z);
        double stop = bladeStop(boss, path);
        double front = Math.min(GevrielTuning.bladeFront(e), stop);
        // The warning: a narrow line across the target's locked position with an approach arrow, on its own floor.
        double warnEnd = lockDist + GevrielTuning.BLADE_WARN_HALF;
        if (front < warnEnd && e < GevrielAction.BLADE.decide) {
            float intensity = e < GevrielTuning.BLADE_RELEASE_CUE ? .55f + .15f * (float) Math.sin(e * .6f) : 1;
            double from = Math.max(Math.max(0, lockDist - GevrielTuning.BLADE_WARN_HALF), front);
            p.floor(path, from, Math.min(warnEnd, stop), .5f, SAPPHIRE, .35f * intensity, .04);
            p.floor(path, from, Math.min(warnEnd, stop), .12f, WHITE, .9f * intensity, .045);
            for (int k = 0; k < 2; k++) {
                double tip = lockDist - GevrielTuning.BLADE_WARN_HALF - .6 - k * 1.1 + (e * .06) % 1.1;
                if (tip > front + .6 && tip > .6) p.chevron(path, tip, LIGHT, .85f * intensity);
            }
        }
        if (e < GevrielTuning.BLADE_LAUNCH) return;
        float launched = e - GevrielTuning.BLADE_LAUNCH;
        // The scar of light fades about twelve ticks after the front has passed.
        double scarFrom = Math.max(0, front - GevrielTuning.BLADE_SPEED * GevrielTuning.BLADE_SCAR_TICKS);
        for (double d = scarFrom; d < front; d += .5) {
            double next = Math.min(front, d + .5);
            float a0 = 1 - (float) ((launched - d / GevrielTuning.BLADE_SPEED) / GevrielTuning.BLADE_SCAR_TICKS);
            float a1 = 1 - (float) ((launched - next / GevrielTuning.BLADE_SPEED) / GevrielTuning.BLADE_SCAR_TICKS);
            p.floorSegment(path, d, next, .3f, LIGHT, Math.max(0, a0) * .8f, Math.max(0, a1) * .8f, .03);
        }
        // The front: tall and thin, white at the edge and blue along its tail. It fades where it stopped.
        double reached = GevrielTuning.bladeFront(e);
        float fade = reached <= stop ? 1 : 1 - (float) Math.min(1, (reached - stop) / (GevrielTuning.BLADE_SPEED * 4));
        if (fade > 0 && front > 0) p.bladeSheet(path, front, fade);
    }

    private static void palmStrike(Painter p, GevrielEntity boss, float e, float partial) {
        if (e < t(6) || e > t(22)) return;
        Vec3 hand = palm(boss, partial);
        float glow = e < GevrielTuning.PALM_HIT_FROM ? GevrielMotion.fade((e - t(6)) / t(9)) : 1 - (e - GevrielTuning.PALM_HIT_FROM) / t(7);
        if (glow <= 0) return;
        p.disk(hand, .28f * glow + .05f, WHITE, .95f * glow, 0);
        if (e >= GevrielTuning.PALM_HIT_FROM) {
            Vec3 axis = Vec3.directionFromRotation(0, boss.getViewYRot(partial));
            float k = (e - GevrielTuning.PALM_HIT_FROM) / t(7);
            p.ring(hand.add(axis.scale(k * 1.5)), axis, .4f + k * 1.2f, .08f, LIGHT, .8f * (1 - k), 0);
        }
    }

    private static void descent(Painter p, GevrielEntity boss, float e) {
        if (boss.aimLength() <= 0 || e < GevrielTuning.DESCENT_MARK) return;
        Vec3 mark = vec(boss.aimA()).add(0, .04, 0);
        float r = (float) GevrielTuning.DESCENT_RADIUS;
        Vec3 up = new Vec3(0, 1, 0);
        if (e < GevrielTuning.DESCENT_IMPACT_FROM + 1) {
            float closing = 1 - (e - GevrielTuning.DESCENT_MARK) / (GevrielTuning.DESCENT_IMPACT_FROM - GevrielTuning.DESCENT_MARK);
            p.flatDisk(mark, r, SAPPHIRE, .14f);
            p.ring(mark, up, r, .12f, SILVER, .9f, 0);
            p.ring(mark, up, Math.max(.1f, r * closing), .08f, LIGHT, .85f, 0);
        }
        float since = e - GevrielTuning.DESCENT_IMPACT_FROM;
        if (since >= 0 && since < 10) {
            p.ring(mark, up, r + since * .16f, .2f * (1 - since / 10), WHITE, 1 - since / 10, 0);
        }
    }

    private static void phase(Painter p, GevrielEntity boss, float e, float partial) {
        if (e > t(34)) return;
        Vec3 crown = boss.getPosition(partial).add(0, boss.getBbHeight() + .2, 0);
        float t = e / t(34);
        p.ring(crown, new Vec3(0, 1, 0), 1 + t * 3.5f, .12f * (1 - t) + .02f, LIGHT, 1 - t, 0);
        p.ring(crown.add(0, -1.6, 0), new Vec3(0, 1, 0), .6f + t * 4.5f, .08f * (1 - t) + .02f, SILVER, .7f * (1 - t), 0);
    }

    // --- sparks ---

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused()) {
            if (level == null) BLADES.clear();
            return;
        }
        BLADES.keySet().removeIf(id -> !(level.getEntity(id) instanceof GevrielEntity boss) || boss.action() != GevrielAction.BLADE);
        RandomSource random = level.getRandom();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof GevrielEntity boss) || boss.action() == null) continue;
            int e = (int) (level.getGameTime() - boss.actionStart());
            switch (boss.action()) {
                case BEAM -> {
                    Vec3 hand = palm(boss, 0);
                    if (e < GevrielTuning.BEAM_LOCK && e % 2 == 0) {
                        Vec3 from = hand.add(random.nextGaussian() * .6, random.nextGaussian() * .6, random.nextGaussian() * .6);
                        Vec3 v = hand.subtract(from).scale(.12);
                        level.addParticle(ParticleTypes.END_ROD, from.x, from.y, from.z, v.x, v.y, v.z);
                    }
                    if (e >= GevrielTuning.BEAM_ACTIVE_START && e <= GevrielTuning.BEAM_ACTIVE_END && boss.aimLength() > 0) {
                        Vec3 origin = vec(boss.aimA());
                        Vec3 axis = vec(boss.aimB()).subtract(origin).normalize();
                        Vec3 end = origin.add(axis.scale(boss.aimLength()));
                        for (int i = 0; i < 2; i++) {
                            level.addParticle(ParticleTypes.END_ROD, end.x, end.y, end.z, random.nextGaussian() * .15,
                                    random.nextGaussian() * .15, random.nextGaussian() * .15);
                        }
                        level.addParticle(new DustParticleOptions(DUST_SAPPHIRE, 1.4f), end.x, end.y, end.z, 0, 0, 0);
                    }
                }
                case BLADE -> {
                    BladePath path = e >= GevrielTuning.BLADE_LOCK ? blade(boss) : null;
                    if (path == null) break;
                    Vec3 lock = vec(boss.aimB());
                    if (e < GevrielTuning.BLADE_LAUNCH && e % 4 == 0) {
                        level.addParticle(ParticleTypes.END_ROD, lock.x, lock.y + .1, lock.z, 0, .04, 0);
                    }
                    double front = Math.min(GevrielTuning.bladeFront(e), bladeStop(boss, path));
                    if (e > GevrielTuning.BLADE_LAUNCH && GevrielTuning.bladeFront(e) <= bladeStop(boss, path)) {
                        double y = path.baseAt(front);
                        level.addParticle(new DustParticleOptions(DUST_WHITE, 1f), path.x(front), y + .2, path.z(front), 0, 0, 0);
                        level.addParticle(new DustParticleOptions(DUST_SAPPHIRE, 1.2f), path.x(front), y + .05 + random.nextDouble(),
                                path.z(front), 0, 0, 0);
                    }
                }
                case PALM -> {
                    if (e == GevrielTuning.PALM_HIT_FROM) {
                        Vec3 hand = palm(boss, 0);
                        Vec3 axis = Vec3.directionFromRotation(0, boss.getYRot());
                        for (int i = 0; i < 8; i++) {
                            level.addParticle(ParticleTypes.END_ROD, hand.x, hand.y, hand.z, axis.x * .3 + random.nextGaussian() * .08,
                                    random.nextGaussian() * .08, axis.z * .3 + random.nextGaussian() * .08);
                        }
                    }
                }
                case DESCENT, STEP, PHASE_SHIFT -> {
                }
            }
        }
    }

    // --- primitives ---

    /** Additive, unlit, double-sided light that writes colour only and is hidden by blocks in front of it. */
    private static final class Light extends RenderType {
        static final RenderType TYPE = RenderType.create("merlins_inferno_gevriel_light", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 8192, false, true,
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

    /** Camera-relative quads. Every point given to it is in world space. */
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

        private void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, float[] ca, float aa, float[] cb, float ab) {
            vertex(a, ca, aa);
            vertex(b, ca, aa);
            vertex(c, cb, ab);
            vertex(d, cb, ab);
        }

        /** A band from a to b, turned to face the camera. */
        void ribbon(Vec3 a, Vec3 b, float width, float[] ca, float aa, float[] cb, float ab) {
            Vec3 along = b.subtract(a);
            Vec3 view = a.add(b).scale(.5).subtract(camera);
            Vec3 side = along.cross(view);
            if (side.lengthSqr() < 1e-8) return;
            side = side.normalize().scale(width / 2);
            quad(a.subtract(side), a.add(side), b.add(side), b.subtract(side), ca, aa, cb, ab);
        }

        /** A band through the axis, perpendicular to the camera-facing one, for body seen side-on. */
        void ribbonAround(Vec3 a, Vec3 b, Vec3 axis, float width, float[] c, float alpha) {
            Vec3 view = a.add(b).scale(.5).subtract(camera);
            Vec3 side = axis.cross(view);
            if (side.lengthSqr() < 1e-8) return;
            Vec3 normal = side.cross(axis).normalize().scale(width / 2);
            quad(a.subtract(normal), a.add(normal), b.add(normal), b.subtract(normal), c, alpha, c, alpha);
        }

        /** A soft glowing disc facing the camera: full at the centre, {@code edge} at the rim. */
        void disk(Vec3 centre, float radius, float[] c, float alpha, float edge) {
            if (radius <= 0) return;
            Vec3 view = centre.subtract(camera);
            Vec3 u = view.cross(new Vec3(0, 1, 0));
            if (u.lengthSqr() < 1e-8) u = new Vec3(1, 0, 0);
            u = u.normalize();
            Vec3 v = u.cross(view).normalize();
            fan(centre, u, v, radius, c, alpha, edge * alpha, 16);
        }

        /** A horizontal disc on the floor. */
        void flatDisk(Vec3 centre, float radius, float[] c, float alpha) {
            fan(centre, new Vec3(1, 0, 0), new Vec3(0, 0, 1), radius, c, alpha, alpha, 24);
        }

        private void fan(Vec3 centre, Vec3 u, Vec3 v, float radius, float[] c, float inner, float outer, int segments) {
            for (int i = 0; i < segments; i++) {
                double a0 = i * Math.PI * 2 / segments, a1 = (i + 1) * Math.PI * 2 / segments;
                Vec3 p0 = centre.add(u.scale(Math.cos(a0) * radius)).add(v.scale(Math.sin(a0) * radius));
                Vec3 p1 = centre.add(u.scale(Math.cos(a1) * radius)).add(v.scale(Math.sin(a1) * radius));
                vertex(centre, c, inner);
                vertex(centre, c, inner);
                vertex(p1, c, outer);
                vertex(p0, c, outer);
            }
        }

        /** A flat band of light around {@code axis}, the inner and outer edge {@code width} apart. */
        void ring(Vec3 centre, Vec3 axis, float radius, float width, float[] c, float alpha, float phase) {
            if (alpha <= 0 || radius <= 0) return;
            Vec3 n = axis.normalize();
            Vec3 u = n.cross(Math.abs(n.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 v = n.cross(u);
            int segments = 28;
            float r0 = radius - width / 2, r1 = radius + width / 2;
            for (int i = 0; i < segments; i++) {
                double a0 = phase + i * Math.PI * 2 / segments, a1 = phase + (i + 1) * Math.PI * 2 / segments;
                Vec3 d0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0)));
                Vec3 d1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
                // A notch every seventh segment gives the ring its geometric reading.
                float a = i % 7 == 0 ? alpha * .35f : alpha;
                quad(centre.add(d0.scale(r0)), centre.add(d0.scale(r1)), centre.add(d1.scale(r1)), centre.add(d1.scale(r0)),
                        c, a, c, a);
            }
        }

        private Vec3 onFloor(BladePath path, double d, double side, double lift) {
            return new Vec3(path.x(d) - path.dirZ() * side, path.baseAt(d) + lift, path.z(d) + path.dirX() * side);
        }

        void floor(BladePath path, double from, double to, float width, float[] c, float alpha, double lift) {
            for (double d = from; d < to; d += .5) floorSegment(path, d, Math.min(to, d + .5), width, c, alpha, alpha, lift);
        }

        void floorSegment(BladePath path, double d0, double d1, float width, float[] c, float a0, float a1, double lift) {
            double w = width / 2.0;
            quad(onFloor(path, d0, -w, lift), onFloor(path, d0, w, lift), onFloor(path, d1, w, lift), onFloor(path, d1, -w, lift),
                    c, a0, c, a1);
        }

        /** An arrow on the floor pointing the way the blade will come. */
        void chevron(BladePath path, double tip, float[] c, float alpha) {
            Vec3 point = onFloor(path, tip, 0, .05);
            for (int s = -1; s <= 1; s += 2) {
                Vec3 back = onFloor(path, tip - .55, s * .5, .05);
                Vec3 along = point.subtract(back);
                Vec3 side = along.cross(new Vec3(0, 1, 0)).normalize().scale(.06);
                quad(back.subtract(side), back.add(side), point.add(side), point.subtract(side), c, alpha * .6f, c, alpha);
            }
        }

        /** The blade at {@code front}: a tall sheet along its travel, white edge, tapering blue tail, and its glow. */
        void bladeSheet(BladePath path, double front, float fade) {
            double tail = 1.6, height = GevrielTuning.BLADE_HEIGHT;
            int strips = 6;
            for (int i = 0; i < strips; i++) {
                double s0 = (double) i / strips, s1 = (double) (i + 1) / strips;
                double d0 = Math.max(0, front - tail * s0), d1 = Math.max(0, front - tail * s1);
                double b0 = path.baseAt(d0), b1 = path.baseAt(d1);
                double taper0 = s0 * .38 * height, taper1 = s1 * .38 * height;
                float a0 = fade * (1 - (float) s0) * .9f, a1 = fade * (1 - (float) s1) * .9f;
                float[] c0 = i == 0 ? WHITE : LIGHT, c1 = SAPPHIRE;
                Vec3 lo0 = new Vec3(path.x(d0), b0 + .05 + taper0, path.z(d0)), hi0 = new Vec3(path.x(d0), b0 + height - taper0, path.z(d0));
                Vec3 lo1 = new Vec3(path.x(d1), b1 + .05 + taper1, path.z(d1)), hi1 = new Vec3(path.x(d1), b1 + height - taper1, path.z(d1));
                vertex(lo0, c0, a0);
                vertex(hi0, c0, a0);
                vertex(hi1, c1, a1);
                vertex(lo1, c1, a1);
            }
            double base = path.baseAt(front);
            Vec3 bottom = new Vec3(path.x(front), base + .05, path.z(front)), top = new Vec3(path.x(front), base + height, path.z(front));
            ribbon(bottom, top, .8f, SAPPHIRE, .4f * fade, SAPPHIRE, .3f * fade);
            ribbon(bottom, top, .26f, WHITE, fade, WHITE, .95f * fade);
        }
    }
}
