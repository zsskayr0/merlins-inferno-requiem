package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Epic Fight slices every GeckoLib chest cube that sits in the middle of the torso into polygons weighted between its chest and torso
 * joints. In the gliding idle pose those two joints turn differently and the sliced polygons stretch and drop out (stripes and a hole
 * across the chestplate). The cube is attached whole to a single joint instead, like the rest of the armour parts.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.compat.geckolib.client.GeoModelTransformer$ChestPartTransformer", remap = false)
public class EpicFightGeoChestMixin {
    @ModifyExpressionValue(
            method = "bakeCube(Lcom/mojang/blaze3d/vertex/PoseStack;Lyesman/epicfight/api/client/model/MeshPartDefinition;Lsoftware/bernie/geckolib/cache/object/GeoCube;Ljava/util/List;Ljava/util/Map;Lyesman/epicfight/api/client/model/transformer/HumanoidModelTransformer$PartTransformer$IndexCounter;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/AABB;contains(Lnet/minecraft/world/phys/Vec3;)Z", remap = false),
            remap = false)
    private boolean merlins_inferno$attachWhole(boolean insideTorsoArea) {
        return false;
    }
}
