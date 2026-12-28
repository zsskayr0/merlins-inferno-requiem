package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.Oklab;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.Map;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Hyde Fur and Hyde Pelt in the coat of the Hyde they come from. Their models are built of patches, one to a tone, as in the approved
 * previews, merlins_inferno_docs/docs/hyde/fur_item/final and pelt_item/final; the first's to_mod.py writes both models.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class FurPaint {
    /** From the coat's deepest shadow to its lightest hair, three between each of its four and the next. */
    private static final int TONES = 13;
    private static final int KEPT = 256;
    private static final Map<FurColours, int[]> PAINTED = new LinkedHashMap<>(64, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<FurColours, int[]> eldest) { return size() > KEPT; }
    };

    private FurPaint() {}

    @SubscribeEvent static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, patch) -> of(stack.getOrDefault(ModDataComponents.FUR_COLOURS.get(), FurColours.PLAIN), patch), ModItems.HYDE_FUR, ModItems.HYDE_PELT);
    }
    private static synchronized int of(FurColours colours, int patch) {
        int[] all = PAINTED.computeIfAbsent(colours, FurPaint::fur);
        return patch >= 0 && patch < all.length ? all[patch] : -1;
    }

    static int[] fur(FurColours colours) {
        double[][] hair = {Oklab.of(colours.shadow()), Oklab.of(colours.under()), Oklab.of(colours.coat()), Oklab.of(colours.light())};
        int[] out = new int[TONES];
        for (int i = 0; i < TONES; i++) {
            int under = Math.min(i / 4, 2);
            double[] from = hair[under], to = hair[under + 1], mixed = new double[3];
            double much = i / 4.0 - under;
            for (int c = 0; c < 3; c++) mixed[c] = from[c] + (to[c] - from[c]) * much;
            out[i] = CoatPaint.argb(mixed);
        }
        return out;
    }
}
