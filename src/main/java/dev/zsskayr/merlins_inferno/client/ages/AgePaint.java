package dev.zsskayr.merlins_inferno.client.ages;

import static dev.zsskayr.merlins_inferno.client.ages.Turn.*;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The one place where age touches colour. Whatever the coat has on a spot, dark at birth and coming into its own from
 * there, a little faded at the end, with its scars; and the edges it has lost are gone from it. An albino has nothing to be
 * born dark with, and what is black stays so.
 */
final class AgePaint {
    /** So many skins while an animal's clock goes on by one. */
    private static final int STEPS = 25, KEPT = 48;
    private static final Map<String, ResourceLocation> PAINTED = new LinkedHashMap<>(32, .75F, true);
    private static int made;

    private AgePaint() {}

    static void clear() {
        PAINTED.values().forEach(Minecraft.getInstance().getTextureManager()::release);
        PAINTED.clear();
    }

    static ResourceLocation of(AgeHide hide, ResourceLocation coat, AgeBody body, Pigment pigment) {
        AgeRig rig = hide.rig;
        int step = (int) Math.round(rig.clock(body.day) * STEPS);
        String name = coat + "@" + step;
        ResourceLocation known = PAINTED.get(name);
        if (known != null) return known;
        int[] pixels = flat(read(coat), rig.wide, rig.high);
        if (pixels == null) return coat;
        var textures = Minecraft.getInstance().getTextureManager();
        if (PAINTED.size() >= KEPT) {
            var eldest = PAINTED.entrySet().iterator();
            textures.release(eldest.next().getValue());
            eldest.remove();
        }
        Map<String, Double> stage = rig.stage(Math.min(rig.oldest(), rig.day(step / (double) STEPS)), false);
        int[] aged = paint(hide, pixels, pigment, stage.get("dark"), stage.get("pale"), stage.get("worn"));
        NativeImage image = new NativeImage(hide.wide, hide.high, false);
        for (int y = 0; y < hide.high; y++) for (int x = 0; x < hide.wide; x++) image.setPixelRGBA(x, y, turned(aged[y * hide.wide + x]));
        ResourceLocation where = MountAges.asset("mount_ages/" + made++);
        textures.register(where, new DynamicTexture(image));
        PAINTED.put(name, where);
        return where;
    }

    /** The coat's texels, as ARGB, on the body of an age. */
    static int[] paint(AgeHide hide, int[] coat, Pigment pigment, double dark, double pale, double worn) {
        AgeRig rig = hide.rig;
        int[] out = new int[hide.from.length];
        boolean hair = rig.hair, plain = pigment == Pigment.OWN;
        double[] scar = pigment == Pigment.MELANISTIC && !hair ? DARK_SCAR : rig.scar;
        for (int i = 0; i < out.length; i++) {
            if (hide.from[i] < 0) continue;
            int was = coat[hide.from[i]];
            if (was >>> 24 < 128 || hide.torn[i] * 1.02 < worn * 1.01 - .005) continue;
            if (hide.keep[i]) { out[i] = was; continue; }
            double n = hide.noise[i];
            double[] c = Oklab.of(was);
            double light = step(.15, .75, c[0]), d = dark >= .999 ? 1 : dark <= .001 ? 0 : step(-.10, .10, dark * 1.5 - .25 + (light - .5) * .35 - (n - .5) * 1.25);
            d = Math.max(d, step(.55, 1, dark));
            double[] born = plain ? new double[]{rig.born[0] + rig.born[1] * c[0], c[1] * .55, c[2] * .55} : born(c, pigment, hair),
                    faded = plain ? new double[]{lerp(c[0], c[0] * .55 + .27, .55), c[1] * .45, c[2] * .45} : old(c, pigment, hair);
            c = mix(mix(c, born, d), faded, clamp(pale * (.72 + .62 * n), 0, 1));
            double[] rgb = Oklab.rgb(c);
            if (hide.scarred[i] < worn) {
                double lit = .55 + .9 * c[0];
                for (int k = 0; k < 3; k++) rgb[k] = lerp(rgb[k], scar[k] * lit, .62);
            }
            out[i] = 0xff000000 | whole(rgb[0]) << 16 | whole(rgb[1]) << 8 | whole(rgb[2]);
        }
        return out;
    }
    private static final double[] DARK_SCAR = {.27, .27, .28};
    /** A white Hyde is born less rosy than what has no hair, and a black Krandal is so dark that it is born hardly any darker. */
    private static double[] born(double[] c, Pigment pigment, boolean hair) {
        if (pigment == Pigment.ALBINO) return hair ? new double[]{c[0] * .975, c[1] + .003, c[2] + .001} : pigment.born(c);
        return hair ? pigment.born(c) : new double[]{c[0] * .88, c[1] * .5, c[2] * .5};
    }
    /** Black hair goes a little brown. */
    private static double[] old(double[] c, Pigment pigment, boolean hair) {
        return hair && pigment == Pigment.MELANISTIC ? new double[]{c[0] + .055, c[1] * .5 + .006, c[2] * .5 + .010} : pigment.old(c);
    }
    private static double step(double a, double b, double x) { return ease((x - a) / (b - a)); }
    private static int whole(double part) { return (int) (clamp(part, 0, 1) * 255 + .5); }

    /** A texture as ARGB by row, one from a file or one that was painted; a single clear texel when it cannot be read. */
    static int[][] read(ResourceLocation where) {
        if (Minecraft.getInstance().getTextureManager().getTexture(where, null) instanceof DynamicTexture painted && painted.getPixels() != null) return pixels(painted.getPixels());
        try (var in = Minecraft.getInstance().getResourceManager().open(where); NativeImage image = NativeImage.read(in)) {
            return pixels(image);
        } catch (IOException e) {
            LogUtils.getLogger().error("No {} to age", where, e);
            return new int[1][1];
        }
    }
    private static int[][] pixels(NativeImage image) {
        int[][] p = new int[image.getHeight()][image.getWidth()];
        for (int y = 0; y < p.length; y++) for (int x = 0; x < p[y].length; x++) p[y][x] = turned(image.getPixelRGBA(x, y));
        return p;
    }
    /** By row in one, brought to the size its faces are laid out for; null when there is nothing. */
    private static int[] flat(int[][] p, int wide, int high) {
        if (p.length < 2) return null;
        int[] out = new int[wide * high];
        for (int y = 0; y < high; y++) for (int x = 0; x < wide; x++) out[y * wide + x] = p[y * p.length / high][x * p[0].length / wide];
        return out;
    }
    /** From ARGB to the order a texture has them in, and back. */
    private static int turned(int c) { return c & 0xff00ff00 | c << 16 & 0xff0000 | c >> 16 & 0xff; }
}
