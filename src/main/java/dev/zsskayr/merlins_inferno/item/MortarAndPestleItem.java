package dev.zsskayr.merlins_inferno.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A reusable crafting tool: it stays in the grid after a craft and loses one point of durability each time, breaking on the last.
 * Works one craft at a time like a bucket, so shift-click and automation get the same result with no way to duplicate.
 */
public class MortarAndPestleItem extends Item {
    public MortarAndPestleItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean hasCraftingRemainingItem(ItemStack stack) {
        return true;
    }

    @Override
    public ItemStack getCraftingRemainingItem(ItemStack stack) {
        int damage = stack.getDamageValue() + 1;
        if (damage >= stack.getMaxDamage()) {
            return ItemStack.EMPTY;
        }
        ItemStack worn = stack.copyWithCount(1);
        worn.setDamageValue(damage);
        return worn;
    }
}
