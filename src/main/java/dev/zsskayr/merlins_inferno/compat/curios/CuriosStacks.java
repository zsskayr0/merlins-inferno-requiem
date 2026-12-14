package dev.zsskayr.merlins_inferno.compat.curios;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/** What an entity wears in its Curios slots, read straight from the API. Only loaded when Curios is (see OptionalCurios). */
public final class CuriosStacks {
    private CuriosStacks() {
    }

    public static boolean isEquipped(LivingEntity entity, Item item) {
        ICuriosItemHandler inventory = CuriosApi.getCuriosInventory(entity).orElse(null);
        return inventory != null && inventory.isEquipped(item);
    }

    /** Every equipped curio. */
    public static List<ItemStack> equipped(LivingEntity entity) {
        ICuriosItemHandler inventory = CuriosApi.getCuriosInventory(entity).orElse(null);
        if (inventory == null) {
            return List.of();
        }
        IItemHandler handler = inventory.getEquippedCurios();
        List<ItemStack> result = new ArrayList<>(handler.getSlots());
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (!stack.isEmpty()) {
                result.add(stack);
            }
        }
        return result;
    }

    /** The equipped curios whose visibility (eye) toggle is on. */
    public static List<ItemStack> visible(LivingEntity entity) {
        ICuriosItemHandler inventory = CuriosApi.getCuriosInventory(entity).orElse(null);
        if (inventory == null) {
            return List.of();
        }
        List<ItemStack> result = new ArrayList<>();
        for (ICurioStacksHandler stacks : inventory.getCurios().values()) {
            IItemHandler handler = stacks.getStacks();
            List<Boolean> renders = stacks.getRenders();
            for (int i = 0; i < handler.getSlots(); i++) {
                if (i < renders.size() && Boolean.FALSE.equals(renders.get(i))) {
                    continue;
                }
                ItemStack stack = handler.getStackInSlot(i);
                if (!stack.isEmpty()) {
                    result.add(stack);
                }
            }
        }
        return result;
    }
}
