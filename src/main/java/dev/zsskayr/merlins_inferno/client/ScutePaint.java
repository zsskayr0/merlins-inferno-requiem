package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * A Krandal Scute and its shield in the colours of the Krandal they come from. The scute's model is built of patches, one to a
 * tone; the shield's texture is painted by textures/entity/krandal_scute_shield_map.png, where red is what a texel is of (1
 * hide, 2 plates, 0 neither) and green how much of the other's colour lies on it. As in the approved preview,
 * merlins_inferno_docs/docs/krandal/scute_colours/final, whose to_mod.py writes the model and the map.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class ScutePaint {
    private static final String SHIELD = "entity/krandal_scute_shield";
    /** How light the shield's own hide and plates are in the middle. */
    private static final double[] MIDDLE = {0.21554, 0.17112};
    /** The scute's patches: from outline to brightest, those of the plates and then those of the hide. What each keeps of the light, what is added to it, and what is kept of the colour. */
    private static final double[][] PLATES = {{.45, 0, .8}, {.70, 0, 1}, {.92, 0, 1}, {1, .08, 1}, {1, .19, .9}}, HIDE = {{.52, 0, .85}, {.72, 0, 1}, {.92, 0, 1}, {1, .09, 1}};

    private static final int KEPT = 256;
    private static final Map<ScuteColours, int[]> PAINTED = new LinkedHashMap<>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<ScuteColours, int[]> eldest) { return size() > KEPT; }
    };

    private ScutePaint() {}

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, patch) -> of(stack.getOrDefault(ModDataComponents.SCUTE_COLOURS.get(), ScuteColours.PLAIN), patch), ModItems.KRANDAL_SCUTE);
    }
    private static synchronized int of(ScuteColours colours, int patch) {
        int[] all = PAINTED.computeIfAbsent(colours, ScutePaint::scute);
        return patch >= 0 && patch < all.length ? all[patch] : -1;
    }
    /** The texture of that shield; the mod's own for one that keeps no colours. */
    static ResourceLocation shield(ItemStack stack) {
        ScuteColours colours = stack.get(ModDataComponents.SCUTE_COLOURS.get());
        if (colours == null) return CoatPaint.at("textures/" + SHIELD + ".png");
        return CoatPaint.painted("krandal_shield/%06x_%06x".formatted(colours.hide() & 0xFFFFFF, colours.plates() & 0xFFFFFF),
                () -> shield(CoatPaint.read(SHIELD), CoatPaint.read(SHIELD + "_map"), colours));
    }

    // ---- the painting itself, on plain ARGB

    static int[] scute(ScuteColours colours) {
        double[] plates = lifted(colours.plates()), hide = lifted(colours.hide());
        // too alike to be told apart: the hide steps away
        if (Math.abs(hide[0] - plates[0]) < .07 && Math.hypot(hide[1] - plates[1], hide[2] - plates[2]) < .05) hide[0] = plates[0] > .45 ? plates[0] - .10 : plates[0] + .08;
        int[] out = new int[PLATES.length + HIDE.length];
        for (int i = 0; i < out.length; i++) {
            double[] c = i < PLATES.length ? plates : hide, tone = i < PLATES.length ? PLATES[i] : HIDE[i - PLATES.length];
            out[i] = CoatPaint.argb(new double[]{Math.min(.96, c[0] * tone[0] + tone[1]), c[1] * tone[2], c[2] * tone[2]});
        }
        return out;
    }
    /** The darkest are lifted, or nothing of the relief would be seen. */
    private static double[] lifted(int rgb) {
        double[] c = Oklab.of(rgb);
        c[0] = Math.min(.74, Math.max(c[0], .75 * c[0] + .15));
        return c;
    }

    static int[][] shield(int[][] own, int[][] map, ScuteColours colours) {
        double[][] dyes = {Oklab.of(colours.hide()), Oklab.of(colours.plates())};
        int[][] out = new int[own.length][];
        for (int y = 0; y < own.length; y++) {
            out[y] = own[y].clone();
            for (int x = 0; x < out[y].length && y < map.length && x < map[y].length; x++) {
                int part = (map[y][x] >> 16 & 255) - 1;
                if (part < 0 || part > 1) continue;
                double[] dye = dyes[part], over = dyes[1 - part];
                double much = (map[y][x] >> 8 & 255) / 255.0, light = dye[0] + (over[0] - dye[0]) * much, least = Math.max(light, .2);
                // what is as light as the middle takes the colour, the rest keeps its distance from it
                double to = Math.clamp(least * Math.pow(Math.max(Oklab.of(own[y][x])[0], .03) / MIDDLE[part], .8), 0, .95), strong = Math.clamp(to / least, .25, 1.15);
                out[y][x] = CoatPaint.argb(new double[]{to, (dye[1] + (over[1] - dye[1]) * much) * strong, (dye[2] + (over[2] - dye[2]) * much) * strong});
            }
        }
        return out;
    }
}
