package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Vanilla leaf textures with the fixed tints of autumn, also outside Evergarden. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class AmberLeavesTint {
    private static final int COLOR = 0xD9912B, SCARLET = 0xEB4722, RUSSET = 0xAC4320;

    private AmberLeavesTint() {}

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> tintIndex == 0 ? COLOR : -1,
                ModBlocks.AMBER_LEAVES.get());
        event.register((state, level, pos, tintIndex) -> tintIndex == 0 ? SCARLET : -1, ModBlocks.SCARLET_LEAVES.get());
        event.register((state, level, pos, tintIndex) -> tintIndex == 0 ? RUSSET : -1, ModBlocks.RUSSET_LEAVES.get());
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> tintIndex == 0 ? COLOR : -1,
                ModItems.AMBER_LEAVES_ITEM.get());
        event.register((stack, tintIndex) -> tintIndex == 0 ? SCARLET : -1, ModItems.SCARLET_LEAVES_ITEM.get());
        event.register((stack, tintIndex) -> tintIndex == 0 ? RUSSET : -1, ModItems.RUSSET_LEAVES_ITEM.get());
    }
}
