package dev.zsskayr.merlins_inferno.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.zsskayr.merlins_inferno.client.UpgradeRecipePage;
import dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeGoods;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** An upgrade of the Artificer's Table in EMI. It is a use of the piece and not a way to get one, so it names no output. */
final class ArmorUpgradeEmiRecipe extends BasicEmiRecipe {
    private final ArmorUpgradeRecipe recipe;

    ArmorUpgradeEmiRecipe(RecipeHolder<ArmorUpgradeRecipe> holder) {
        super(MerlinsEmiPlugin.ARMOR_UPGRADE, holder.id(), UpgradeRecipePage.WIDTH, UpgradeRecipePage.HEIGHT);
        recipe = holder.value();
        inputs.add(each(UpgradeGoods.pieces()));
        inputs.add(EmiIngredient.of(recipe.material().ingredient(), recipe.material().count()));
        recipe.binding().ifPresent(binding -> inputs.add(EmiIngredient.of(binding.ingredient(), binding.count())));
    }
    private static EmiIngredient each(List<ItemStack> stacks) { return EmiIngredient.of(stacks.stream().map(EmiStack::of).toList()); }

    @Override public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, UpgradeRecipePage.WIDTH, UpgradeRecipePage.HEIGHT, (graphics, mouseX, mouseY, delta) -> UpgradeRecipePage.draw(graphics, recipe));
        int[] at = {UpgradeRecipePage.PIECE, UpgradeRecipePage.MATERIAL, UpgradeRecipePage.BINDING};
        for (int i = 0; i < inputs.size(); i++) widgets.addSlot(inputs.get(i), at[i] - 1, UpgradeRecipePage.Y - 1).drawBack(false);
        widgets.addSlot(each(UpgradeRecipePage.upgraded(recipe)), UpgradeRecipePage.RESULT - 1, UpgradeRecipePage.Y - 1).drawBack(false);
    }
}
