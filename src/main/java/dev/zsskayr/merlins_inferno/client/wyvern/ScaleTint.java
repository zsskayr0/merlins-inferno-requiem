package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.item.wyvern.CharmItem;
import dev.zsskayr.merlins_inferno.item.wyvern.EmberFlaskItem;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Paints each wyvern scale, and what is made of it, in the colours of the one that shed it. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class ScaleTint {
    private ScaleTint() {}

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        paint(event, WyvernSpecies.SOLSTICE, ModItems.SOLSTICE_SCALE);
        paint(event, WyvernSpecies.TEMPEST, ModItems.TEMPEST_SCALE);
        paint(event, WyvernSpecies.VERDANT, ModItems.VERDANT_SCALE);
        paint(event, WyvernSpecies.BOREAL, ModItems.BOREAL_SCALE);
        // its glass takes the colour of its heat, once tempered
        event.register((stack, patch) -> ScaleItemPaint.of(WyvernSpecies.SOLSTICE, stack.get(ModDataComponents.SCALE_COLOURS.get()),
                patch < 0 || !CharmItem.tempered(stack) ? patch : patch + ScaleItemPaint.heat(EmberFlaskItem.stage(stack))), ModItems.EMBER_FLASK);
        made(event, WyvernSpecies.TEMPEST, ModItems.GALE_FAN);
        made(event, WyvernSpecies.VERDANT, ModItems.MOSS_MANTLE);
        made(event, WyvernSpecies.BOREAL, ModItems.FROST_LANTERN);
    }
    private static void paint(RegisterColorHandlersEvent.Item event, WyvernSpecies species, ItemLike scale) {
        event.register((stack, patch) -> ScalePaint.of(species, stack.get(ModDataComponents.SCALE_COLOURS.get()), patch), scale);
    }
    private static void made(RegisterColorHandlersEvent.Item event, WyvernSpecies species, ItemLike item) {
        event.register((stack, patch) -> ScaleItemPaint.of(species, stack.get(ModDataComponents.SCALE_COLOURS.get()), patch), item);
    }
}
