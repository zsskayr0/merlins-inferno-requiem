package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeMaterial;
import java.util.List;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.Tickable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * Paints upgraded Circle 2 armour in the colours of the animal it is made of. The map of each metal and material,
 * textures/entity/armor_upgrade/&lt;metal&gt;_&lt;material&gt;.png, has the metal's own texture above and that of the new pieces below;
 * it tells for every texel its place in the material's palette, from 1, and 0 where the metal shows. Maps and models are written by
 * merlins_inferno_docs/docs/armor_upgrades/to_mod/to_mod.py.
 */
final class UpgradePaint {
    /** Half of an upgraded texture. */
    static final int SIDE = 128;
    /** How long each frame of a metal's moving light lasts, in ticks, as its .mcmeta has it. */
    private static final int FRAME = 3;

    private UpgradePaint() {}

    static ResourceLocation model(String metal, UpgradeMaterial material) { return CoatPaint.at("geo/armor_upgrade/" + metal + "_" + material.id() + ".geo.json"); }

    static ResourceLocation texture(String metal, ArmorUpgrade upgrade) {
        return CoatPaint.painted(name(metal, upgrade), () -> paint(own(metal), map(metal, upgrade), palette(upgrade.material(), upgrade.shown())));
    }
    /** What of it shines in the dark, the metal's own light with it, or null for nothing. {@code light}: the metal's, in frames one under the other. */
    @Nullable static ResourceLocation glow(String metal, @Nullable String light, ArmorUpgrade upgrade) {
        if (light == null && embers(upgrade.material()).isEmpty()) return null;
        return CoatPaint.kept(name(metal, upgrade) + "/glow", () -> {
            int[][][] frames = glow(light == null ? null : CoatPaint.read(light), map(metal, upgrade), upgrade.material(), palette(upgrade.material(), upgrade.shown()));
            return frames.length == 1 ? new DynamicTexture(CoatPaint.image(frames[0])) : new Moving(frames);
        });
    }
    private static String name(String metal, ArmorUpgrade upgrade) {
        StringBuilder name = new StringBuilder("armor_upgrade/").append(metal).append('_').append(upgrade.material().id());
        for (int colour : upgrade.shown()) name.append('/').append(Integer.toHexString(colour & 0xffffff));
        return name.toString();
    }
    private static int[][] own(String metal) { return CoatPaint.read("entity/" + metal + "_armour"); }
    private static int[][] map(String metal, ArmorUpgrade upgrade) { return CoatPaint.read("entity/armor_upgrade/" + metal + "_" + upgrade.material().id()); }

    // ---- the painting itself, on plain ARGB

