package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.client.LavaSight;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shader packs read the fluid around the camera (Iris' isEyeInWater) to draw their own lava fog, which no fog event can
 * touch. While the Hell Sight is on, the camera reports no fluid when it is in lava, so the pack draws no lava fog.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow protected abstract void setPosition(Vec3 position);
    @Unique private double merlins_inferno$cameraDrift;
    @Unique private double merlins_inferno$cameraLift;
    @Unique private double merlins_inferno$cameraTime = Double.NaN;
    @Unique private Entity merlins_inferno$cameraPlayer;

    @Inject(method = "setup", at = @At("RETURN"))
    private void merlins_inferno$wingCamera(BlockGetter level, Entity entity, boolean detached,
                                          boolean reverse, float partialTick, CallbackInfo ci) {
        // the view rides the line the Hyde is drawn along, not the box that takes each step whole
        if (entity instanceof LocalPlayer rider && rider.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.HydeEntity mount) {
            double up = mount.footing().up(partialTick);
            if (Math.abs(up) > 1e-3) merlins_inferno$offset(level, rider, new Vec3(0, up, 0));
        }
        if (!detached && entity instanceof LocalPlayer rider
                && rider.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.HydeEntity climber) {
            Vec3 lean = dev.zsskayr.merlins_inferno.client.HydeChaseCamera.wallEyes(climber, partialTick);
            if (lean.lengthSqr() > 0) merlins_inferno$offset(level, rider, lean);
        }
        if (!detached && entity instanceof LocalPlayer rider && rider.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern) {
            Vec3 eyes = dev.zsskayr.merlins_inferno.client.wyvern.WyvernView.eyes(wyvern, partialTick).subtract(((Camera)(Object)this).getPosition());
            if (eyes.lengthSqr() > 1e-6) merlins_inferno$offset(level, rider, eyes);
        }
        if (!detached || reverse || !(entity instanceof LocalPlayer player)) {
            merlins_inferno$cameraDrift = 0;
            merlins_inferno$cameraLift = 0;
            merlins_inferno$cameraTime = Double.NaN;
            merlins_inferno$cameraPlayer = null;
            return;
        }
        Camera camera = (Camera)(Object)this;
        double time = player.tickCount + (double)partialTick;
        if (merlins_inferno$cameraPlayer != player) {
            merlins_inferno$cameraPlayer = player;
            merlins_inferno$cameraDrift = 0;
            merlins_inferno$cameraLift = 0;
            merlins_inferno$cameraTime = time;
        }
        double elapsed = Mth.clamp(time - merlins_inferno$cameraTime, 0, 4);
        merlins_inferno$cameraTime = time;
        Vec3 left = new Vec3(camera.getLeftVector());
        double target = dev.zsskayr.merlins_inferno.client.WingsBank.banking(player)
                ? 2.3 * dev.zsskayr.merlins_inferno.client.WingsBank.cameraShare(player) * dev.zsskayr.merlins_inferno.client.WingsBank.DRIFT_SIGN * dev.zsskayr.merlins_inferno.client.WingsBank.fraction(player, partialTick) : 0;
        if (player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.HydeEntity hyde) {
            target = dev.zsskayr.merlins_inferno.client.HydeChaseCamera.drift(hyde, partialTick);
        }
        if (player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity krandal) {
            target = krandal.sway(partialTick);
        }
        if (player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern) {
            target = dev.zsskayr.merlins_inferno.client.wyvern.WyvernView.drift(wyvern, partialTick);
        }
        double liftTarget = dev.zsskayr.merlins_inferno.client.WingsBank.banking(player)
                ? 2.3 * dev.zsskayr.merlins_inferno.client.WingsBank.cameraShare(player) * dev.zsskayr.merlins_inferno.client.WingsBank.PITCH_CAMERA_SIGN * dev.zsskayr.merlins_inferno.client.WingsBank.pitchFraction(player, partialTick) : 0;
        if (player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity krandal) {
            liftTarget = krandal.heave(partialTick) + dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.VIEW_OVER
                    * krandal.getScale() * Math.abs(Math.sin(krandal.pitch(partialTick)));
        }
        if (player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern) liftTarget = dev.zsskayr.merlins_inferno.client.wyvern.WyvernView.lift(wyvern, partialTick);
        double ease = 1 - Math.exp(-elapsed / (dev.zsskayr.merlins_inferno.client.WingsBank.onHalo(player) ? 6.0 : 1.5)); // a light smoothing, about 1.5 ticks: responsive but no jitter
        merlins_inferno$cameraDrift = Mth.lerp(ease, merlins_inferno$cameraDrift, target);
        merlins_inferno$cameraLift = Mth.lerp(ease, merlins_inferno$cameraLift, liftTarget);
        if (Math.abs(merlins_inferno$cameraDrift) < 0.001 && Math.abs(merlins_inferno$cameraLift) < 0.001) return;

        merlins_inferno$offset(level, player, left.scale(merlins_inferno$cameraDrift)
                .add(new Vec3(camera.getUpVector()).scale(merlins_inferno$cameraLift)));
    }

    /** Moves the camera, stopping short of any block in the way. */
    @Unique private void merlins_inferno$offset(BlockGetter level, LocalPlayer player, Vec3 offset) {
        Vec3 origin = ((Camera)(Object)this).getPosition();
        Vec3 probe = origin.add(offset).add(offset.normalize().scale(0.12));
        var hit = level.clip(new ClipContext(origin, probe, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.MISS) {
            double clearance = Math.max(0, origin.distanceTo(hit.getLocation()) - 0.12);
            offset = offset.normalize().scale(Math.min(clearance, offset.length()));
        }
        setPosition(origin.add(offset));
    }

    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void merlins_inferno$clearLava(CallbackInfoReturnable<FogType> cir) {
        if (cir.getReturnValue() == FogType.LAVA && LavaSight.hellSightClearsLava()) {
            cir.setReturnValue(FogType.NONE);
        }
    }
}
