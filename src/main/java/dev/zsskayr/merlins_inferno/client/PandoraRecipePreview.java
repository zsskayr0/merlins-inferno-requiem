package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.menu.PandoraDisplayRecipes;
import dev.zsskayr.merlins_inferno.menu.PandoraLayout;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules;
import dev.zsskayr.merlins_inferno.menu.PandoraRecipeRules.Recipe;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** A rite of Pandora's Box for JEI and EMI: the circle of its own screen in small, and what comes of it. The viewers draw the items. */
public final class PandoraRecipePreview {
    public static final int WIDTH = PandoraLayout.WIDTH, HEIGHT = PandoraLayout.HEIGHT;
    private static final int RADIUS = 41, RUNES = 24, CX = PandoraLayout.CENTER_X, CY = PandoraLayout.CENTER_Y, RESULT = PandoraLayout.RESULT_X;

    private PandoraRecipePreview() {}

    public static void render(GuiGraphics g, Recipe rule) {
        var entry = PandoraDisplayRecipes.of(rule);
        boolean opens = rule == Recipe.AWAKENING;
        Paper.sheet(g, 0, 0, WIDTH, HEIGHT, false);
        Ink pen = new Ink(g, 1);
        pen.ring(CX, CY, RADIUS + 5, 1.2F, 1, INK);
        pen.ring(CX, CY, RADIUS + 3, .5F, 1, INK);
        pen.ring(CX, CY, RADIUS - 7, .7F, 1, INK);
        pen.ring(CX, CY, 15, .9F, 1, INK);
        pen.ring(CX, CY, 13, .4F, 1, INK);
        for (int i = 0; i < 3; i++) pen.strip(PandoraLayout.x(i), PandoraLayout.y(i), PandoraLayout.x((i + 1) % 3), PandoraLayout.y((i + 1) % 3), .25F, .2F, INK & 0xffffff | 150 << 24);
        g.flush();
        for (int i = 0; i < RUNES; i++) {
            float turn = i * Mth.TWO_PI / RUNES - Mth.HALF_PI;
            PandoraBoxScreen.rune(g, i, CX + (RADIUS - 2) * Mth.cos(turn), CY + (RADIUS - 2) * Mth.sin(turn), 7, turn + Mth.HALF_PI, INK);
        }
        pen = new Ink(g, 1);
        for (int i = 0; i < 3; i++) {
            int x = PandoraLayout.x(i), y = PandoraLayout.y(i), route = PandoraBoxScreen.route(entry.offerings().get(i));
            pen.strip(x, y, (x + CX) / 2F, (y + CY) / 2F, .8F, .2F, route);
            pen.disc(x, y, 11, Paper.SHEET);
            pen.ring(x, y, 11, 1.2F, 1, route);
        }
        if (!opens) {
            pen.ring(RESULT, CY, 14, 1.2F, 1, INK);
            pen.ring(RESULT, CY, 12, .4F, 1, INK);
        }
        g.flush();
        g.fill(109, CY, 116, CY + 1, INK);
        for (int i = 0; i < 4; i++) g.fill(115 + i, CY - 3 + i, 116 + i, CY + 4 - i, INK);
        var a = ForgePanel.art(g);
        if (opens) a.centered("II", RESULT, CY - 7, 22, RED, false, 30);
        a.centered(Component.translatable("jei.merlins_inferno.pandora_box." + (opens ? "awakening_short" : "needs_circle_" + PandoraRecipeRules.circle(rule))).getString(),
                WIDTH / 2, 116, 12, opens ? RED : MUTED, true, WIDTH - 48);
    }
}
