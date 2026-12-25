package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Paints a wyvern's textures in its own colours the first time each look is drawn, and keeps those of late. A body's map,
 * textures/entity/&lt;species&gt;/&lt;sex&gt;_map.png, tells for every texel its region (red, 28 each), its shade (green,
 * half of it) and how much the storm lights it (blue).
 */
public final class WyvernPaint {
    private static final int KEPT = 200, TEETH = 0xe6d6b0, MOUTH = 0x6e2a24, ICE = 0xa9d6ee;
    static final double[] WARM = {1, .93, .80}, COLD = {.95, .96, 1};
    private static final Map<String, ResourceLocation> PAINTED = new LinkedHashMap<>(64, .75F, true);
    private static final Map<String, int[][]> MAPS = new HashMap<>();

    private WyvernPaint() {}

    public static ResourceLocation body(WyvernCoat coat, boolean female) {
        String on = on(coat, female);
        return painted("body/" + on + "/" + coat.look(), () -> paint(map(on), coat, female));
    }
    /** The same at an age: born in the dark, its colours gone faint in the end, with the scars and the torn skin of a long life. */
    public static ResourceLocation body(WyvernCoat coat, boolean female, double days) {
        if (!aged(days)) return body(coat, female);
        String on = on(coat, female);
        int step = step(days);
        return painted("body/" + on + "/" + coat.look() + "/" + name(step), () -> WyvernHide.of(coat.species, female, map(on)).paint(coat, colours(coat, female), WyvernAge.days(step * STEP)));
    }
    /** How far apart two looks are, as growing counts the days. */
    private static final double STEP = .04;
    private static int step(double days) { return (int) Math.round(WyvernAge.along(days) / STEP); }
    private static String name(int step) { return "d" + step; }
    /**
     * Whether its age shows on its skin. If it does each half of the body has half of its texture ({@link WyvernModel#halves}): from the
     * days that it is on, the one on the left is not the one on the right.
     */
    static boolean aged(double days) {
        double at = WyvernAge.days(step(days) * STEP);
        return WyvernShape.dark(at) > .001 || WyvernShape.pale(at) > .001 || WyvernShape.worn(at) > .001;
    }
    /** What of its eyes shines. */
    static ResourceLocation glow(WyvernCoat coat, boolean female) {
        String on = on(coat, female);
        return painted("glow/" + on + "/" + coat.shown(Part.EYES).id(), () -> glow(map(on), coat));
    }
    /** What the storm lights, in the colour of its eyes. */
    static ResourceLocation storm(WyvernCoat coat, boolean female) {
        String on = on(coat, female);
        return painted("storm/" + on + "/" + coat.shown(Part.EYES).id(), () -> storm(map(on), coat.neon()));
    }
    /** The same on one whose age shows, dark where its skin is gone. */
    static ResourceLocation storm(WyvernCoat coat, boolean female, double days) {
        if (!aged(days)) return storm(coat, female);
        String on = on(coat, female);
        int step = WyvernShape.worn(days) > .001 ? step(days) : 0;
        return painted("storm/" + on + "/" + coat.shown(Part.EYES).id() + "/" + name(step), () -> WyvernHide.of(coat.species, female, map(on)).worn(storm(map(on), coat.neon()), step == 0 ? 0 : WyvernShape.worn(WyvernAge.days(step * STEP))));
    }
    private static String on(WyvernCoat coat, boolean female) { return coat.species.id() + (female ? "/female" : "/male"); }

