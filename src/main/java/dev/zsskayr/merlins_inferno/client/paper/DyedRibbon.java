package dev.zsskayr.merlins_inferno.client.paper;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** The bookmarks of {@link Paper} in another colour than red, with their own light and dark; dyed as they are first needed. */
public final class DyedRibbon {
    /** The red the bookmarks are drawn in, which becomes the colour itself. */
    private static final float RED = 166;

    private final int color;
    private final ResourceLocation[] where = new ResourceLocation[2];
    private final boolean[] made = new boolean[2];

    public DyedRibbon(String name, int color) {
        this.color = color;
        for (int i = 0; i < 2; i++) where[i] = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "ribbon/" + name + (i == 0 ? "" : "_open"));
    }

    /** Coming {@code length} out from under a sheet's right edge; its plain side runs on when that is longer than the piece. */
    public void draw(GuiGraphics g, boolean open, int edge, int length, int y) {
        Paper piece = open ? Paper.BOOKMARK_OPEN : Paper.BOOKMARK;
        int i = open ? 1 : 0, under = edge - 6, at = edge + length - piece.width;
        if (!made[i]) make(i, piece);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (at > under) g.blit(where[i], under, y, 0, 0, at - under, piece.height, piece.width, piece.height);
        int from = Math.max(0, under - at);
        if (from < piece.width) g.blit(where[i], at + from, y, from, 0, piece.width - from, piece.height, piece.width, piece.height);
    }

    private void make(int i, Paper piece) {
        made[i] = true;
        NativeImage image;
        try (var in = Minecraft.getInstance().getResourceManager().open(piece.texture)) {
            image = NativeImage.read(in);
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) image.setPixelRGBA(x, y, dye(image.getPixelRGBA(x, y), color));
        } catch (IOException e) {
            image = new NativeImage(piece.width, piece.height, true);
            image.fillRect(0, 0, piece.width, piece.height, dye(0xff000000 | (int) RED, color));
        }
        Minecraft.getInstance().getTextureManager().register(where[i], new DynamicTexture(image));
    }

    /** One pixel (alpha, blue, green, red) of the bookmark; only what is red takes the colour (red, green, blue). */
    static int dye(int pixel, int color) {
        int r = pixel & 255, g = pixel >> 8 & 255, b = pixel >> 16 & 255;
        if (pixel >>> 24 == 0 || r <= 1.35F * Math.max(g, b)) return pixel;
        float light = r / RED;
        return pixel & 0xff000000 | channel(color, light) << 16 | channel(color >> 8, light) << 8 | channel(color >> 16, light);
    }
    private static int channel(int value, float light) { return Math.min(255, Math.round((value & 255) * light)); }
}
