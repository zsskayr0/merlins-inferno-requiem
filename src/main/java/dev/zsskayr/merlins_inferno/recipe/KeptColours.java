package dev.zsskayr.merlins_inferno.recipe;

import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;

/** Two worn items made into one on a crafting table: the new one keeps the colours, of a Krandal or of a wyvern, and the upgrade of the less worn. */
public final class KeptColours {
    private KeptColours() {}

    public static void join(ItemStack made, Iterable<ItemStack> worn) {
        if (made.isEmpty()) return;
        ItemStack from = leastWorn(worn);
        keep(made, from, ModDataComponents.SCUTE_COLOURS.get());
        keep(made, from, ModDataComponents.SCALE_COLOURS.get());
        keep(made, from, ModDataComponents.ARMOR_UPGRADE.get());
    }
    private static <T> void keep(ItemStack made, ItemStack from, DataComponentType<T> colours) {
        if (from.has(colours)) made.set(colours, from.get(colours));
    }
    /** Of as much wear, the first. */
    static ItemStack leastWorn(Iterable<ItemStack> stacks) {
        ItemStack least = ItemStack.EMPTY;
        for (ItemStack stack : stacks)
            if (!stack.isEmpty() && (least.isEmpty() || stack.getDamageValue() < least.getDamageValue())) least = stack;
        return least;
    }
}
