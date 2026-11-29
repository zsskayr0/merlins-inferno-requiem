package dev.zsskayr.merlins_inferno.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import dev.zsskayr.merlins_inferno.client.BloodRain;

/** While the blood rain lasts, the vanilla rain is drawn with the red texture (snow is left alone). */
@Mixin(LevelRenderer.class)
public class BloodRainTextureMixin {
    private static final ResourceLocation VANILLA_RAIN = ResourceLocation.withDefaultNamespace("textures/environment/rain.png");

    @ModifyArg(method = "renderSnowAndRain", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"), index = 1)
    private ResourceLocation merlins_inferno$bloodRain(ResourceLocation texture) {
        return BloodRain.active() && VANILLA_RAIN.equals(texture) ? BloodRain.TEXTURE : texture;
    }
}
