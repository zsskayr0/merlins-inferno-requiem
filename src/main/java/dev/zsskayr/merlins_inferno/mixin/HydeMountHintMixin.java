package dev.zsskayr.merlins_inferno.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.zsskayr.merlins_inferno.client.HydeControls;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public abstract class HydeMountHintMixin {
    @ModifyExpressionValue(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"))
    private MutableComponent merlins_inferno$holdToDismount(MutableComponent vanilla) {
        var player = Minecraft.getInstance().player;
        if (player == null || !(player.getVehicle() instanceof HydeEntity)) return vanilla;
        return Component.translatable("hud.merlins_inferno.hyde_dismount", HydeControls.DISMOUNT.getTranslatedKeyMessage());
    }
}
