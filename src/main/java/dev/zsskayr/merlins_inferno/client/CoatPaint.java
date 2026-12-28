package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** The textures painted as they are needed, for the Hyde, the Krandal and upgraded armour: each look the first time it is drawn, and those of late are kept. */
final class CoatPaint {
    private static final int KEPT = 128;
    private static final Map<String, ResourceLocation> PAINTED = new LinkedHashMap<>(64, .75F, true);
    private static final Map<String, int[][]> IMAGES = new HashMap<>();

    private CoatPaint() {}

    static ResourceLocation at(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path); }

    /** A texture of this name, made when there is none. The one longest out of use gives way. */
    static ResourceLocation painted(String name, Supplier<int[][]> pixels) { return kept(name, () -> new DynamicTexture(image(pixels.get()))); }
    static ResourceLocation kept(String name, Supplier<? extends AbstractTexture> texture) {
        ResourceLocation known = PAINTED.get(name);
        if (known != null) return known;
        var textures = Minecraft.getInstance().getTextureManager();
        if (PAINTED.size() >= KEPT) {
            var eldest = PAINTED.entrySet().iterator();
            textures.release(eldest.next().getValue());
            eldest.remove();
        }
        ResourceLocation where = at("coat_paint/" + name);
        textures.register(where, texture.get());
        PAINTED.put(name, where);
        return where;
    }
    static NativeImage image(int[][] pixels) {
        NativeImage image = new NativeImage(pixels[0].length, pixels.length, false);
        for (int y = 0; y < pixels.length; y++) for (int x = 0; x < pixels[y].length; x++) image.setPixelRGBA(x, y, turned(pixels[y][x]));
        return image;
    }

    /** One of the mod's textures, as ARGB by row; a clear texel when it cannot be read. */
    static int[][] read(String name) {
        return IMAGES.computeIfAbsent(name, n -> {
            try (var in = Minecraft.getInstance().getResourceManager().open(at("textures/" + n + ".png")); NativeImage image = NativeImage.read(in)) {
                int[][] pixels = new int[image.getHeight()][image.getWidth()];
                for (int y = 0; y < pixels.length; y++) for (int x = 0; x < pixels[y].length; x++) pixels[y][x] = turned(image.getPixelRGBA(x, y));
                return pixels;
            } catch (IOException e) {
                LogUtils.getLogger().error("No {} to paint a coat from", n, e);
                return new int[1][1];
            }
        });
    }
    /** From ARGB to the order a texture has them in, and back. */
    static int turned(int c) { return c & 0xff00ff00 | c << 16 & 0xff0000 | c >> 16 & 0xff; }

    static int whole(double part) { return (int) (Math.clamp(part, 0, 1) * 255 + .5); }
    static int argb(double[] lab) {
        double[] c = Oklab.rgb(lab);
        return argb(c[0], c[1], c[2]);
    }
    static int argb(double r, double g, double b) { return 0xff000000 | whole(r) << 16 | whole(g) << 8 | whole(b); }
}
