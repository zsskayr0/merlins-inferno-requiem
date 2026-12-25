package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The roots round whoever Rooted holds, whatever draws the body itself: they shoot up, hold, and draw back into the ground. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class RootsRenderer {
    private static final RenderType SKIN = RenderType.entityCutout(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/rooted.png"));
    /** Ticks to grow and to let go, and how far away they are still drawn. */
    private static final float GROWS = 8, LEAVES = 6;
    private static final double SEEN = 80;
    private static final class Hold {
        RootShape shape;
        float wide, high, grown;
        double last;
    }
    private static final Map<Entity, Hold> HOLDS = new WeakHashMap<>();

    private RootsRenderer() {}

    static void forget() { HOLDS.clear(); }

    @SubscribeEvent static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft game = Minecraft.getInstance();
        ClientLevel level = game.level;
        if (level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = level.getGameTime() + (double) partial;
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = game.renderBuffers().bufferSource();
        VertexConsumer paint = null;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity one)) continue;
            boolean held = one.isAlive() && one.hasData(ModAttachments.ROOTED) && one.getData(ModAttachments.ROOTED);
            Hold hold = HOLDS.get(one);
            if (hold == null) {
                if (!held || !one.onGround()) continue; // they come out of the ground, so not before it is down
                HOLDS.put(one, hold = new Hold());
                hold.last = now;
            }
            float passed = (float) Math.clamp(now - hold.last, 0, 20);
            hold.last = now;
            hold.grown = held ? Math.min(1, hold.grown + passed / GROWS) : hold.grown - passed / LEAVES;
            if (hold.grown <= 0 && !held) {
                HOLDS.remove(one);
                continue;
            }
            Vec3 at = one.getPosition(partial);
            if (at.distanceToSqr(camera) > SEEN * SEEN || !event.getFrustum().isVisible(one.getBoundingBox().inflate(1.5))) continue;
            // out of the eyes of whoever is in them
            boolean own = one == event.getCamera().getEntity() && !event.getCamera().isDetached();
            float wide = one.getBbWidth(), high = one.getBbHeight() * (own ? .55F : 1);
            if (hold.shape == null || hold.wide != wide || hold.high != high) {
                hold.shape = new RootShape(hold.wide = wide, hold.high = high, one.getId());
            }
            if (paint == null) paint = buffers.getBuffer(SKIN);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.x, at.y + .4, at.z));
            float x = (float) (at.x - camera.x), y = (float) (at.y - camera.y), z = (float) (at.z - camera.z);
            PoseStack.Pose pose = event.getPoseStack().last();
            VertexConsumer to = paint;
            hold.shape.draw(hold.grown, (px, py, pz, u, v, nx, ny, nz) -> to.addVertex(pose, x + px, y + py, z + pz).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz));
        }
        if (paint != null) buffers.endBatch(SKIN);
    }
}
