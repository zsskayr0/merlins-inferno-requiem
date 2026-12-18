package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Leaves Epic Fight's floating health bars and target marks out of the picture while a creature is inspected. */
@Pseudo
@Mixin(targets = {"yesman.epicfight.client.gui.HealthBar", "yesman.epicfight.client.gui.TargetIndicator"}, remap = false)
public class EpicFightInspectionMixin {
    @ModifyReturnValue(method = "shouldDraw", at = @At("RETURN"))
    private boolean merlins_inferno$hideWhileInspecting(boolean draw) {
        return draw && !InspectionCamera.active();
    }
}
