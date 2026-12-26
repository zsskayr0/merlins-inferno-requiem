package dev.zsskayr.merlins_inferno.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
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

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.MagmaticMeltingText;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/** The Magmatic Core's melting, on the forge's own paper: the stone, what it becomes and the least heat for it. */
public final class MagmaticMeltingJeiCategory implements IRecipeCategory<ForgeThermalData.Melting> {
    public static final RecipeType<ForgeThermalData.Melting> TYPE = RecipeType.create(Merlins_inferno.MODID, "magmatic_melting", ForgeThermalData.Melting.class);
    private final IDrawable icon;
    private final IDrawable background;

    public MagmaticMeltingJeiCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemStack(new ItemStack(ModBlocks.MAGMATIC_CORE.get()));
        background = helper.createBlankDrawable(MagmaticMeltingText.WIDTH, MagmaticMeltingText.HEIGHT);
    }

    @Override public RecipeType<ForgeThermalData.Melting> getRecipeType() { return TYPE; }
    @Override public Component getTitle() { return Component.translatable("jei.merlins_inferno.magmatic_melting"); }
    @Override public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ForgeThermalData.Melting melting, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, MagmaticMeltingText.INPUT_X, MagmaticMeltingText.INPUT_Y)
                .addItemStacks(MagmaticMeltingText.inputs(melting));
        ItemStack binder = MagmaticMeltingText.binder(melting), crystal = MagmaticMeltingText.crystal(melting);
        if (!binder.isEmpty() && !crystal.isEmpty()) {
            builder.addSlot(RecipeIngredientRole.INPUT, MagmaticMeltingText.BINDER_X, MagmaticMeltingText.INPUT_Y).addItemStack(binder);
            builder.addSlot(RecipeIngredientRole.OUTPUT, MagmaticMeltingText.CRYSTAL_X, MagmaticMeltingText.INPUT_Y).addItemStack(crystal);
        }
        var fluid = MagmaticMeltingText.fluid(melting);
        if (fluid != null) builder.addSlot(RecipeIngredientRole.OUTPUT, MagmaticMeltingText.fluidX(melting), MagmaticMeltingText.INPUT_Y)
                .setFluidRenderer(melting.amount(), false, 16, 16)
                .addFluidStack(fluid, melting.amount());
    }

    @Override
    public void draw(ForgeThermalData.Melting melting, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        MagmaticMeltingText.draw(graphics, melting);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, ForgeThermalData.Melting melting, IRecipeSlotsView slots, double mouseX, double mouseY) {
        tooltip.addAll(MagmaticMeltingText.heatTooltip(melting, mouseX, mouseY));
        if (!melting.crystal().isEmpty() && (over(mouseX, mouseY, MagmaticMeltingText.BINDER_X, MagmaticMeltingText.INPUT_Y)
                || over(mouseX, mouseY, MagmaticMeltingText.CRYSTAL_X, MagmaticMeltingText.INPUT_Y))) tooltip.addAll(MagmaticMeltingText.routeTooltip());
    }

    private static boolean over(double mouseX, double mouseY, int x, int y) {
        return mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16;
    }
}
