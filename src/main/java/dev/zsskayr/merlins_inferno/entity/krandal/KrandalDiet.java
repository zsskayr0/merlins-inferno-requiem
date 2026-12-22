package dev.zsskayr.merlins_inferno.entity.krandal;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeDiet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What a Krandal eats: the data map {@code merlins_inferno:krandal_food}, the same shape as the Hyde's (item to hunger
 * restored). Whatever is in it is also what a beaten one accepts from its challenger. Synced.
 */
public final class KrandalDiet {
    private KrandalDiet() {}

    public static final DataMapType<Item, HydeDiet.Food> FOOD = DataMapType.builder(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "krandal_food"), Registries.ITEM, HydeDiet.Food.CODEC)
            .synced(HydeDiet.Food.CODEC, false).build();

    public static void register(RegisterDataMapTypesEvent event) { event.register(FOOD); }

    /** Hunger a piece of this restores; 0 when it is not food to a Krandal. */
    public static int hunger(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        HydeDiet.Food food = stack.getItemHolder().getData(FOOD);
        return food == null ? 0 : food.hunger();
    }
}
