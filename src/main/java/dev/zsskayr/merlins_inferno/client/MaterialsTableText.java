package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.Basalt.*;

import dev.zsskayr.merlins_inferno.forge.ForgeClientConfig;
import dev.zsskayr.merlins_inferno.forge.ForgeThermalData;
import net.minecraft.client.gui.GuiGraphics;

/** A row of the table of materials: what it is, and the heat it is worked in. */
public final class MaterialsTableText {
    public static final int WIDTH = ForgePanel.WIDTH, HEIGHT = 34;
    public static final int ITEM_X = 9, ITEM_Y = 9;

    private MaterialsTableText() {}

    public static void draw(GuiGraphics g, ForgeThermalData.MaterialEntry entry) {
        var material = entry.material();
        var a = ForgePanel.art(g);
        ForgePanel.slip(g, WIDTH, HEIGHT);
        ForgePanel.slot(g, ITEM_X, ITEM_Y);
        a.text(entry.items().getFirst().getHoverName().getString(), 32, 7, 11, LIGHT, false, 118);
        a.text(ForgeClientConfig.range(material.min(), material.max()), 32, 19, 11, MUTED, false, 63);
        ForgePanel.heat(g, 98, 150, 19, material.min(), material.max());
    }
}
