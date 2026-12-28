package dev.zsskayr.merlins_inferno.recipe;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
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

/** A shaped recipe, written as any other, whose result takes the colours most of its Krandal Scutes have. */
public class ScuteRecipe extends ShapedRecipe {
    private ScuteRecipe(ShapedRecipe plain) {
        super(plain.getGroup(), plain.category(), plain.pattern, plain.getResultItem(RegistryAccess.EMPTY), plain.showNotification());
    }

    @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack made = super.assemble(input, registries);
        List<ScuteColours> scutes = new ArrayList<>();
        for (ItemStack stack : input.items()) if (stack.is(ModItems.KRANDAL_SCUTE.get())) scutes.add(stack.get(ModDataComponents.SCUTE_COLOURS.get()));
        made.set(ModDataComponents.SCUTE_COLOURS.get(), ScuteColours.most(scutes));
        return made;
    }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipeSerializers.SCUTE_SHAPED.get(); }

    public static final class Serializer implements RecipeSerializer<ScuteRecipe> {
        private static final MapCodec<ScuteRecipe> CODEC = ShapedRecipe.Serializer.CODEC.xmap(ScuteRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, ScuteRecipe> STREAM_CODEC = ShapedRecipe.Serializer.STREAM_CODEC.map(ScuteRecipe::new, recipe -> recipe);

        @Override public MapCodec<ScuteRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ScuteRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
