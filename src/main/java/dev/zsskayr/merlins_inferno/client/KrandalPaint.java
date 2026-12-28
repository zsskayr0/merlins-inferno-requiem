package dev.zsskayr.merlins_inferno.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye.Part;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * Paints a Krandal's texture in its own colours. The map of its markings, textures/entity/krandal/&lt;coat&gt;_map.png, has
 * two regions laid over one another for every texel: in its upper half the first one (red, 20 each), its shade (green) and
 * how much of the second there is (blue), and in the lower half the second's. How a first coat's colours run from dark to
 * light in each region is in textures/entity/krandal/ramps.json.
 */
public final class KrandalPaint {
    private static final String[] REGIONS = {"hide", "plates", "belly", "webs", "fin", "claws", "marks", "eyes", "teeth", "mouth", "pupil", "glint", "bands"};
    private static final Part[] PARTS = {Part.HIDE, Part.PLATES, Part.BELLY, Part.WEBS, Part.PLATES, Part.CLAWS, Part.FLECKS, Part.EYES, null, null, null, null, Part.BANDS};
    /** What a dye's lights go towards, what its shadows sink into, and an eye's lights. */
    private static final double[] WARM = {1, .93, .8}, COOL = {1, .97, 1.3}, LIGHT = {1, .97, .9};
    private static JsonObject ramps;

    private KrandalPaint() {}

    public static ResourceLocation body(KrandalCoat coat) {
        KrandalVariant first = coat.first();
        String own = "entity/krandal/" + coat.markings.id();
        // the Blight wears the Terracotta's markings, so there is no texture of it whole
        if (first == coat.markings && coat.pigment() == Pigment.OWN) return CoatPaint.at("textures/" + own + ".png");
        return CoatPaint.painted("krandal/" + coat.look(), () -> turned(CoatPaint.read(own + "_map"), paint(CoatPaint.read(own + "_map"), CoatPaint.read(own), firstRamps(), coat), coat.pigment()));
    }
    private static JsonObject firstRamps() {
        if (ramps == null) try (var in = Minecraft.getInstance().getResourceManager().openAsReader(CoatPaint.at("textures/entity/krandal/ramps.json"))) {
            ramps = JsonParser.parseReader(in).getAsJsonObject();
        } catch (IOException e) {
            LogUtils.getLogger().error("No ramps to paint a Krandal with", e);
            ramps = new JsonObject();
        }
        return ramps;
    }

    // ---- the painting itself, on plain ARGB

