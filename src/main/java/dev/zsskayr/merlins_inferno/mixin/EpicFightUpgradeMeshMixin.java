package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.zsskayr.merlins_inferno.client.UpgradePreview;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Epic Fight makes one mesh of each armour item and draws every piece of it with that. An upgraded piece has a model of its own, so its
 * mesh is kept under a name of its own; that of all other armour stays as it is.
 */
@Pseudo
@Mixin(targets = "yesman.epicfight.client.renderer.patched.layer.WearableItemLayer", remap = false)
public class EpicFightUpgradeMeshMixin {
    @ModifyExpressionValue(method = "getArmorModel", remap = false,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/core/DefaultedRegistry;getKey(Ljava/lang/Object;)Lnet/minecraft/resources/ResourceLocation;", ordinal = 0, remap = false))
    private ResourceLocation merlins_inferno$meshOfUpgrade(ResourceLocation item, @Local(argsOnly = true) ItemStack stack) {
        ArmorUpgrade upgrade = UpgradePreview.of(stack);
        return upgrade == null ? item : item.withSuffix("/" + upgrade.material().id());
    }
}
