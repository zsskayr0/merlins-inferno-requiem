package dev.zsskayr.merlins_inferno.compat.emi;

import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;

import dev.zsskayr.merlins_inferno.client.MaterialsTableText;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;

/** One row of the Hellforge's materials table in EMI. */
final class HellForgeMaterialEmiRecipe extends BasicEmiRecipe {
    private final ForgeThermalData.MaterialEntry entry;

    HellForgeMaterialEmiRecipe(ForgeThermalData.MaterialEntry entry, int index) {
        super(MerlinsEmiPlugin.HELL_FORGE_MATERIALS, MerlinsEmiPlugin.id("/hell_forge_materials/" + index), MaterialsTableText.WIDTH, MaterialsTableText.HEIGHT);
        this.entry = entry;
        inputs.add(EmiIngredient.of(entry.items().stream().map(EmiStack::of).toList()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        widgets.addDrawable(0, 0, MaterialsTableText.WIDTH, MaterialsTableText.HEIGHT, (graphics, mouseX, mouseY, delta) -> MaterialsTableText.draw(graphics, entry));
        widgets.addSlot(inputs.getFirst(), MaterialsTableText.ITEM_X - 1, MaterialsTableText.ITEM_Y - 1).drawBack(false);
    }
}
