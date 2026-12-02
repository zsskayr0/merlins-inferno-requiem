package dev.zsskayr.merlins_inferno.event;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.ExcaliburAwakening;

/** Static bookkeeping that would otherwise outlive the world it belongs to (server side). */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class StaticStateCleanup {
    private StaticStateCleanup() {
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ExcaliburAwakening.forgetAll();
    }
}
