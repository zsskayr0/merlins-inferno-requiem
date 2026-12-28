package dev.zsskayr.merlins_inferno.client.paper;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** A sheet that fire writes from its middle outwards, with all that is on it: the rest stays hidden, and the edge glows. */
public final class BurningSheet {
    private static final int CELL = 2, RIM = 4;
    /** The cells past its right and lower edge that its shade falls on. */
    static final int SHADE = Math.ceilDiv(Math.max(Basalt.SHADE_X, Basalt.SHADE_Y), CELL);
    private final int width, height, columns, rows;
    /** When the fire comes to each cell. */
    private final float[] when;

    public BurningSheet(int width, int height, long seed) {
        this.width = width;
        this.height = height;
        columns = (width + CELL - 1) / CELL;
        rows = (height + CELL - 1) / CELL;
        when = new float[columns * rows];
        float[][] wide = field(seed, 22), mid = field(seed + 1, 9), fine = field(seed + 2, 5);
        for (int j = 0; j < rows; j++) for (int i = 0; i < columns; i++) {
            float x = (i + .5F) * CELL, y = (j + .5F) * CELL;
            float far = (float) Math.hypot(2 * x / width - 1, 2 * y / height - 1) / 1.42F;
            when[j * columns + i] = .62F * far + .475F * (.6F * at(wide, x / 22, y / 22) + .3F * at(mid, x / 9, y / 9) + .1F * at(fine, x / 5, y / 5));
        }
    }

    private float[][] field(long seed, int cell) {
        Random random = new Random(seed);
        float[][] f = new float[height / cell + 3][width / cell + 3];
        for (float[] row : f) for (int i = 0; i < row.length; i++) row[i] = random.nextFloat();
        return f;
    }
    private static float at(float[][] f, float x, float y) {
        int i = (int) x, j = (int) y;
        float u = x - i, v = y - j;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        return (f[j][i] * (1 - u) + f[j][i + 1] * u) * (1 - v) + (f[j + 1][i] * (1 - u) + f[j + 1][i + 1] * u) * v;
    }

    /** When the fire comes to a cell; what lies past the edge, where the shade falls, comes and goes with the edge. */
    float comes(int column, int row) { return when[Math.min(row, rows - 1) * columns + Math.min(column, columns - 1)]; }

    /** How far the fire has come, past all of the sheet when {@code share} is 1. */
    static float reach(float share) { return share * 1.12F; }
    /** The part of the sheet it has written. */
    float written(float share) {
        int n = 0;
        for (float w : when) if (w < reach(share)) n++;
        return n / (float) when.length;
    }

    /** Draws {@code what} (the sheet and all on it, its corner at x, y) as far as it is written. Colours: the ember's, its flame's and its core's. */
    public void draw(GuiGraphics g, int x, int y, float share, int ember, int flame, int core, int charred, Runnable what) {
        if (share <= 0) return;
        if (share >= 1) {
            what.run();
            return;
        }
        float t = reach(share);
        // what is not there yet is kept free in front of all that comes, unseen
        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
        RenderSystem.colorMask(false, false, false, false);
        g.pose().pushPose();
        g.pose().translate(x, y, 1500);
        runs(g, w -> w >= t ? 0xffffffff : 0, 0, SHADE);
        g.flush();
        g.pose().popPose();
        RenderSystem.colorMask(true, true, true, true);
        what.run();
        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        runs(g, w -> {
            float past = t - w;
            return past < -.03F || past >= .085F ? 0 : past < 0 ? 0x38000000 | flame & 0xffffff : past < .012F ? core : past < .028F ? flame : past < .05F ? ember : charred;
        }, RIM / CELL, -RIM / CELL);
        g.flush();
        g.pose().popPose();
    }

    private interface Colour { int of(float when); }
    /** Every row as few pieces as its colours allow, from {@code in} cells inside the left and upper edge to {@code past} cells beyond the others. */
    private void runs(GuiGraphics g, Colour colour, int in, int past) {
        Ink ink = new Ink(g, 1);
        for (int j = in; j < rows + past; j++) for (int i = in; i < columns + past; ) {
            int c = colour.of(comes(i, j)), from = i;
            while (i < columns + past && colour.of(comes(i, j)) == c) i++;
            if (c != 0) ink.box(from * CELL, j * CELL, (i - from) * CELL, CELL, c);
        }
    }
}
