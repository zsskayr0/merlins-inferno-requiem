package dev.zsskayr.merlins_inferno.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;

import dev.zsskayr.merlins_inferno.client.HellForgeRecipeText;
import dev.zsskayr.merlins_inferno.forge.HellForgeDisplayRecipe;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/** A Hellforge smelting page in EMI. */
final class HellForgeEmiRecipe extends BasicEmiRecipe {
    private final HellForgeDisplayRecipe recipe;

    HellForgeEmiRecipe(RecipeHolder<AbstractCookingRecipe> holder) {
        super(MerlinsEmiPlugin.HELL_FORGE, MerlinsEmiPlugin.id("/hell_forge/" + holder.id().getNamespace() + "/" + holder.id().getPath()),
                HellForgeRecipeText.WIDTH, HellForgeRecipeText.HEIGHT);
        recipe = new HellForgeDisplayRecipe(holder);
        inputs.add(EmiIngredient.of(holder.value().getIngredients().getFirst()));
        outputs.add(EmiStack.of(holder.value().getResultItem(Minecraft.getInstance().level.registryAccess())));
        outputs.add(EmiStack.of(ModItems.DUSK_DROSS.get()).setChance((float) recipe.material(Minecraft.getInstance().level).drossChance()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, HellForgeRecipeText.WIDTH, HellForgeRecipeText.HEIGHT, (graphics, mouseX, mouseY, delta) -> HellForgeRecipeText.draw(graphics, recipe));
        widgets.addSlot(inputs.getFirst(), HellForgeRecipeText.INPUT_X - 1, HellForgeRecipeText.INPUT_Y - 1).drawBack(false);
        widgets.addSlot(outputs.getFirst(), HellForgeRecipeText.OUTPUT_X - 1, HellForgeRecipeText.INPUT_Y - 1).drawBack(false).recipeContext(this);
        widgets.addSlot(outputs.get(1), HellForgeRecipeText.DROSS_X - 1, HellForgeRecipeText.INPUT_Y - 1).drawBack(false).recipeContext(this);
    }
}
