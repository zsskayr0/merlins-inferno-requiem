package dev.zsskayr.merlins_inferno.compat.jei;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.UpgradeRecipePage;
import dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeGoods;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The upgrades of the Artificer's Table. Each is a use of the piece and not a way to get one, so the result is only shown. */
public final class ArmorUpgradeJeiCategory implements IRecipeCategory<ArmorUpgradeRecipe> {
    public static final RecipeType<ArmorUpgradeRecipe> TYPE = RecipeType.create(Merlins_inferno.MODID, "armor_upgrade", ArmorUpgradeRecipe.class);
    private final IDrawable icon, background;

    public ArmorUpgradeJeiCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemStack(new ItemStack(ModBlocks.ARTIFICERS_TABLE.get()));
        background = helper.createBlankDrawable(UpgradeRecipePage.WIDTH, UpgradeRecipePage.HEIGHT);
    }

    @Override public RecipeType<ArmorUpgradeRecipe> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("block.merlins_inferno.artificers_table"); }
    @Override public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, ArmorUpgradeRecipe recipe, IFocusGroup focuses) {
        var piece = builder.addSlot(RecipeIngredientRole.INPUT, UpgradeRecipePage.PIECE, UpgradeRecipePage.Y).addItemStacks(UpgradeGoods.pieces());
        builder.addSlot(RecipeIngredientRole.INPUT, UpgradeRecipePage.MATERIAL, UpgradeRecipePage.Y).addItemStacks(List.of(recipe.material().getItems()));
        recipe.binding().ifPresent(binding -> builder.addSlot(RecipeIngredientRole.INPUT, UpgradeRecipePage.BINDING, UpgradeRecipePage.Y).addItemStacks(List.of(binding.getItems())));
        var upgraded = builder.addSlot(RecipeIngredientRole.RENDER_ONLY, UpgradeRecipePage.RESULT, UpgradeRecipePage.Y).addItemStacks(UpgradeRecipePage.upgraded(recipe));
        builder.createFocusLink(piece, upgraded);
    }

    @Override public void draw(ArmorUpgradeRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) { UpgradeRecipePage.draw(graphics, recipe); }
}
