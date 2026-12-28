package dev.zsskayr.merlins_inferno.recipe;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModRecipeSerializers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** A shaped recipe, written as any other, whose result takes the colours most of its tufts of Hyde Fur have. */
public class FurRecipe extends ShapedRecipe {
    private FurRecipe(ShapedRecipe plain) {
        super(plain.getGroup(), plain.category(), plain.pattern, plain.getResultItem(RegistryAccess.EMPTY), plain.showNotification());
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack made = super.assemble(input, registries);
        List<FurColours> tufts = new ArrayList<>();
        for (ItemStack stack : input.items()) if (stack.is(ModItems.HYDE_FUR.get())) tufts.add(stack.get(ModDataComponents.FUR_COLOURS.get()));
        made.set(ModDataComponents.FUR_COLOURS.get(), FurColours.most(tufts));
        return made;
    }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipeSerializers.FUR_SHAPED.get(); }

    public static final class Serializer implements RecipeSerializer<FurRecipe> {
        private static final MapCodec<FurRecipe> CODEC = ShapedRecipe.Serializer.CODEC.xmap(FurRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, FurRecipe> STREAM_CODEC = ShapedRecipe.Serializer.STREAM_CODEC.map(FurRecipe::new, recipe -> recipe);

        @Override public MapCodec<FurRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, FurRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
