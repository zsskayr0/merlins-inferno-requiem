package dev.zsskayr.merlins_inferno.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

import dev.zsskayr.merlins_inferno.client.MagmaticMeltingText;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;

/** One Magmatic melting page in EMI. */
final class MagmaticMeltingEmiRecipe extends BasicEmiRecipe {
    private final ForgeThermalData.Melting melting;

    MagmaticMeltingEmiRecipe(ForgeThermalData.Melting melting, int index) {
        super(MerlinsEmiPlugin.MAGMATIC_MELTING, MerlinsEmiPlugin.id("/magmatic_melting/" + index), MagmaticMeltingText.WIDTH, MagmaticMeltingText.HEIGHT);
        this.melting = melting;
        inputs.add(EmiIngredient.of(MagmaticMeltingText.inputs(melting).stream().map(EmiStack::of).toList()));
        var fluid = MagmaticMeltingText.fluid(melting);
        if (fluid != null) outputs.add(EmiStack.of(fluid, melting.amount()));
        var binder = MagmaticMeltingText.binder(melting);
        var crystal = MagmaticMeltingText.crystal(melting);
        if (!binder.isEmpty() && !crystal.isEmpty()) {
            inputs.add(EmiStack.of(binder));
            outputs.add(EmiStack.of(crystal));
        }
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, MagmaticMeltingText.WIDTH, MagmaticMeltingText.HEIGHT, (graphics, mouseX, mouseY, delta) -> MagmaticMeltingText.draw(graphics, melting));
        int y = MagmaticMeltingText.INPUT_Y - 1;
        widgets.addSlot(inputs.getFirst(), MagmaticMeltingText.INPUT_X - 1, y).drawBack(false);
        if (!outputs.isEmpty()) widgets.addTank(outputs.getFirst(), MagmaticMeltingText.fluidX(melting) - 1, y, 18, 18, melting.amount()).drawBack(false).recipeContext(this);
        if (inputs.size() > 1 && outputs.size() > 1) {
            widgets.addSlot(inputs.get(1), MagmaticMeltingText.BINDER_X - 1, y).drawBack(false);
            widgets.addSlot(outputs.get(1), MagmaticMeltingText.CRYSTAL_X - 1, y).drawBack(false).recipeContext(this);
            widgets.addTooltipText(MagmaticMeltingText.routeTooltip(), MagmaticMeltingText.BINDER_X - 1, y, 18, 18);
            widgets.addTooltipText(MagmaticMeltingText.routeTooltip(), MagmaticMeltingText.CRYSTAL_X - 1, y, 18, 18);
        }
        widgets.addTooltip((mouseX, mouseY) -> MagmaticMeltingText.heatTooltip(melting, mouseX, mouseY).stream()
                .map(c -> ClientTooltipComponent.create(c.getVisualOrderText())).toList(), 0, 0, MagmaticMeltingText.WIDTH, MagmaticMeltingText.HEIGHT);
    }
}
