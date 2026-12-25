package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernUnseen;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Whoever rides an unseen wyvern is drawn once more for the pencil with nothing on, as a spectator is: armour made with
 * GeckoLib takes the game's own buffers over those it is given, and would be left standing there in full colour.
 */
@Mixin(LivingEntityRenderer.class)
public class UnseenRiderLayersMixin {
    @ModifyExpressionValue(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSpectator()Z"))
    private boolean merlins_inferno$bare(boolean spectator) { return spectator || WyvernUnseen.asking(); }
}
