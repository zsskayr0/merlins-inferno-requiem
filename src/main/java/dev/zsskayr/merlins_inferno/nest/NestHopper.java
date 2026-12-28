package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

/** What a hopper sees of a Nest block: a mouth for what it still wants, and nothing to take out. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
record NestHopper(NestBlockEntity nest) implements IItemHandler {
    @SubscribeEvent static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, NestContent.NEST_ENTITY.get(), (nest, side) -> new NestHopper(nest));
    }
    @Override public int getSlots() { return 1; }
    @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
    @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        int n = nest.kind() == null ? 0 : simulate ? nest.takes(stack, null) : nest.give(stack, null);
        return n <= 0 ? stack : stack.copyWithCount(stack.getCount() - n);
    }
    @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
    @Override public int getSlotLimit(int slot) { return 64; }
    @Override public boolean isItemValid(int slot, ItemStack stack) { return nest.kind() != null && nest.takes(stack, null) > 0; }
}
