package dev.zsskayr.merlins_inferno.client;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;

/**
 * Copies the active shader's vanilla grass material IDs to the mod's grasses, so that they sway and light like it. Snowy wild
 * grass takes those of sugar cane, a plant that stands still: swaying, it would pull its snow away from the snow beside it. The
 * wild flora sways with the short grass, corner by corner as {@link FloraWind} says. Without it flowers would come off their stems,
 * so then all but lavender, which grows whole from the ground, stand still too.
 */
public final class IrisGrassAliases {
    /** One-block grass, two-block grass. */
    private static final String[][] GRASSES = {
            {"merlins_inferno:pink_grass", "merlins_inferno:tall_pink_grass"},
            {"merlins_inferno:wild_grass:snow=0", "merlins_inferno:tall_wild_grass:snow=0"}};
    private static final String[] SNOWY = {"merlins_inferno:wild_grass", "merlins_inferno:tall_wild_grass"};
    private static final String FLOWERS = "merlins_inferno:wildflowers", SWAYING = FLOWERS + ":species=wild_lavender";
    private static final String[] STILL = {FLOWERS + ":species=wild_daisies", FLOWERS + ":species=marsh_iris", FLOWERS + ":species=snowdrop",
            FLOWERS + ":species=briar_rose", "merlins_inferno:tall_wildflowers", "merlins_inferno:wild_fern", "merlins_inferno:reeds",
            "merlins_inferno:wild_shrub", "merlins_inferno:deathbell", "merlins_inferno:queens_veil",
            "merlins_inferno:edenweed_bush", "merlins_inferno:hanging_verdant_vine"};

    /** The river flora, and the vanilla plant that each one moves like. */
    private static final String[][] WATER_PLANTS = {{"merlins_inferno:river_weed", "minecraft:seagrass"},
            {"merlins_inferno:tall_river_weed", "minecraft:tall_seagrass"}, {"merlins_inferno:water_lily", "minecraft:lily_pad"}};

    private IrisGrassAliases() {}

    public static void add(Int2ObjectLinkedOpenHashMap<List<?>> blocks) {
        try {
            // Kept reflective so Iris remains entirely optional for the mod and its build.
            Class<?> entry = Class.forName("net.irisshaders.iris.shaderpack.materialmap.BlockEntry");
            Method parse = entry.getMethod("parse", String.class);
            Object shortGrass = parse.invoke(null, "minecraft:short_grass");
            Object tallLower = parse.invoke(null, "minecraft:tall_grass:half=lower");
            Object tallUpper = parse.invoke(null, "minecraft:tall_grass:half=upper");
            Object tallAny = parse.invoke(null, "minecraft:tall_grass");
            for (String[] grass : GRASSES) {
                Object low = parse.invoke(null, grass[0]);
                Object lower = parse.invoke(null, grass[1] + ":half=lower");
                Object upper = parse.invoke(null, grass[1] + ":half=upper");

                // Respect a shaderpack that already provides its own mappings.
                boolean hasLow = contains(blocks, low);
                boolean hasLower = contains(blocks, lower);
                boolean hasUpper = contains(blocks, upper);
                for (var group : blocks.int2ObjectEntrySet()) {
                    List<?> vanilla = group.getValue();
                    List<Object> additions = new ArrayList<>(3);
                    if (!hasLow && vanilla.contains(shortGrass)) additions.add(low);
                    if (!hasLower && (vanilla.contains(tallLower) || vanilla.contains(tallAny))) additions.add(lower);
                    if (!hasUpper && (vanilla.contains(tallUpper) || vanilla.contains(tallAny))) additions.add(upper);
                    if (!additions.isEmpty()) {
                        List<Object> merged = new ArrayList<>(vanilla);
                        merged.addAll(additions);
                        blocks.put(group.getIntKey(), List.copyOf(merged));
                    }
                }
            }
            Object cane = parse.invoke(null, "minecraft:sugar_cane");
            List<Object> still = new ArrayList<>();
            for (String grass : SNOWY) {
                if (contains(blocks, parse.invoke(null, grass))) continue;
                for (int snow = 1; snow <= 4; snow++) still.add(parse.invoke(null, grass + ":snow=" + snow));
            }
            boolean ownFlowers = contains(blocks, parse.invoke(null, FLOWERS));
            boolean wind = FloraWind.ready();
            List<Object> moving = new ArrayList<>();
            for (String plant : STILL) {
                Object own = parse.invoke(null, plant);
                if (!contains(blocks, own) && !(ownFlowers && plant.startsWith(FLOWERS))) (wind ? moving : still).add(own);
            }
            Object swaying = parse.invoke(null, SWAYING);
            if (!ownFlowers && !contains(blocks, swaying)) moving.add(swaying);
            join(blocks, shortGrass, moving);
            join(blocks, cane, still);
            for (String[] plant : WATER_PLANTS) {
                Object own = parse.invoke(null, plant[0]);
                if (!contains(blocks, own)) join(blocks, parse.invoke(null, plant[1]), List.of(own));
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not alias the mod grasses in Iris shader materials", e);
        }
    }

    /** Adds the entries to every group that holds the given plant. */
    private static void join(Int2ObjectLinkedOpenHashMap<List<?>> blocks, Object plant, List<?> entries) {
        for (var group : blocks.int2ObjectEntrySet()) {
            if (entries.isEmpty() || !group.getValue().contains(plant)) continue;
            List<Object> merged = new ArrayList<>(group.getValue());
            merged.addAll(entries);
            blocks.put(group.getIntKey(), List.copyOf(merged));
        }
    }

    private static boolean contains(Int2ObjectLinkedOpenHashMap<List<?>> blocks, Object wanted) {
        for (List<?> group : blocks.values()) {
            if (group.contains(wanted)) return true;
        }
        return false;
    }
}
