package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VineHangTest {
    @Test
    void itsEndIsOverHeadAndInReach() {
        Set<Integer> lengths = new TreeSet<>();
        for (int free = 0; free < 20; free++) {
            for (int i = 0; i <= 100; i++) {
                int length = VineHang.length(free, i / 100F);
                if (free < VineHang.LOW || free > VineHang.HIGH) {
                    assertEquals(0, length);
                    continue;
                }
                int under = free - length;
                assertTrue(length >= 1 && under >= VineHang.CLEAR && under <= VineHang.REACH, free + " free, " + length + " long");
                lengths.add(length);
            }
        }
        assertEquals(Set.of(1, 2, 3, 4), lengths);
    }

    /** Only the grove has it, before the grass, which must stay the last of its step. */
    @Test
    void onlyTheGroveGrowsIt() throws Exception {
        String vine = "merlins_inferno:evergarden/hanging_verdant_vine";
        Path worldgen = Path.of("src/main/resources/data/merlins_inferno/worldgen");
        List<String> with = new ArrayList<>();
        try (var biomes = Files.walk(worldgen.resolve("biome"))) {
            for (Path file : biomes.filter(p -> p.toString().endsWith(".json")).toList()) if (Files.readString(file).contains(vine)) with.add(file.getFileName().toString());
        }
        assertEquals(List.of("emerald_grove.json"), with);
        List<String> step = new ArrayList<>();
        JsonParser.parseString(Files.readString(worldgen.resolve("biome/emerald_grove.json"))).getAsJsonObject().getAsJsonArray("features").get(9).getAsJsonArray().forEach(e -> step.add(e.getAsString()));
        assertEquals(step.size() - 2, step.indexOf(vine));
        assertEquals("merlins_inferno:evergarden/wild_grass", step.getLast());
        for (String kind : List.of("configured_feature", "placed_feature")) assertTrue(Files.exists(worldgen.resolve(kind + "/evergarden/hanging_verdant_vine.json")));
    }
}
