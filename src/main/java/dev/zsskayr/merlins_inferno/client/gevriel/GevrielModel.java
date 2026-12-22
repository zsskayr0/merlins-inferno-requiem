package dev.zsskayr.merlins_inferno.client.gevriel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.animation.BlockbenchRig;
import dev.zsskayr.merlins_inferno.client.animation.RigMesh;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.UncheckedIOException;

public final class GevrielModel extends EntityModel<GevrielEntity> {
    private final GevrielPose pose;
    private final BlockbenchRig rig;
    private final int handL;
    /** The left palm in rest-pose model pixels, just past the Hand_L pivot along the arm. */
    private static final org.joml.Vector3f PALM = new org.joml.Vector3f(-5.6f, 12.8f, 0);
    private final RigMesh body;
    public final RigMesh wing, halo;

    public GevrielModel(ResourceManager resources) {
        try (var geometry = resources.openAsReader(asset("rig"));
             var animation = resources.openAsReader(asset("motion"))) {
            var rig = new BlockbenchRig(geometry, animation);
            this.rig = rig;
            handL = rig.index("Hand_L");
            pose = new GevrielPose(rig);
            body = new RigMesh(rig, 0);
            wing = new RigMesh(rig, 1);
            halo = new RigMesh(rig, 2);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load Gevri'el", e);
        }
    }

    private static ResourceLocation asset(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "gevriel/" + name + ".json");
    }

    @Override
    public void setupAnim(GevrielEntity entity, float swing, float amount, float age, float yaw, float pitch) {
        float partial = Math.clamp(age - entity.tickCount, 0, 1);
        var state = entity.motion();
        long start = entity.cueStart();
        float elapsed = Math.max(0, entity.level().getGameTime() - start) + partial;
        var cue = entity.cue();
        // Authored gestures play at the fight's tempo, so the drawn impact meets the server's.
        if (cue != dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion.Cue.NONE
                && cue != dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion.Cue.MANIFESTATION)
            elapsed *= dev.zsskayr.merlins_inferno.entity.celestial.gevriel.GevrielTempo.TEMPO;
        var action = state.action(age, entity.cue(), start, elapsed, entity.deathTime, entity.isDeadOrDying(), partial);
        pose.evaluate(state, action, age, partial, yaw, pitch);
    }

    /** The left palm under {@code stack} (the render layer's frame), after the last {@link #setupAnim}. */
    public org.joml.Vector3f palm(PoseStack stack) {
        stack.pushPose();
        RigMesh.modelSpace(stack);
        stack.mulPose(rig.matrices[handL]);
        org.joml.Vector3f point = stack.last().pose().transformPosition(new org.joml.Vector3f(PALM));
        stack.popPose();
        return point;
    }

    @Override
    public void renderToBuffer(PoseStack stack, VertexConsumer vertices, int light, int overlay, int color) {
        body.renderToBuffer(stack, vertices, light, overlay, color);
    }
}
