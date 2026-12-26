package dev.zsskayr.merlins_inferno.client.paper;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The bestiary's stationery, one texel to a GUI pixel: sheets from Humble Pixel's Paper UI pack, and the mod's own
 * bookmarks, red where the page is pale.
 *
 * <p>The pack may be used but not redistributed, so its cuttings are not in the repository (scripts/import_paper_ui.py
 * makes them). A build without them draws the same shapes as plain parchment.
 */
public enum Paper {
    LEFT_FRONT(164, 320), LEFT_BACK(182, 330), RIGHT_FRONT(178, 217), RIGHT_BACK(192, 229),
    BOOKMARK(104, 21), BOOKMARK_OPEN(104, 21);

    public static final int SHEET = 0xffecddc0, UNDER = 0xffceb990, LINE = 0xffb4a794;
    private static final ResourceLocation VIGNETTE = at("vignette.png");

    public final int width, height;
    final ResourceLocation texture;

    Paper(int width, int height) {
        this.width = width;
        this.height = height;
        // Only the pack's cuttings are kept apart, out of the repository.
        texture = at((name().startsWith("BOOKMARK") ? "" : "paper/") + name().toLowerCase(java.util.Locale.ROOT) + ".png");
    }

    private static ResourceLocation at(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/" + path);
    }

    public void draw(GuiGraphics g, int x, int y, float opacity) { draw(g, x, y, 0, width, opacity); }

    /** The whole piece with its colours darkened by a share (1 leaves them), as a sheet lying under another. */
    public void drawLit(GuiGraphics g, int x, int y, float light) {
        if (!PaperTextures.present(texture) || light >= 1) {
            draw(g, x, y, 1);
            if (light < 1) g.fill(x, y, x + width, y + height, Math.round(255 * (1 - light)) << 24);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(light, light * .97F, light * .93F, 1);
        g.blit(texture, x, y, 0, 0, width, height, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** A vertical strip of the piece, from one column up to another, in its usual place. */
    public void draw(GuiGraphics g, int x, int y, int from, int to, float opacity) {
        if (to <= from || opacity <= .01F) return;
        if (!PaperTextures.present(texture)) {
            int alpha = Math.round(255 * opacity) << 24;
            g.fill(x + from, y, x + to, y + height, alpha | LINE & 0xffffff);
            g.fill(x + from, y + 1, x + to, y + height - 1, alpha | (name().endsWith("BACK") ? UNDER : SHEET) & 0xffffff);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, opacity);
        g.blit(texture, x + from, y, from, 0, to - from, height, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** The piece the other way round, only its first {@code w} columns on the screen, which begin {@code from} columns from its far end. */
    public void drawMirrored(GuiGraphics g, int x, int y, int from, int w) {
        if (w <= 0) return;
        RenderSystem.enableBlend();
        g.blit(texture, x, y, w, height, width - from, 0, -w, height, width, height);
    }

    /** The piece with its foot where it always is and its head {@code more} higher: the plain rows over {@code cut} are repeated between. */
    public void drawTaller(GuiGraphics g, int x, int y, int cut, int more) {
        if (more <= 0) {
            draw(g, x, y, 1);
            return;
        }
        if (!PaperTextures.present(texture)) {
            g.fill(x, y - more, x + width, y + height, LINE);
            g.fill(x + 1, y - more + 1, x + width - 1, y + height - 1, name().endsWith("BACK") ? UNDER : SHEET);
            return;
        }
        RenderSystem.enableBlend();
        g.blit(texture, x, y - more, 0, 0, width, cut, width, height);
        for (int done = 0; done < more; done += BAND) {
            int rows = Math.min(BAND, more - done);
            g.blit(texture, x, y + cut - more + done, 0, cut - BAND, width, rows, width, height);
        }
        g.blit(texture, x, y + cut, 0, cut, width, height - cut, width, height);
    }
    private static final int BAND = 18;

    /** The whole piece as the shade it throws. */
    public void drawShade(GuiGraphics g, int x, int y, float strength) {
        if (!PaperTextures.present(texture)) {
            g.fill(x, y, x + width, y + height, Math.round(255 * strength) << 24);
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(0, 0, 0, strength);
        g.blit(texture, x, y, 0, 0, width, height, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** The long sheet cut to any size as a stub: a line of holes and two bites where it tears, below its head and above its foot. */
    public static void stub(GuiGraphics g, int x, int y, int w, int h, int head, int foot, boolean shade) {
        Paper p = LEFT_FRONT;
        RenderSystem.enableBlend();
        if (shade) RenderSystem.setShaderColor(0, 0, 0, .35F);
        int from = 0;
        for (int cut : new int[]{head, h - foot}) {
            p.rows(g, x, y, w, h, from, cut - BITE, 0, shade);
            for (int i = -BITE; i <= BITE; i++) p.rows(g, x, y, w, h, cut + i, cut + i + 1, (int) Math.round(Math.sqrt(BITE * BITE - i * i)), shade);
            from = cut + BITE + 1;
        }
        p.rows(g, x, y, w, h, from, h, 0, shade);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        if (!shade) for (int cut : new int[]{head, h - foot}) for (int i = 9; i < w - 8; i += 6) g.fill(x + i, y + cut, x + i + 3, y + cut + 1, 0xff96826a);
    }
    /** The long sheet cut to any size and whole, without the line where a stub tears. */
    public static void sheet(GuiGraphics g, int x, int y, int w, int h, boolean shade) {
        RenderSystem.enableBlend();
        if (shade) RenderSystem.setShaderColor(0, 0, 0, .35F);
        LEFT_FRONT.rows(g, x, y, w, h, 0, h, 0, shade);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    private static final int BITE = 4, FOOT = 60, PLAIN = 80, SIDE = 110;
    /** Its rows from one to another, those of the foot counted from the end, {@code in} columns short on both sides. */
    private void rows(GuiGraphics g, int x, int y, int w, int h, int from, int to, int in, boolean shade) {
        if (from < h - FOOT && to > h - FOOT) {
            rows(g, x, y, w, h, from, h - FOOT, in, shade);
            rows(g, x, y, w, h, h - FOOT, to, in, shade);
            return;
        }
        if (to <= from) return;
        if (!PaperTextures.present(texture)) {
            g.fill(x + in, y + from, x + w - in, y + to, shade ? 0x59000000 : LINE);
            if (!shade) g.fill(x + in + 1, y + Math.max(from, 1), x + w - in - 1, y + Math.min(to, h - 1), SHEET);
            return;
        }
        int v = from >= h - FOOT ? height - h + from : from, tall = to - from, end = width - SIDE;
        g.blit(texture, x + in, y + from, in, v, SIDE - in, tall, width, height);
        for (int at = SIDE; at < w - end; at += SIDE - PLAIN) g.blit(texture, x + at, y + from, PLAIN, v, Math.min(SIDE - PLAIN, w - end - at), tall, width, height);
        g.blit(texture, x + w - end, y + from, SIDE, v, end - in, tall, width, height);
    }

    /** Darkens the world towards the edges of the window and leaves the creature in the light. */
    public static void vignette(GuiGraphics g, int width, int height, float strength) {
        if (strength <= .01F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, strength);
        g.blit(VIGNETTE, 0, 0, width, height, 0, 0, 192, 108, 192, 108);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
}
