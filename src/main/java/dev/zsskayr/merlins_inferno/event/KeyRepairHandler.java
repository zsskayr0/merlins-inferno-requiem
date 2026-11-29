package dev.zsskayr.merlins_inferno.event;

import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * The dimension keys are never mended. Their {@code setNoRepair()} already stops the crafting grid and the grindstone; the anvil
 * ignores that flag, so any anvil use with a key in the left slot (combining, books) is refused here.
 */
public class KeyRepairHandler {
    @SubscribeEvent
    public void onAnvilUpdate(AnvilUpdateEvent event) {
        if (isKey(event.getLeft()) && !event.getRight().isEmpty()) event.setCanceled(true);
        // Wings take their repair material, never a second pair.
        if (event.getLeft().getItem() instanceof dev.zsskayr.merlins_inferno.item.WingsItem && event.getRight().getItem() instanceof dev.zsskayr.merlins_inferno.item.WingsItem) event.setCanceled(true);
    }

    public static boolean isKey(ItemStack stack) {
        return stack.is(ModItems.OBLIVION_KEY.get()) || stack.is(ModItems.ELYSIUM_KEY.get()) || stack.is(ModItems.EVERGARDEN_KEY.get());
    }
}
