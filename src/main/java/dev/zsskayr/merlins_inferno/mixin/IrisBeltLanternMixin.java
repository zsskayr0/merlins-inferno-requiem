package dev.zsskayr.merlins_inferno.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Unique;

import dev.zsskayr.merlins_inferno.event.WitchlightCarryHandler;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * Supplies the belt in one Iris uniform channel, preferring a free hand and otherwise using the offhand channel.
 */
@Mixin(targets = "net.irisshaders.iris.uniforms.IdMapUniforms$HeldItemSupplier", remap = false)
public class IrisBeltLanternMixin {
    @Unique private ItemStack merlins_inferno$shaderLantern;

    @WrapOperation(method = {"update", "applyOldHandLighting"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"),
            require = 0)
    private ItemStack merlins_inferno$beltLantern(LocalPlayer player, InteractionHand hand, Operation<ItemStack> original) {
        ItemStack held = original.call(player, hand);
        int light = player.getData(ModAttachments.WITCHLIGHT_HAND_LIGHT);
        // Photon uses the material ID even at zero emission. Hide an extinguished flame from both uniforms.
        if (light == 0 && (held.is(WitchlightCollection.WITCHLIGHT_LANTERN_ITEM.get())
                || held.is(WitchlightCollection.WITCHLIGHT_TORCH_ITEM.get()))) return ItemStack.EMPTY;
        if (light == WitchlightCarryHandler.BELT_LANTERN_LIGHT) {
            InteractionHand channel = player.getMainHandItem().isEmpty() && !player.getOffhandItem().isEmpty()
                    ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            if (hand != channel) return held;
            if (merlins_inferno$shaderLantern == null)
                merlins_inferno$shaderLantern = WitchlightCollection.WITCHLIGHT_LANTERN_ITEM.get().getDefaultInstance();
            return merlins_inferno$shaderLantern;
        }
        return held;
    }
}
