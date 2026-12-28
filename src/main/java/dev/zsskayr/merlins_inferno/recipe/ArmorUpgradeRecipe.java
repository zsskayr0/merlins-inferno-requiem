package dev.zsskayr.merlins_inferno.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.registry.ModRecipeSerializers;
import dev.zsskayr.merlins_inferno.registry.ModRecipeTypes;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeMaterial;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * What an upgrade costs at the Artificer's Table: so much of the {@code material}, whose colours it takes, and of the {@code binding}
 * that holds it, which may be left out. It makes no item of its own, so no crafting grid ever finds it.
 */
public record ArmorUpgradeRecipe(UpgradeMaterial upgrade, SizedIngredient material, Optional<SizedIngredient> binding) implements Recipe<RecipeInput> {
    @Override public boolean matches(RecipeInput input, Level level) { return false; }
    @Override public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public boolean isSpecial() { return true; }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipeSerializers.ARMOR_UPGRADE.get(); }
    @Override public RecipeType<?> getType() { return ModRecipeTypes.ARMOR_UPGRADE.get(); }

    public static final class Serializer implements RecipeSerializer<ArmorUpgradeRecipe> {
        public static final MapCodec<ArmorUpgradeRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                UpgradeMaterial.CODEC.fieldOf("upgrade").forGetter(ArmorUpgradeRecipe::upgrade),
                SizedIngredient.FLAT_CODEC.fieldOf("material").forGetter(ArmorUpgradeRecipe::material),
                SizedIngredient.FLAT_CODEC.optionalFieldOf("binding").forGetter(ArmorUpgradeRecipe::binding)).apply(i, ArmorUpgradeRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ArmorUpgradeRecipe> STREAM_CODEC = StreamCodec.composite(
                UpgradeMaterial.STREAM_CODEC, ArmorUpgradeRecipe::upgrade, SizedIngredient.STREAM_CODEC, ArmorUpgradeRecipe::material,
                ByteBufCodecs.optional(SizedIngredient.STREAM_CODEC), ArmorUpgradeRecipe::binding, ArmorUpgradeRecipe::new);

        @Override public MapCodec<ArmorUpgradeRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, ArmorUpgradeRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
