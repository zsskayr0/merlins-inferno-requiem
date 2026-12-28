package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.client.wyvern.HydeTrip;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells a server that hangs from a Hyde that is held by something on its way. */
@Mixin(ClientPacketListener.class)
public class ServerTimeMixin {
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void merlins_inferno$heard(ClientboundSetTimePacket packet, CallbackInfo ci) {
        HydeTrip.heard();
    }
}