    static int[][] paint(int[][] own, int[][] map, int[] palette) {
        int[][] out = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int at = map[y][x] & 255;
            out[y][x] = at > 0 ? y < SIDE ? own[y][x] & 0xff000000 | palette[at - 1] & 0xffffff : palette[at - 1] : y < SIDE ? own[y][x] : 0;
        }
        return out;
    }
    /** The metal's light goes out where something lies on it. */
    static int[][][] glow(@Nullable int[][] light, int[][] map, UpgradeMaterial material, int[] palette) {
        String letters = letters(material), embers = embers(material);
        int[][][] frames = new int[light == null ? 1 : light.length / SIDE][map.length][map[0].length];
        for (int f = 0; f < frames.length; f++) for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int at = map[y][x] & 255;
            if (at == 0) frames[f][y][x] = light == null || y >= SIDE ? 0 : light[f * SIDE + y][x];
            else if (embers.indexOf(letters.charAt(at - 1)) >= 0) frames[f][y][x] = palette[at - 1];
        }
        return frames;
    }

    /** The parts of a material's palette, in the order of its maps: digits and u to X are its body and wings, the rest its edges, horns, claws and light. */
    static String letters(UpgradeMaterial material) {
        return switch (material) {
            case SOLSTICE -> "01234vwWkKeEhHiI";
            case BOREAL -> "01234vwWkghHiIacCEe";
            case TEMPEST -> "01234vwWkqpPeE";
            case VERDANT -> "01234uvwWXklmMhHi";
            case KRANDAL -> "01234uvwWXkrghi";
            case HYDE -> "01234vwWkeEghHiI";
        };
    }
    /** Which of those shine: the Solstice's embers and the Tempest's sparks. */
    private static String embers(UpgradeMaterial material) { return material == UpgradeMaterial.SOLSTICE || material == UpgradeMaterial.TEMPEST ? "eE" : ""; }

    /** All of it in the animal's own colours, but fire, sparks and ice. */
    static int[] palette(UpgradeMaterial material, List<Integer> colours) {
        int[] c = colours.stream().mapToInt(Integer::intValue).toArray();
        return switch (material) {
            case SOLSTICE -> joined(warm(c[0]), middle(warm(c[1])), deep(c[0], .1), deep(c[0], .16), 0xE8641A, 0xFFC04A,
                    tone(c[0], -.2, .6), tone(c[0], .1, .6), tone(c[0], .28, .6), tone(c[0], .46, .6));
            case BOREAL -> {
                double[] light = {.42, .64, .84, 1.04, 1.26};
                yield joined(ramp(c[0], 1, light, -4, 2, 12), middle(ramp(c[1], 1, light, -4, 2, 12)),
                        deep(c[0], .1), tone(c[0], .08, .6), tone(c[0], .3, .6), tone(c[0], .45, .6), tone(c[0], .58, .6), tone(c[0], .7, .6),
                        0x5D86A3, 0x8FB4C8, 0xBCD6E0, 0xEEF7F8, 0xBCD6E0);
            }
            case TEMPEST -> {
                double[] light = {.4, .62, .84, 1.06, 1.32};
                yield joined(ramp(c[0], 1, light, 4, -1, 6), middle(ramp(c[1], 1, light, 4, -1, 6)), deep(c[0], .1), tone(c[1], .16, .8), tone(c[1], .34, .8), tone(c[1], .54, .8), 0x3C8CF0, 0x9BE6FF);
            }
            case VERDANT -> {
                double[] light = {.42, .64, .86, 1.08, 1.32};
                yield joined(ramp(c[0], 1, light, -2, 3, 5), ramp(c[1], 1, light, -2, 3, 5), deep(c[0], .1), tone(c[0], .1, 1), tone(c[0], .24, 1), tone(c[0], .4, 1),
                        tone(c[1], .3, .6), tone(c[1], .48, .6), tone(c[1], .64, .6));
            }
            case KRANDAL -> { // its plates are raised to where their relief can be told
                double[] light = {.42, .64, .86, 1.08, 1.34};
                yield joined(ramp(c[0], 1.15, light, -1, 1, 6), ramp(c[1], Math.min(1.6, 98 / Math.max(1, luminance(c[1]))), light, -1, 1, 6), deep(c[0], .1), tone(c[0], -.25, 1), tone(c[0], .2, .8), tone(c[0], .36, .8), tone(c[0], .54, .8));
            }
            case HYDE -> joined(new int[]{mixed(c[0], .5, c[1], .5), c[1], mixed(c[1], .55, c[2], .45), c[2], mixed(c[2], .6, c[3], .4)},
                    new int[]{mixed(c[4], .8, 0, 0), mixed(c[4], .95, 0, 0), mixed(c[4], 1.05, 0, 0)}, deep(c[2], .1), tone(c[2], -.4, 1), tone(c[2], -.2, 1),
                    tone(c[2], -.35, .8), tone(c[2], -.1, .8), tone(c[2], .12, .8), tone(c[2], .3, .8), tone(c[2], .46, .8));
        };
    }
    private static int[] joined(int[] first, int[] second, int... own) {
        int[] all = new int[first.length + second.length + own.length];
        int at = 0;
        for (int[] part : new int[][]{first, second, own}) for (int c : part) all[at++] = 0xff000000 | c;
        return all;
    }
    private static int[] middle(int[] ramp) { return new int[]{ramp[1], ramp[2], ramp[3]}; }
    /** The outline: nearly black, and still of that colour. */
    private static int deep(int rgb, double least) {
        double[] c = Oklab.of(rgb);
        return CoatPaint.argb(new double[]{least + .3 * c[0], c[1] * .7, c[2] * .7});
    }
    /** That colour some way to white, or below 0 to black, as {@code pure} as it is or less. */
    private static int tone(int rgb, double way, double pure) {
        double[] c = Oklab.of(rgb);
        return CoatPaint.argb(new double[]{way > 0 ? c[0] + (1 - c[0]) * way : c[0] * (1 + way), c[1] * pure, c[2] * pure});
    }
    /** A colour from its shadow to its light; the shadows lean to a hue of the species, and the lights away from it. */
    private static int[] ramp(int rgb, double up, double[] light, double r, double g, double b) {
        int[] tones = new int[light.length];
        for (int i = 0; i < tones.length; i++) {
            double k = light[i], lean = (1 - k) * 1.4;
            tones[i] = packed(red(rgb) * up * k + r * lean, green(rgb) * up * k + g * lean, blue(rgb) * up * k + b * lean);
        }
        return tones;
    }
    /** The Solstice's: violet shadows, lights as of fire. */
    private static int[] warm(int rgb) {
        double[] light = {.42, .66, .88, 1.1, 1.38};
        int[] tones = new int[light.length];
        double lift = luminance(rgb) < 60 ? 6 : 0;
        for (int i = 0; i < tones.length; i++) {
            double k = light[i], cold = Math.max(0, 1 - k) * 1.6, warm = Math.max(0, k - 1) * 2;
            tones[i] = packed(red(rgb) * k + 10 * cold + 22 * warm + lift, green(rgb) * k + 2 * cold + 16 * warm + lift, blue(rgb) * k + 14 * cold + 4 * warm + lift);
        }
        return tones;
    }
    private static int mixed(int a, double of, int b, double and) { return packed(red(a) * of + red(b) * and, green(a) * of + green(b) * and, blue(a) * of + blue(b) * and); }
    private static double luminance(int c) { return red(c) * .3 + green(c) * .59 + blue(c) * .11; }
    private static int red(int c) { return c >> 16 & 255; }
    private static int green(int c) { return c >> 8 & 255; }
    private static int blue(int c) { return c & 255; }
    private static int packed(double r, double g, double b) { return part(r) << 16 | part(g) << 8 | part(b); }
    private static int part(double v) { return (int) Mth.clamp(v, 0, 255); }

    /** A light that moves from one frame to the next. It rests while nobody sees it. */
    private static final class Moving extends DynamicTexture implements Tickable {
        private final int[][][] frames;
        private int ticks, seen;

        Moving(int[][][] frames) {
            super(CoatPaint.image(frames[0]));
            this.frames = frames;
        }
        @Override public int getId() {
            seen = ticks;
            return super.getId();
        }
        @Override public void tick() {
            if (++ticks - seen > 5) return;
            if (RenderSystem.isOnRenderThread()) show();
            else RenderSystem.recordRenderCall(this::show);
        }
        private void show() {
            NativeImage image = getPixels();
            if (image == null) return;
            int last = seen;
            int[][] from = frames[ticks / FRAME % frames.length], to = frames[(ticks / FRAME + 1) % frames.length];
            float part = ticks % FRAME / (float) FRAME;
            for (int y = 0; y < SIDE; y++) for (int x = 0; x < from[y].length; x++) if (from[y][x] != 0) {
                int a = from[y][x], b = to[y][x];
                image.setPixelRGBA(x, y, CoatPaint.turned(a & 0xff000000 | (int) Mth.lerp(part, red(a), red(b)) << 16 | (int) Mth.lerp(part, green(a), green(b)) << 8 | (int) Mth.lerp(part, blue(a), blue(b))));
            }
            upload();
            seen = last; // to upload it is not to see it
        }
    }
}
