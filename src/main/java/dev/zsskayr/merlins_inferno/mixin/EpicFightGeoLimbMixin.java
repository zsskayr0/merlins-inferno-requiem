package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;

/**
 * Epic Fight slices every GeckoLib arm and leg cube that sits over the limb into polygons, and it assumes the cube is axis aligned.
 * A tilted cube there (a flared skirt, an angled shoulder plate, tilted on its own or through its bone) is cut into jagged,
 * stretched flaps in Epic Fight's animated view. Tilted cubes are attached whole to a single joint instead, as Epic Fight already does
 * for cubes that sit away from the limb.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.compat.geckolib.client.GeoModelTransformer$LimbPartTransformer", remap = false)
public class EpicFightGeoLimbMixin {
    @ModifyExpressionValue(
            method = "bakeCube(Lcom/mojang/blaze3d/vertex/PoseStack;Lyesman/epicfight/api/client/model/MeshPartDefinition;Lsoftware/bernie/geckolib/cache/object/GeoCube;Ljava/util/List;Ljava/util/Map;Lyesman/epicfight/api/client/model/transformer/HumanoidModelTransformer$PartTransformer$IndexCounter;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;contains(Lnet/minecraft/world/phys/Vec3;)Z", remap = false),
            remap = false)
    private boolean merlins_inferno$attachTiltedWhole(boolean overTheLimb, @Local(argsOnly = true) PoseStack poseStack) {
        if (!overTheLimb) return false;
        Matrix4f m = poseStack.last().pose();
        float tilt = Math.abs(m.m01()) + Math.abs(m.m02()) + Math.abs(m.m10()) + Math.abs(m.m12()) + Math.abs(m.m20()) + Math.abs(m.m21());
        return tilt < 1.0e-3F;
    }
}
