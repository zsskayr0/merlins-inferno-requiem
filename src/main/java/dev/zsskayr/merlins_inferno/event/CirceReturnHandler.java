package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.circe.CirceReturns;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Looks every two seconds whether Circe is due home. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CirceReturnHandler {
    private CirceReturnHandler() {}

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 40 == 0) CirceReturns.get(level).tick(level);
    }
}
