package dev.zsskayr.merlins_inferno.client.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Frame;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatActor;

/**
 * The ray of any {@link CombatActor} whose move has a {@link Volume.Beam}: light gathering where it will leave from and
 * a thread along the line it will take while it is announced, a lance that runs that line slowly and then fast, and
 * then the shaft itself, pale blue about a white core, as thick as what it hurts and no longer than the first wall.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class BeamRenderer {
    /** Ticks the lance takes to run the line before the ray breaks, ticks the ray takes to thin away, rings on it. */
    private static final float LANCE = 6, AFTER = 8;
    private static final int RINGS = 5;

    private BeamRenderer() {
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
        GlowPainter paint = null;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof CombatActor actor) || !entity.isAlive()) continue;
            MoveDef move = actor.move();
            if (move == null || actor.moveAborted()) continue;
            Volume.Beam beam = null;
            int tell = 0, from = 0, to = 0;
            for (Window window : move.windows) {
                if (!(window.volume() instanceof Volume.Beam found)) continue;
                if (beam == null) {
                    beam = found;
                    tell = window.tellFrom();
                    from = window.from();
                }
                to = window.to();
            }
            if (beam == null) continue;
            float t = actor.moveElapsed(partial);
            if (t < tell || t > to + AFTER) continue;
            if (paint == null) paint = new GlowPainter(event.getPoseStack().last().pose(), buffers.getBuffer(GlowPainter.type()), camera, camera);
            draw(paint, level, entity, actor, move, beam, t, tell, from, to, partial);
        }
        if (paint != null) buffers.endBatch(GlowPainter.type());
    }

    private static void draw(GlowPainter paint, ClientLevel level, Entity entity, CombatActor actor, MoveDef move, Volume.Beam beam, float t,
                             int tell, int from, int to, float partial) {
        float yaw = actor.aimLocked() ? actor.lockedYaw() : entity.getViewYRot(partial);
        Frame frame = new Frame(entity.getPosition(partial), yaw);
        Vec3 origin = frame.world(new Vec3(0, beam.originUp(), beam.originForward()));
        Vec3 aim = actor.aim(1);
        Vec3 direction = move.aim == MoveDef.Aim.TARGET_BODY && aim != null && aim.distanceToSqr(origin) > .01 ? aim.subtract(origin).normalize() : frame.forward();
        Vec3 tip = origin.add(direction.scale(beam.length()));
        HitResult wall = level.clip(new ClipContext(origin, tip, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        boolean stopped = wall.getType() != HitResult.Type.MISS;
        if (stopped) tip = wall.getLocation();
        float length = (float) tip.distanceTo(origin);
        float r = (float) beam.radius();
        float flicker = 1 + .05f * Mth.sin(t * 2.3f) + .03f * Mth.sin(t * 5.1f);
        float spin = t * .12f;
        if (t < from) {
            // Gathering: the light is pressed small between two rings while a cross of it grows, and once the aim is
            // frozen a lance creeps out along the line, slowly, then faster, to be there in full as the ray breaks.
            float charge = Mth.clamp((t - tell) / Math.max(1f, from - tell), 0, 1);
            float eased = charge * charge * (3 - 2 * charge);
            paint.disk(origin, r * (2.2f + 1.6f * eased) * flicker, GlowPainter.AZURE, .22f + .2f * eased);
            paint.disk(origin, r * (.7f + 1.1f * eased) * flicker, GlowPainter.PALE, .45f + .4f * eased);
            paint.disk(origin, r * (.2f + .5f * eased), GlowPainter.WHITE, 1);
            paint.ring(origin, direction, r * (2.1f - 1.2f * eased), .1f, GlowPainter.PALE, .25f + .6f * eased, spin * 2);
            paint.ring(origin, direction, r * (2.8f - 1.5f * eased), .07f, GlowPainter.SKY, .2f + .45f * eased, -spin * 2.6f);
            paint.flare(origin, r * (.6f + 2.6f * eased) * flicker, r * .22f, 2, 0, GlowPainter.WHITE, .35f + .55f * eased);
            paint.flare(origin, r * (.4f + 1.3f * eased), r * .16f, 2, (float) (Math.PI / 4), GlowPainter.SKY, .2f + .35f * eased);
            if (actor.aimLocked()) {
                paint.ribbon(origin, tip, .06f, GlowPainter.PALE, .55f, .2f);
                float out = Mth.clamp((t - (from - LANCE)) / LANCE, 0, 1);
                if (out > 0) {
                    Vec3 head = origin.add(direction.scale(length * out * out * out));
                    paint.beam(origin, head, r * .9f, r * .5f, GlowPainter.SKY, .6f, .5f);
                    paint.beam(origin, head, r * .4f, r * .2f, GlowPainter.WHITE, 1, .9f);
                    paint.disk(head, r * .7f * flicker, GlowPainter.PALE, .8f);
                    paint.flare(head, r * 1.1f, r * .12f, 2, 0, GlowPainter.WHITE, .7f);
                }
            }
            return;
        }
        // Loosed: it breaks out wide, settles, and beats once with every stretch of harm; afterwards it thins away.
        float since = t - from;
        float fade = t <= to ? 1 : Mth.clamp(1 - (t - to) / AFTER, 0, 1);
        float open = Mth.clamp(since / 3f, 0, 1);
        float burst = (.35f + .65f * open * open * (3 - 2 * open)) * (1 + .3f * Mth.clamp(1 - since / 6f, 0, 1));
        float beat = 1 + .1f * Mth.clamp(1 - (since % 10) / 4f, 0, 1);
        float w = r * burst * beat * flicker * fade;
        paint.beam(origin, tip, w * 4.6f, w * 5.4f, GlowPainter.AZURE, .32f * fade, .24f * fade);
        paint.beam(origin, tip, w * 3.2f, w * 3.7f, GlowPainter.SKY, .55f * fade, .45f * fade);
        paint.beam(origin, tip, w * 2.1f, w * 2.4f, GlowPainter.PALE, .9f * fade, .8f * fade);
        paint.beam(origin, tip, w * 1.2f, w * 1.3f, GlowPainter.WHITE, 1, 1);
        paint.ribbon(origin, tip, w * .34f, GlowPainter.WHITE, fade, fade);
        paint.ribbonAround(origin, tip, w * 1.5f, GlowPainter.SKY, .22f * fade);
        // Rings of it run down the shaft, slow where they leave his hand and quickening on the way.
        for (int k = 0; k < RINGS; k++) {
            float s = (t * .055f + (float) k / RINGS) % 1;
            paint.ring(origin.add(direction.scale(length * s * s)), direction, w * (1.15f + .7f * s), .12f + .1f * s, GlowPainter.PALE,
                    .6f * (1 - s) * fade, spin + k);
        }
        // Where it leaves him: the glare, a cross of light and the two rings it was pressed between.
        paint.disk(origin, w * 2.9f, GlowPainter.SKY, .55f * fade);
        paint.disk(origin, w * 1.6f, GlowPainter.WHITE, fade);
        paint.flare(origin, w * 4.4f, w * .3f, 2, 0, GlowPainter.WHITE, .9f * fade);
        paint.flare(origin, w * 2.5f, w * .22f, 2, (float) (Math.PI / 4), GlowPainter.PALE, .55f * fade);
        float undone = 1 - fade;
        paint.ring(origin, direction, r * (1.5f + 1.2f * undone), .12f, GlowPainter.PALE, .8f * fade, spin * 2);
        paint.ring(origin, direction, r * (2.1f + 1.9f * undone), .08f, GlowPainter.SKY, .55f * fade, -spin * 2.6f);
        // Where it ends: against a wall it splashes, in the open it only tapers into its own glow.
        paint.disk(tip, w * (stopped ? 3f : 2f), GlowPainter.PALE, (stopped ? .85f : .5f) * fade);
        if (stopped) {
            paint.disk(tip, w * 1.4f, GlowPainter.WHITE, fade);
            paint.ring(tip, direction, w * (1.3f + .5f * Mth.sin(t * .8f)), .14f, GlowPainter.PALE, .7f * fade, -spin * 3);
            paint.flare(tip, w * 2.6f, w * .24f, 2, t * .1f, GlowPainter.WHITE, .7f * fade);
        }
    }
}
