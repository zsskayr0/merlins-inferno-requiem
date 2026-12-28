package dev.zsskayr.merlins_inferno.mixin;

import dev.zsskayr.merlins_inferno.recipe.KeptColours;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Two worn items made into one give a new one, bare of what they carried; the colours it keeps. */
@Mixin(RepairItemRecipe.class)
public abstract class RepairItemRecipeMixin {
    @Inject(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;", at = @At("RETURN"))
    private void merlins_inferno$keepColours(CraftingInput input, HolderLookup.Provider registries, CallbackInfoReturnable<ItemStack> made) {
        KeptColours.join(made.getReturnValue(), input.items());
    }
}
