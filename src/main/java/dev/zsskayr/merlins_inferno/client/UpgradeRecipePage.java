package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.recipe.ArmorUpgradeRecipe;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeGoods;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** An upgrade of the Artificer's Table for JEI and EMI: a slip of its screen's paper with the animal's emblem. The viewers draw the items. */
public final class UpgradeRecipePage {
    public static final int WIDTH = 160, HEIGHT = 58;
    /** Where the items lie: the piece, the material, what binds it, and the piece once upgraded. */
    public static final int Y = 32, PIECE = 12, MATERIAL = 47, BINDING = 82, RESULT = 131;
    private static final int RIM = 0xffb4a794, WELL = 0xffdccba8, LINE = 0xff8f7a64;

    private UpgradeRecipePage() {}

    /** The same pieces with the upgrade on, one for one. */
    public static List<ItemStack> upgraded(ArmorUpgradeRecipe recipe) {
        List<ItemStack> pieces = UpgradeGoods.pieces();
        pieces.forEach(piece -> piece.set(ModDataComponents.ARMOR_UPGRADE.get(), new ArmorUpgrade(recipe.upgrade(), List.of())));
        return pieces;
    }

    public static void draw(GuiGraphics g, ArmorUpgradeRecipe recipe) {
        g.fill(1, 0, WIDTH - 1, HEIGHT, LINE);
        g.fill(0, 1, WIDTH, HEIGHT - 1, LINE);
        g.fill(1, 1, WIDTH - 1, HEIGHT - 1, Paper.SHEET);
        var a = ForgePanel.art(g);
        a.icon(LineageSheet.symbol(recipe.upgrade().id()), 19, 14, 16, INK);
        a.text(recipe.upgrade().title().getString(), 32, 8, 13, INK, false, WIDTH - 42);
        g.fill(10, 24, WIDTH - 10, 25, LINE);
        well(g, PIECE);
        plus(g, (PIECE + 16 + MATERIAL) / 2);
        well(g, MATERIAL);
        if (recipe.binding().isPresent()) {
            plus(g, (MATERIAL + 16 + BINDING) / 2);
            well(g, BINDING);
        }
        int x = 109, y = Y + 8;
        g.fill(x, y, x + 8, y + 1, INK);
        for (int i = 0; i < 4; i++) g.fill(x + 7 + i, y - 3 + i, x + 8 + i, y + 4 - i, INK);
        well(g, RESULT);
    }
    private static void well(GuiGraphics g, int x) {
        g.fill(x - 2, Y - 2, x + 18, Y + 18, RIM);
        g.fill(x - 1, Y - 1, x + 17, Y + 17, WELL);
    }
    private static void plus(GuiGraphics g, int x) {
        g.fill(x - 3, Y + 8, x + 4, Y + 9, MUTED);
        g.fill(x, Y + 5, x + 1, Y + 12, MUTED);
    }
}
