package dev.zsskayr.merlins_inferno.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;

/** Drives the Gracious Halo: its flight, what flying costs and what El'ysium gives back (see {@link GraciousHaloItem#tick}). */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class GraciousHaloHandler {
    private GraciousHaloHandler() {}

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            GraciousHaloItem.tick(player);
        }
    }
}
