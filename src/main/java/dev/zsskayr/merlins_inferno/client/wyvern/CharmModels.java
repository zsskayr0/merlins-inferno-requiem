package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.wyvern.CharmItem;
import dev.zsskayr.merlins_inferno.item.wyvern.CharmState;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Which picture a thing made of a wyvern shows: unlit, or how much it holds, in quarters. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CharmModels {
    private CharmModels() {}

    @SubscribeEvent static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (Item item : new Item[]{ModItems.EMBER_FLASK.get(), ModItems.GALE_FAN.get(), ModItems.FROST_LANTERN.get(), ModItems.MOSS_MANTLE.get(), ModItems.VERDANT_VINE.get()}) {
                ItemProperties.register(item, id("unlit"), (stack, level, holder, seed) -> CharmItem.tempered(stack) ? 0 : 1);
                // nothing at all is the empty picture; anything, a quarter at least
                ItemProperties.register(item, id("level"), (stack, level, holder, seed) -> (float) Math.ceil(CharmItem.state(stack).fill() / CharmState.MOST * 4) / 4);
            }
        });
    }
    private static ResourceLocation id(String name) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, name); }
}
