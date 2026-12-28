package dev.zsskayr.merlins_inferno.recipe;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModRecipeSerializers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Recipes written as any other, whose result takes the colours most of its wyvern scales have. */
public final class ScaleRecipe {
    private static final TagKey<Item> SCALES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_scales"));
    private ScaleRecipe() {}

    private static ItemStack coloured(ItemStack made, CraftingInput input) {
        List<ScaleColours> scales = new ArrayList<>();
        for (ItemStack stack : input.items()) if (stack.is(SCALES)) scales.add(stack.get(ModDataComponents.SCALE_COLOURS.get()));
        made.set(ModDataComponents.SCALE_COLOURS.get(), ScaleColours.most(scales));
        return made;
    }

    public static final class Shaped extends ShapedRecipe {
        private Shaped(ShapedRecipe plain) {
            super(plain.getGroup(), plain.category(), plain.pattern, plain.getResultItem(RegistryAccess.EMPTY), plain.showNotification());
        }
        @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) { return coloured(super.assemble(input, registries), input); }
        @Override public RecipeSerializer<?> getSerializer() { return ModRecipeSerializers.SCALE_SHAPED.get(); }
    }
    public static final class Shapeless extends ShapelessRecipe {
        private Shapeless(ShapelessRecipe plain) {
            super(plain.getGroup(), plain.category(), plain.getResultItem(RegistryAccess.EMPTY), plain.getIngredients());
        }
        @Override public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) { return coloured(super.assemble(input, registries), input); }
        @Override public RecipeSerializer<?> getSerializer() { return ModRecipeSerializers.SCALE_SHAPELESS.get(); }
    }

    public static final class ShapedSerializer implements RecipeSerializer<Shaped> {
        private static final MapCodec<Shaped> CODEC = ShapedRecipe.Serializer.CODEC.xmap(Shaped::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, Shaped> STREAM_CODEC = ShapedRecipe.Serializer.STREAM_CODEC.map(Shaped::new, recipe -> recipe);

        @Override public MapCodec<Shaped> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, Shaped> streamCodec() { return STREAM_CODEC; }
    }
    public static final class ShapelessSerializer implements RecipeSerializer<Shapeless> {
        private static final MapCodec<Shapeless> CODEC = RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(Shapeless::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, Shapeless> STREAM_CODEC = RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(Shapeless::new, recipe -> recipe);

        @Override public MapCodec<Shapeless> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, Shapeless> streamCodec() { return STREAM_CODEC; }
    }
}
