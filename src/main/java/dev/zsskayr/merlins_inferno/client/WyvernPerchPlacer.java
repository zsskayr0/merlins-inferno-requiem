package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Keeps the young that sit on shoulders where those shoulders are drawn. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernPerchPlacer {
    private WyvernPerchPlacer() {}

    @SubscribeEvent static void after(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().isPaused()) return;
        for (var one : level.entitiesForRendering()) if (one instanceof WyvernEntity wyvern) wyvern.clientPerch();
    }
}
