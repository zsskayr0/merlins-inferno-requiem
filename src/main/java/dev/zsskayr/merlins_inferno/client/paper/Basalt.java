package dev.zsskayr.merlins_inferno.client.paper;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * A sheet of any size in the grey of basalt with red ornaments. It is dyed as it is first needed from the long pale
 * sheet of {@link Paper}, whose art may not be handed on; without that, it is a plain sheet with a red line along its edge.
 */
public final class Basalt {
    public static final int SHEET = 0xff323235, EDGE = 0xff5c5b60, WELL = 0xff212124, LINE = 0xff48474c, ORNAMENT = 0xffb82e26, RED = 0xffce3e32;
    public static final int LIGHT = 0xffeae0ce, MUTED = 0xffa89f98, PALE = 0xff6c676e, CREAM = 0xfff3e6c8;
    /** How far to the right and down its shade falls. */
    static final int SHADE_X = 3, SHADE_Y = 4;
    /** Kept whole at each corner; how far the frame's lines stop before the cross, and the corner that is cleared for it. */
    private static final int CORNER = 44, GAP = 8, CLEARED = 34;

    public final int width, height;
    private final boolean crossed;
    private final ResourceLocation where;
    private boolean made;
    /** Where the frame's lines would meet at the top right. */
    private int crossX, crossY;

    /** @param crossed whether its top right corner is left to a cross, which closes the screen */
    public Basalt(String name, int width, int height, boolean crossed) {
        this.width = width;
        this.height = height;
        this.crossed = crossed;
        where = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "basalt/" + name);
        crossX = width - 9;
        crossY = 8;
    }

    public int crossX() { make(); return crossX; }
    public int crossY() { make(); return crossY; }

    /** The sheet and the shade it throws on what lies under it. */
    public void draw(GuiGraphics g, int x, int y) {
        make();
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(0, 0, 0, .5F);
        g.blit(where, x + SHADE_X, y + SHADE_Y, 0, 0, width, height, width, height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.blit(where, x, y, 0, 0, width, height, width, height);
    }

    private void make() {
        if (made) return;
        made = true;
        int[][] p = dye(source(), width, height);
        if (crossed) cross(p);
        NativeImage image = new NativeImage(width, height, true);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int c = p[y][x];
            image.setPixelRGBA(x, y, c & 0xff00ff00 | (c & 255) << 16 | c >> 16 & 255);
        }
        Minecraft.getInstance().getTextureManager().register(where, new DynamicTexture(image));
    }

    /** The pale sheet's pixels (alpha, red, green, blue), or null when it is not there. */
    private static int[][] source() {
        ResourceLocation from = Paper.LEFT_FRONT.texture;
        if (!PaperTextures.present(from)) return null;
        try (var in = Minecraft.getInstance().getResourceManager().open(from); NativeImage image = NativeImage.read(in)) {
            int[][] p = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < p.length; y++) for (int x = 0; x < p[y].length; x++) {
                int c = image.getPixelRGBA(x, y);
                p[y][x] = c & 0xff00ff00 | (c & 255) << 16 | c >> 16 & 255;
            }
            return p;
        } catch (IOException e) {
            return null;
        }
    }

    static int[][] dye(int[][] from, int width, int height) {
        int[][] p = new int[height][width];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            if (from == null) {
                int in = Math.min(Math.min(x, y), Math.min(width - 1 - x, height - 1 - y));
                p[y][x] = in == 8 ? ORNAMENT : SHEET;
            } else {
                int c = from[cut(y, from.length, height)][cut(x, from[0].length, width)];
                if (c >>> 24 != 0) p[y][x] = (c & 0xffffff) == (Paper.LINE & 0xffffff) ? ORNAMENT : SHEET;
            }
        }
        boolean[][] rim = new boolean[height][width];
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++)
            rim[y][x] = p[y][x] != 0 && (x == 0 || y == 0 || x == width - 1 || y == height - 1 || p[y][x - 1] == 0 || p[y][x + 1] == 0 || p[y - 1][x] == 0 || p[y + 1][x] == 0);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) if (rim[y][x]) p[y][x] = EDGE;
        return p;
    }
    /** The ends stay as they are; what lies between is repeated. */
    private static int cut(int at, int total, int out) {
        return at < CORNER ? at : at >= out - CORNER ? total - (out - at) : CORNER + (at - CORNER) % (total - 2 * CORNER);
    }

    private void cross(int[][] p) {
        for (int y = 4; y < 30; y++) if (p[y][width / 2] == ORNAMENT) {
            crossY = y;
            break;
        }
        for (int x = width - 5; x > width - 30; x--) if (p[height / 2][x] == ORNAMENT) {
            crossX = x;
            break;
        }
        for (int y = 0; y < CLEARED; y++) for (int x = width - CLEARED; x < width; x++) if (p[y][x] == ORNAMENT) p[y][x] = SHEET;
        for (int x = width - CLEARED; x <= crossX - GAP; x++) p[crossY][x] = ORNAMENT;
        for (int y = crossY + GAP; y < CLEARED; y++) p[y][crossX] = ORNAMENT;
    }
}
