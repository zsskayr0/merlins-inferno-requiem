package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * The bestiary's stationery, one texel to a GUI pixel: sheets from Humble Pixel's Paper UI pack, and the mod's own
 * bookmarks, red where the page is pale.
 *
 * <p>The pack may be used but not redistributed, so its cuttings are not in the repository (scripts/import_paper_ui.py
 * makes them). A build without them draws the same shapes as plain parchment.
 */
enum Paper {
    LEFT_FRONT(164, 320), LEFT_BACK(182, 330), RIGHT_FRONT(178, 217), RIGHT_BACK(192, 229),
    BOOKMARK(104, 21), BOOKMARK_OPEN(104, 21);

    static final int SHEET = 0xffecddc0, UNDER = 0xffceb990, LINE = 0xffb4a794;
    private static final ResourceLocation VIGNETTE = at("vignette.png");

    final int width, height;
    private final ResourceLocation texture;

    Paper(int width, int height) {
        this.width = width;
        this.height = height;
        // Only the pack's cuttings are kept apart, out of the repository.
        texture = at((name().startsWith("BOOKMARK") ? "" : "paper/") + name().toLowerCase(java.util.Locale.ROOT) + ".png");
    }

    private static ResourceLocation at(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/" + path);
    }

    private boolean present() { return Minecraft.getInstance().getResourceManager().getResource(texture).isPresent(); }

    void draw(GuiGraphics g, int x, int y, float opacity) { draw(g, x, y, 0, width, opacity); }

    /** A vertical strip of the piece, from one column up to another, in its usual place. */
    void draw(GuiGraphics g, int x, int y, int from, int to, float opacity) {
        if (to <= from || opacity <= .01F) return;
        if (!present()) {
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

    /** Darkens the world towards the edges of the window and leaves the creature in the light. */
    static void vignette(GuiGraphics g, int width, int height, float strength) {
        if (strength <= .01F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, strength);
        g.blit(VIGNETTE, 0, 0, width, height, 0, 0, 192, 108, 192, 108);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
}
