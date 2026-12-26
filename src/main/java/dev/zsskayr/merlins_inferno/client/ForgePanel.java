package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.Basalt.*;

import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.forge.ForgeClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

/**
 * The Hell Forge's recipe pages in JEI and EMI: a slip of its screen's basalt paper, wells for what the viewer draws
 * itself, and the heat on one line that is the same for every recipe. As wide as fits EMI's own window.
 */
public final class ForgePanel {
    public static final int WIDTH = 160;
    /** The line of heat from end to end, in degrees Celsius. */
    static final int LEAST = 700, MOST = 2700;
    private static final int WARN = 0xfff07460, HOT_EDGE = 0xfffff0c8, IN = 12;

    private ForgePanel() {}

    public static PaperArt art(GuiGraphics g) { return new PaperArt(g, Minecraft.getInstance().font, 0, 0, 1); }

    /** The paper with its frame alone: these are too low for the flourishes of a whole sheet. */
    public static void slip(GuiGraphics g, int w, int h) {
        g.fill(1, 0, w - 1, h, EDGE);
        g.fill(0, 1, w, h - 1, EDGE);
        g.fill(1, 1, w - 1, h - 1, SHEET);
        g.fill(5, 3, w - 5, 4, ORNAMENT);
        g.fill(5, h - 4, w - 5, h - 3, ORNAMENT);
        g.fill(3, 5, 4, h - 5, ORNAMENT);
        g.fill(w - 4, 5, w - 3, h - 5, ORNAMENT);
        for (int x : new int[]{4, w - 5}) for (int y : new int[]{4, h - 5}) g.fill(x, y, x + 1, y + 1, ORNAMENT);
    }

    /** A well for what lies at (x, y), 16 by 16. */
    public static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, LINE);
        g.fill(x, y, x + 16, y + 16, WELL);
    }

    /** From one end to the other, with the fire running along it as long as the work takes; none runs when that is 0. */
    public static void arrow(GuiGraphics g, int from, int to, int y, int ticks) {
        arrow(g, from, to, y, to, RED);
        if (ticks > 0) arrow(g, from, to, y, from + Math.round((to - from) * (float) (Util.getMillis() % (ticks * 50L)) / (ticks * 50L)), HellForgeScreen.Fire.LAVA.line());
    }
    private static void arrow(GuiGraphics g, int from, int to, int y, int upTo, int color) {
        g.fill(from, y, Math.min(to - 4, upTo), y + 1, color);
        for (int i = 0; i < 4 && to - 4 + i < upTo; i++) g.fill(to - 4 + i, y - 3 + i, to - 3 + i, y + 4 - i, color);
    }

    /** How long it takes, over the middle of its arrow. */
    public static void time(PaperArt a, int ticks, int middle, int y) { a.centered(seconds(ticks), middle, y, 11, MUTED, false, 40); }
    static String seconds(int ticks) { return ticks % 20 == 0 ? ticks / 20 + " s" : String.format(java.util.Locale.ROOT, "%.1f s", ticks / 20.0); }

    /** Where a heat in kelvin stands on a line from {@code x0} to {@code x1}; what is past an end stays at it. */
    static int at(double kelvin, int x0, int x1) {
        return x0 + (int) Math.round((x1 - x0) * Math.clamp((kelvin - 273.15 - LEAST) / (MOST - LEAST), 0, 1));
    }
    /** The heat it is worked in. With no {@code max}, whatever is hotter than {@code min} does as well, and it fades out to the end. */
    public static void heat(GuiGraphics g, int x0, int x1, int y, double min, double max) {
        g.fill(x0, y + 3, x1, y + 4, LINE);
        for (int v = 800; v < MOST; v += 200) {
            int x = at(v + 273.15, x0, x1), more = v % 1000 == 0 ? 1 : 0;
            g.fill(x, y + 2 - more, x + 1, y + 5 + more, LINE);
        }
        boolean open = max <= min;
        int from = Math.min(at(min, x0, x1), x1 - 3), to = open ? x1 : Math.max(from + 3, at(max, x0, x1));
        for (int x = from; x < to; x++) {
            float far = (x - from) / (float) Math.max(1, to - from);
            int c = HellForgeScreen.Fire.LAVA.at(open ? .55F : .45F + .5F * far);
            g.fill(x, y, x + 1, y + 7, open ? c & 0xffffff | Math.round(255 * (float) Math.pow(1 - far, 1.3)) << 24 : c);
        }
        g.fill(from, y - 1, from + 1, y + 8, HOT_EDGE);
        if (!open) g.fill(to - 1, y - 1, to, y + 8, HOT_EDGE);
    }

    /** The line of heat across the page, and under it the heat in figures and the core it takes, if not any will do. */
    public static void heat(PaperArt a, int y, double min, double max, boolean blighted, String amount) {
        int x1 = WIDTH - IN;
        heat(a.g, IN, x1, y, min, max);
        String core = blighted ? blightedCore().getString() : null;
        if (max > min) {
            String range = ForgeClientConfig.range(min, max);
            int w = a.width(range, 11, false), middle = (at(min, IN, x1) + at(max, IN, x1)) / 2;
            a.text(range, core != null ? x1 - w : Math.clamp(middle - w / 2, IN, x1 - w), y + 10, 11, LIGHT, false, x1 - IN);
            if (core != null) a.text(core, IN, y + 10, 11, WARN, true, x1 - IN - w - 4);
            return;
        }
        String least = Component.translatable("jei.merlins_inferno.heat_or_more", ForgeClientConfig.temperature(min)).getString();
        int w = a.width(least, 11, false);
        a.text(least, IN, y + 10, 11, LIGHT, false, 90);
        if (amount != null) a.right(amount, x1, y + 10, 11, LIGHT, false, x1 - IN - w - 4);
        else if (core != null) a.right(core, x1, y + 10, 11, WARN, true, x1 - IN - Math.min(90, w) - 4);
    }
    static Component blightedCore() { return Component.translatable("block.merlins_inferno.blighted_core"); }
}
