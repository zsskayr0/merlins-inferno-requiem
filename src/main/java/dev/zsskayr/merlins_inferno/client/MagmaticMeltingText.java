package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import dev.zsskayr.merlins_inferno.client.paper.Basalt;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;

/** A page of magmatic melting: the stone, how long it takes, what it becomes and how much of it, and the least heat for it. */
public final class MagmaticMeltingText {
    public static final int WIDTH = ForgePanel.WIDTH, HEIGHT = 62;
    public static final int INPUT_X = 12, INPUT_Y = 11;
    /** The Binding Crystal spent and the crystal made, for a recipe that runs over a lesser fluid (Soul Lava). */
    public static final int BINDER_X = 94, CRYSTAL_X = 132;

    private MagmaticMeltingText() {
    }

    public static List<ItemStack> inputs(ForgeThermalData.Melting melting) {
        List<ItemStack> stacks = new ArrayList<>();
        for (String id : melting.items()) BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).ifPresent(item -> stacks.add(new ItemStack(item)));
        if (!melting.tag().isEmpty()) {
            BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, ResourceLocation.parse(melting.tag())))
                    .forEach(holder -> stacks.add(new ItemStack(holder.value())));
        }
        return stacks;
    }

    /** The Binding Crystal a recipe spends when it runs over its heat fluid, or empty for a plain melting. */
    public static ItemStack binder(ForgeThermalData.Melting melting) {
        return melting.crystal().isEmpty() ? ItemStack.EMPTY : new ItemStack(dev.zsskayr.merlins_inferno.registry.ModItems.BINDING_CRYSTAL.get());
    }

    /** The crystal that comes out over the heat fluid, or empty. */
    public static ItemStack crystal(ForgeThermalData.Melting melting) {
        if (melting.crystal().isEmpty()) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(melting.crystal())).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    public static List<Component> routeTooltip() {
        return List.of(Component.translatable("jei.merlins_inferno.magmatic_melting.heat_route"));
    }

    public static Fluid fluid(ForgeThermalData.Melting melting) {
        return BuiltInRegistries.FLUID.getOptional(ResourceLocation.parse(melting.fluid())).orElse(null);
    }

    /** Where the fluid lies: nearer when a crystal has to stand beside it. */
    public static int fluidX(ForgeThermalData.Melting melting) { return melting.crystal().isEmpty() ? 80 : 60; }

    public static void draw(GuiGraphics g, ForgeThermalData.Melting melting) {
        var a = ForgePanel.art(g);
        int x = fluidX(melting);
        boolean crystal = !melting.crystal().isEmpty(), blighted = melting.minCoreTier() >= 2;
        String amount = melting.amount() + " mB";
        ForgePanel.slip(g, WIDTH, HEIGHT);
        ForgePanel.slot(g, INPUT_X, INPUT_Y);
        ForgePanel.slot(g, x, INPUT_Y);
        ForgePanel.arrow(g, 34, x - 6, 19, melting.time());
        ForgePanel.time(a, melting.time(), (28 + x) / 2, 8);
        if (crystal) {
            ForgePanel.slot(g, BINDER_X, INPUT_Y);
            ForgePanel.slot(g, CRYSTAL_X, INPUT_Y);
            ForgePanel.arrow(g, 114, 129, 19, 0);
            a.centered(Component.translatable("jei.merlins_inferno.magmatic_melting.or").getString(), 85, 16, 11, Basalt.MUTED, true, 14);
        } else a.text(amount, x + 21, 16, 11, Basalt.LIGHT, false, 46);
        ForgePanel.heat(a, 35, melting.min(), 0, blighted, crystal ? amount : null);
    }

    /** With the crystal beside it there is no room to write which core it takes. */
    public static List<Component> heatTooltip(ForgeThermalData.Melting melting, double x, double y) {
        return !melting.crystal().isEmpty() && melting.minCoreTier() >= 2 && x >= 8 && x < WIDTH - 8 && y >= 32 && y < HEIGHT - 4 ? List.of(ForgePanel.blightedCore()) : List.of();
    }
}
