package dev.zsskayr.merlins_inferno.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/** Static client bookkeeping dropped when the player leaves a world. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class ClientStateCleanup {
    private ClientStateCleanup() {
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        GraciousHaloLayer.forgetAll();
        RootsRenderer.forget();
        HydeCharge.forgetAll();
        HydeStride.forgetAll();
        HydeTrail.forget();
        HydeVoice.forgetAll();
        KrandalVoice.forgetAll();
        CourserHeard.forgetAll();
        KrandalWake.forgetAll();
        HydeSigns.forgetAll();
        MountActing.forgetAll();
        dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip.forget();
        dev.zsskayr.merlins_inferno.entity.wyvern.IceSolid.forget();
    }
}
