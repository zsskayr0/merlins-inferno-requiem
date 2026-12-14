package dev.zsskayr.merlins_inferno.mixin;

import java.util.List;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.zsskayr.merlins_inferno.client.IrisLightAliases;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional Iris integration: Witchlight light sources borrow a vanilla green light's shader material ID. */
@Mixin(targets = "net.irisshaders.iris.shaderpack.IdMap", remap = false)
public class IrisLightAliasesMixin {
    @Shadow private Int2ObjectLinkedOpenHashMap<List<?>> blockPropertiesMap;

    @ModifyReturnValue(method = "parseItemIdMap", at = @At("RETURN"), require = 0)
    private static Object2IntMap<Object> merlins_inferno$aliasCarriedLights(Object2IntMap<Object> items) {
        return IrisLightAliases.withItemAliases(items);
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = false, require = 0)
    private void merlins_inferno$aliasWitchlightLights(CallbackInfo ci) {
        if (blockPropertiesMap != null) IrisLightAliases.add(blockPropertiesMap);
    }
}
