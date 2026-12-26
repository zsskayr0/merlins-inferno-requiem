package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.Basalt.MUTED;

import dev.zsskayr.merlins_inferno.forge.HellForgeDisplayRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeType;

/** A Hell Forge smelting page: what goes in, how long it takes, what comes out, how often it leaves dross, and the heat it needs. */
public final class HellForgeRecipeText {
    public static final int WIDTH = ForgePanel.WIDTH, HEIGHT = 62;
    public static final int INPUT_X = 12, INPUT_Y = 11, OUTPUT_X = 80, DROSS_X = 132;

    private HellForgeRecipeText() {}

    public static int ticks(HellForgeDisplayRecipe recipe) {
        var value = recipe.holder().value();
        return value.getType() == RecipeType.BLASTING ? value.getCookingTime() : Math.max(1, value.getCookingTime() / 2);
    }

    public static void draw(GuiGraphics g, HellForgeDisplayRecipe recipe) {
        var material = recipe.material(Minecraft.getInstance().level);
        var a = ForgePanel.art(g);
        ForgePanel.slip(g, WIDTH, HEIGHT);
        ForgePanel.slot(g, INPUT_X, INPUT_Y);
        ForgePanel.slot(g, OUTPUT_X, INPUT_Y);
        ForgePanel.slot(g, DROSS_X, INPUT_Y);
        ForgePanel.arrow(g, 34, 74, 19, ticks(recipe));
        ForgePanel.time(a, ticks(recipe), 54, 8);
        a.right(Math.round(material.drossChance() * 100) + "%", 129, 16, 11, MUTED, false, 30);
        ForgePanel.heat(a, 35, material.min(), material.max(), material.minCoreTier() >= 2, null);
    }

    public static Component drossChance(HellForgeDisplayRecipe recipe) {
        return Component.translatable("gui.merlins_inferno.forge.dross_chance",
                Math.round(recipe.material(Minecraft.getInstance().level).drossChance() * 100));
    }
}
