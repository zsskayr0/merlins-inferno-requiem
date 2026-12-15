package dev.zsskayr.merlins_inferno.entity.hyde;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What a Hyde eats and how much hunger each piece gives back: the data map {@code merlins_inferno:hyde_food}
 * ({@code data/<ns>/data_maps/item/hyde_food.json}), so other mods and later content add food by data. Anything not in
 * it is not food to a Hyde, whatever its food component says. Synced, so the client agrees on what can be fed.
 */
public final class HydeDiet {
    private HydeDiet() {}

    public record Food(int hunger) {
        public static final Codec<Food> CODEC = RecordCodecBuilder.create(i -> i.group(
                ExtraCodecs.intRange(1, (int) HydeVitals.MAX_HUNGER).fieldOf("hunger").forGetter(Food::hunger)
        ).apply(i, Food::new));
    }

    public static final DataMapType<Item, Food> FOOD = DataMapType.builder(
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_food"), Registries.ITEM, Food.CODEC)
            .synced(Food.CODEC, false).build();

    public static void register(RegisterDataMapTypesEvent event) { event.register(FOOD); }

    /** Hunger a piece of this restores; 0 when it is not food to a Hyde. */
    public static int hunger(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        Food food = stack.getItemHolder().getData(FOOD);
        return food == null ? 0 : food.hunger();
    }
}