    static int[][] paint(int[][] map, int[][] own, JsonObject firsts, KrandalCoat coat) {
        double[][][] colours = new double[REGIONS.length][][];
        for (int r = 0; r < REGIONS.length; r++) {
            KrandalDye dye = PARTS[r] == null ? null : coat.shown(PARTS[r]);
            // teeth, mouth and pupils are never dyed, but something dyed may lie over them
            colours[r] = dye == null ? ramp(firsts, coat.markings, REGIONS[r]) : dye.first != null ? ramp(firsts, dye.first, REGIONS[r]) : ramp(dye.colour(PARTS[r]), PARTS[r] == Part.EYES);
        }
        int high = map.length / 2;
        int[][] out = new int[high][map[0].length];
        for (int y = 0; y < high; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x], n = map[y + high][x];
            if (m >>> 24 == 0) continue;
            double under = (m & 255) / 255.0;
            int a = region(m), b = under > 0 ? region(n) : a;
            if (PARTS[a] == null && PARTS[b] == null) {
                out[y][x] = 0xff000000 | own[y][x];
                continue;
            }
            double[] c = colours[a][m >> 8 & 255], d = colours[b][n >> 8 & 255];
            out[y][x] = under == 0 ? CoatPaint.argb(c[0], c[1], c[2])
                    : CoatPaint.argb(c[0] * (1 - under) + d[0] * under, c[1] * (1 - under) + d[1] * under, c[2] * (1 - under) + d[2] * under);
        }
        return out;
    }
    // ---- without melanin, or with nothing else

    /** What each region is; teeth, eyes, mouth and pupils have a rule of their own. */
    private static final Pigment.Part[] IS = {Pigment.Part.BODY, Pigment.Part.MARKS, Pigment.Part.BELLY, Pigment.Part.SKIN, Pigment.Part.SKIN, Pigment.Part.HORN, Pigment.Part.BELLY, null, null, null, null, null, Pigment.Part.MARKS};

    /** A painted texture with its colours gone, or all of it black. */
    static int[][] turned(int[][] map, int[][] painted, Pigment pigment) {
        if (pigment == Pigment.OWN) return painted;
        int high = map.length / 2;
        int[][] out = new int[high][map[0].length];
        for (int y = 0; y < high; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x];
            if (m >>> 24 == 0) continue;
            double under = (m & 255) / 255.0;
            double[] c = Oklab.of(painted[y][x]), a = turned(c, m, pigment);
            if (under > 0) {
                double[] b = turned(c, map[y + high][x], pigment);
                a = new double[]{a[0] + (b[0] - a[0]) * under, a[1] + (b[1] - a[1]) * under, a[2] + (b[2] - a[2]) * under};
            }
            out[y][x] = CoatPaint.argb(a);
        }
        return out;
    }
    private static double[] turned(double[] c, int texel, Pigment pigment) {
        boolean albino = pigment == Pigment.ALBINO;
        double at = (texel >> 8 & 255) / 255.0;
        int region = region(texel);
        return switch (REGIONS[region]) {
            case "teeth", "glint" -> HydePaint.tooth(c, pigment);
            case "eyes" -> albino ? new double[]{.42 + .42 * at, .150 - .05 * at, .050 - .02 * at} : c;
            case "pupil" -> albino ? new double[]{.33, .10, .035} : c;
            case "mouth" -> albino ? new double[]{c[0] * .6 + .42, .055, .020} : new double[]{c[0] * .5 + .02, .010, 0};
            default -> {
                if (albino) yield pigment.of(c, at, IS[region]);
                // the Blight is nearly black as it is: this has to be clearly below it, its belly too
                double base = switch (IS[region]) { case BODY -> .190; case BELLY -> .205; case MARKS -> .165; default -> .180; };
                yield new double[]{base - .055 + .08 * at + .17 * at * at * at, 0, -.003};
            }
        };
    }

    private static int region(int texel) { return Math.min(REGIONS.length - 1, Math.round((texel >> 16 & 255) / 20F)); }

    /** A first coat's own colours in a region, by their shade. */
    private static double[][] ramp(JsonObject firsts, KrandalVariant coat, String region) {
        double[][] ramp = new double[256][3];
        if (!firsts.has(coat.id())) return ramp;
        JsonArray knots = firsts.getAsJsonObject(coat.id()).getAsJsonObject(region).getAsJsonArray("ramp");
        for (int g = 0, j = 0; g < 256; g++) {
            while (j < knots.size() - 2 && g > shade(knots, j + 1)) j++;
            int next = Math.min(j + 1, knots.size() - 1), from = shade(knots, j), to = shade(knots, next);
            double along = to == from ? 0 : Math.clamp((g - from) / (double) (to - from), 0, 1);
            double[] a = colour(knots, j), b = colour(knots, next);
            for (int i = 0; i < 3; i++) ramp[g][i] = a[i] + (b[i] - a[i]) * along;
        }
        return ramp;
    }
    private static int shade(JsonArray knots, int at) { return knots.get(at).getAsJsonArray().get(0).getAsInt(); }
    private static double[] colour(JsonArray knots, int at) { return unit(Integer.parseInt(knots.get(at).getAsJsonArray().get(1).getAsString().toLowerCase(Locale.ROOT), 16)); }

    /** The 256 shades of a dye: itself in the middle. The paler it is, the more of a warm light it takes. */
    private static double[][] ramp(int dye, boolean eyes) {
        double[] c = unit(dye), top = new double[3];
        double light = c[0] * .3 + c[1] * .59 + c[2] * .11, warm = Math.min(1, .4 + .6 * light), most = Math.max(.001, Math.max(c[0], Math.max(c[1], c[2])));
        double much = eyes ? .55 : .55 * Math.min(1, .35 + 1.1 * light);
        for (int i = 0; i < 3; i++) top[i] = eyes ? LIGHT[i] : c[i] / most * (1 - warm) + WARM[i] * warm;
        double[][] ramp = new double[256][3];
        for (int g = 0; g < 256; g++) {
            double s = g / 127.5;
            for (int i = 0; i < 3; i++)
                ramp[g][i] = Math.clamp(s > 1 ? c[i] + (top[i] - c[i]) * much * (s - 1) : c[i] * s * (eyes ? 1 : 1 + (COOL[i] - 1) * (1 - s)), 0, 1);
        }
        return ramp;
    }
    private static double[] unit(int rgb) { return new double[]{(rgb >> 16 & 255) / 255.0, (rgb >> 8 & 255) / 255.0, (rgb & 255) / 255.0}; }
}
