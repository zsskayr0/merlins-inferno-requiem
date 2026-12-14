package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Cycle hue over the mod's neutral animated soul. No extra stacks, NBT or network updates. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class SoulOfServingTint {
    private static final int CYCLE_MS = 4800;
    private SoulOfServingTint() {}

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> layer == 0
                ? Mth.hsvToArgb((Util.getMillis() % CYCLE_MS) / (float) CYCLE_MS, .78F, 1F, 255)
                : -1, ModItems.SOUL_OF_SERVING.get());
    }
}
