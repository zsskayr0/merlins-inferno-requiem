package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.zsskayr.merlins_inferno.client.EggView;
import dev.zsskayr.merlins_inferno.client.PandoraView;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Lays the inspection view, or the look at an open Pandora's Box or an egg, over the finished one. Wrapping the method, rather than injecting at its end, gives it the last
 * word even over cameras that cancel the vanilla setup (Epic Fight's third person does).
 */
@Mixin(value = Camera.class, priority = 2000)
public abstract class InspectionCameraMixin {
    @Shadow private Vec3 position;
    @Shadow private float xRot;
    @Shadow private float yRot;
    @Shadow private float roll;
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);

    @WrapMethod(method = "setup")
    private void merlins_inferno$inspect(BlockGetter level, Entity entity, boolean outside, boolean reverse,
                                         float partialTick, Operation<Void> original) {
        original.call(level, entity, outside, reverse, partialTick);
        var pose = InspectionCamera.view(level, entity, position, yRot, xRot, roll, detached, partialTick);
        if (pose == null) pose = PandoraView.view(level, entity, position, yRot, xRot, roll, detached);
        if (pose == null) pose = EggView.view(level, entity, position, yRot, xRot, roll, detached);
        if (pose == null) return;
        setRotation(pose.yaw(), pose.pitch(), pose.roll());
        setPosition(pose.position());
        detached = pose.showPlayer();
    }
}
