package dev.zsskayr.merlins_inferno.client;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;

/**
 * Gives the Witchlight light sources the shader material ID of a vanilla (or well-known modded) "twin" whose light the active
 * pack colours green. Shaders only colour blocks their block.properties names; ours are not named there.
 *
 * <p>Twins, first match wins:
 * <ol>
 * <li>Copper torch: a soft, whitish mint light (about (0.65, 1, 0.77) in Photon and Complementary), close to the Witchlight
 * flame #65C99A and about half as strong as the saturated greens; Complementary only lights its green flame pixels. The block
 * is newer than 1.21.1 but the packs still name it, and the ID group is all that matters here.</li>
 * <li>A lit green candle, only when the pack gives it its own ID (Complementary does, with a green light that just brightens
 * the block). Packs that lump all candles together (Photon) give them one warm colour, so it is skipped there.</li>
 * <li>Simply Light's green illuminant (Photon's per-colour modded IDs; saturated, hence late).</li>
 * <li>Verdant froglight: green in nearly every pack, but some make the whole block emissive, hence after the candle.</li>
 * <li>Soul torch, then torch: at least a light ID when the pack has no green one.</li>
 * </ol>
 * Blocks the pack already maps itself are left alone.
 */
public final class IrisLightAliases {
    private IrisLightAliases() {}

    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    private static final String GREEN_CANDLE = "minecraft:green_candle:lit=true";
    private static final String[] TWINS = {"minecraft:copper_torch", GREEN_CANDLE, "simplylight:illuminant_green_block_on",
            "minecraft:verdant_froglight", "minecraft:soul_torch", "minecraft:torch"};
    /** Any of these sharing the green candle's ID means the pack does not colour candles individually. */
    private static final String[] OTHER_CANDLES = {"minecraft:candle:lit=true", "minecraft:red_candle:lit=true",
            "minecraft:white_candle:lit=true", "minecraft:blue_candle:lit=true"};

    private static final String[] WITCHLIGHT_LIGHTS = {
            "merlins_inferno:witchlight_torch:lit=true",
            "merlins_inferno:witchlight_wall_torch:lit=true",
            "merlins_inferno:witchlight_lantern:lit=true",
            "merlins_inferno:witchlight_fire",
            "merlins_inferno:witchlight_campfire:lit=true",
            "merlins_inferno:witchlight_brazier:lit=true",
            "merlins_inferno:witchlight_candelabrum:lit=true",
            "merlins_inferno:witchlight_candle:lit=true",
    };

    public static void add(Int2ObjectLinkedOpenHashMap<List<?>> blocks) {
        try {
            // Reflective so Iris stays entirely optional for the mod and its build.
            Method parse = Class.forName("net.irisshaders.iris.shaderpack.materialmap.BlockEntry").getMethod("parse", String.class);

            int twinId = -1;
            String chosen = null;
            for (String twin : TWINS) {
                chosen = twin;
                twinId = idOf(blocks, parse.invoke(null, twin));
                if (twinId != -1 && twin.equals(GREEN_CANDLE) && sharesCandles(blocks.get(twinId), parse)) twinId = -1;
                if (twinId != -1) break;
            }
            if (twinId == -1) {
                LOGGER.info("Witchlight lights: the shader pack maps no green light twin; left unmapped");
                return;
            }
            LOGGER.info("Witchlight lights use shader block ID {} (twin {})", twinId, chosen);

            List<Object> additions = new ArrayList<>(WITCHLIGHT_LIGHTS.length);
            for (String light : WITCHLIGHT_LIGHTS) {
                Object entry = parse.invoke(null, light);
                if (idOf(blocks, entry) == -1) additions.add(entry);
            }
            if (additions.isEmpty()) return;
            List<Object> merged = new ArrayList<>(blocks.get(twinId));
            merged.addAll(additions);
            blocks.put(twinId, List.copyOf(merged));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not alias Witchlight lights in Iris shader materials", e);
        }
    }

    /** Photon and Complementary use their own item IDs for hand colour, even when Iris supplies RGB. */
    public static Object2IntMap<Object> withItemAliases(Object2IntMap<Object> items) {
        if (items.isEmpty()) return items;
        try {
            var id = Class.forName("net.irisshaders.iris.shaderpack.materialmap.NamespacedId")
                    .getConstructor(String.class, String.class);
            for (String green : List.of("copper_torch", "verdant_froglight")) {
                Object twin = id.newInstance("minecraft", green);
                if (!items.containsKey(twin)) continue;
                Object lantern = id.newInstance(Merlins_inferno.MODID, "witchlight_lantern");
                Object torch = id.newInstance(Merlins_inferno.MODID, "witchlight_torch");
                if (items.containsKey(lantern) && items.containsKey(torch)) return items;
                var merged = new Object2IntOpenHashMap<>(items);
                merged.defaultReturnValue(items.defaultReturnValue());
                merged.putIfAbsent(lantern, items.getInt(twin));
                merged.putIfAbsent(torch, items.getInt(twin));
                return Object2IntMaps.unmodifiable(merged);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("Could not map Witchlight hand lighting in Iris", e);
        }
        return items;
    }

    private static boolean sharesCandles(List<?> group, Method parse) throws ReflectiveOperationException {
        for (String other : OTHER_CANDLES) {
            if (group.contains(parse.invoke(null, other))) return true;
        }
        return false;
    }

    private static int idOf(Int2ObjectLinkedOpenHashMap<List<?>> blocks, Object wanted) {
        for (var group : blocks.int2ObjectEntrySet()) {
            if (group.getValue().contains(wanted)) return group.getIntKey();
        }
        return -1;
    }
}