    /** A texture of this name, made when there is none. The one longest out of use gives way. */
    static ResourceLocation painted(String name, Supplier<int[][]> pixels) {
        ResourceLocation known = PAINTED.get(name);
        if (known != null) return known;
        var textures = Minecraft.getInstance().getTextureManager();
        if (PAINTED.size() >= KEPT) {
            var eldest = PAINTED.entrySet().iterator();
            textures.release(eldest.next().getValue());
            eldest.remove();
        }
        ResourceLocation where = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wyvern_paint/" + name);
        textures.register(where, new DynamicTexture(image(pixels.get())));
        PAINTED.put(name, where);
        return where;
    }
    static NativeImage image(int[][] pixels) {
        NativeImage image = new NativeImage(pixels[0].length, pixels.length, false);
        for (int y = 0; y < pixels.length; y++) for (int x = 0; x < pixels[y].length; x++) {
            int c = pixels[y][x];
            image.setPixelRGBA(x, y, c & 0xff00ff00 | c << 16 & 0xff0000 | c >> 16 & 0xff);
        }
        return image;
    }
    private static int[][] map(String on) { return MAPS.computeIfAbsent("entity/" + on + "_map", WyvernPaint::read); }
    /** One of the mod's images, as ARGB by row; a clear texel when it cannot be read. */
    static int[][] read(String name) { return read(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/" + name + ".png")); }
    static int[][] read(ResourceLocation name) {
        try (var in = Minecraft.getInstance().getResourceManager().open(name);
             NativeImage image = NativeImage.read(in)) {
            int[][] pixels = new int[image.getHeight()][image.getWidth()];
            for (int y = 0; y < pixels.length; y++) for (int x = 0; x < pixels[y].length; x++) {
                int c = image.getPixelRGBA(x, y);
                pixels[y][x] = c & 0xff00ff00 | c << 16 & 0xff0000 | c >> 16 & 0xff;
            }
            return pixels;
        } catch (IOException e) {
            LogUtils.getLogger().error("No {} to paint a wyvern from", name, e);
            return new int[1][1];
        }
    }

    // ---- the painting itself, on plain ARGB

    static int[][] paint(int[][] map, WyvernCoat coat, boolean female) {
        double[][] colours = colours(coat, female);
        int[][] out = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x];
            if (m >>> 24 != 0) out[y][x] = shaded(colours[region(m)], (m >> 8 & 255) / 127.5, coat.species == WyvernSpecies.BOREAL ? COLD : WARM);
        }
        return out;
    }
    /** Which region a texel of a map is of: 28 each, and one each for the last three, the weathered bone of a Boreal. */
    static int region(int texel) {
        int red = texel >> 16 & 255;
        return red < 252 ? Math.min(8, red / 28) : Math.min(11, red - 243);
    }
    static int[][] glow(int[][] map, WyvernCoat coat) {
        double[] eyes = unit(coat.shown(Part.EYES).colour(Part.EYES));
        int[][] out = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x];
            double shade = (m >> 8 & 255) / 127.5;
            if (m >>> 24 != 0 && region(m) == Part.EYES.region && shade > .45 && shade < 1.5) out[y][x] = shaded(eyes, shade);
        }
        return out;
    }
    static int[][] storm(int[][] map, int neon) {
        double[] light = unit(neon);
        int[][] out = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x];
            if (m >>> 24 == 0 || (m & 255) == 0) continue;
            double much = Math.pow((m & 255) / 255.0, .8), hot = Math.clamp((much - .72) / .28, 0, 1) * .42, lit = Math.min(1, much * 1.25);
            out[y][x] = argb((light[0] + (1 - light[0]) * hot) * lit, (light[1] + (1 - light[1]) * hot) * lit, (light[2] + (1 - light[2]) * hot) * lit);
        }
        return out;
    }
    /** By region, as each sex wears it: a Solstice's marks are fainter on her, a Tempest is all darker. The Boreal's horn is weathered from one end to the other. */
    static double[][] colours(WyvernCoat coat, boolean female) {
        double[][] c = new double[12][3];
        for (Part part : WyvernCoat.parts(coat.species)) c[part.region] = unit(coat.shown(part).colour(part));
        c[6] = unit(TEETH);
        c[7] = unit(MOUTH);
        if (coat.species == WyvernSpecies.BOREAL) {
            double[] h = c[Part.HORN.region];
            double grey = h[0] * .30 + h[1] * .59 + h[2] * .11;
            double[] tone = {.985, 1, 1.005}, brown = {.36, .335, .32}, graphite = {.165, .17, .185};
            for (int i = 0; i < 3; i++) {
                c[9][i] = h[i] * .36 + grey * tone[i] * .64;
                c[10][i] = h[i] * .26 + brown[i] * .74;
                c[11][i] = h[i] * .10 + graphite[i] * .90;
            }
            c[8] = unit(ICE);
            return c;
        }
        if (!female || coat.species == WyvernSpecies.VERDANT) return c;
        if (coat.species == WyvernSpecies.SOLSTICE) for (int i = 0; i < 3; i++) c[4][i] = c[4][i] * .55 + c[0][i] * .36;
        else {
            WyvernDye tail = coat.shown(Part.TAIL);
            double[] dark = {.80, .90, .84, 1, .90, 1, 1, 1, .84};
            for (int r = 0; r < 9; r++) for (int i = 0; i < 3; i++) c[r][i] *= dark[r];
            if (tail.old != null) c[8] = unit(0x8e3a1c);
        }
        return c;
    }
    /** Darker below a shade of 1, over it towards a light, warm or cold. */
    static int shaded(double[] c, double shade) { return shaded(c, shade, WARM); }
    static int shaded(double[] c, double shade, double[] light) {
        double[] o = new double[3];
        for (int i = 0; i < 3; i++) o[i] = shade <= 1 ? c[i] * shade : c[i] + (c[i] * .45 + light[i] * .55 - c[i]) * (shade - 1);
        return argb(o[0], o[1], o[2]);
    }
    static double[] unit(int rgb) { return new double[]{(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0}; }
    static int argb(double r, double g, double b) { return 0xff000000 | whole(r) << 16 | whole(g) << 8 | whole(b); }
    private static int whole(double v) { return (int) (Math.clamp(v, 0, 1) * 255 + .5); }
}
