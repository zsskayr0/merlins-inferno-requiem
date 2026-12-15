package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HydeHabitatTest {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("merlins_inferno", "test");

    @Test
    void theShippedFileParsesToTheDefaults() throws Exception {
        try (var in = HydeHabitatTest.class.getResourceAsStream("/data/merlins_inferno/hyde_habitat/oblivion.json")) {
            assertNotNull(in, "data/merlins_inferno/hyde_habitat/oblivion.json is on the classpath");
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            var parsed = HydeHabitat.parse(ID, json);
            var d = HydeHabitat.DEFAULT;
            assertEquals(d.dimensions(), parsed.dimensions());
            assertEquals(d.biomeTag(), parsed.biomeTag());
            assertEquals(d.surfaces(), parsed.surfaces());
            assertArrayEquals(d.socialWeights(), parsed.socialWeights());
            assertArrayEquals(d.phenotypeWeights(), parsed.phenotypeWeights());
            assertEquals(d.minCircle(), parsed.minCircle());
            assertEquals(d.recolonizeCooldown(), parsed.recolonizeCooldown());
            assertEquals(d.territoryRadius(), parsed.territoryRadius());
            assertEquals(d.gestation(), parsed.gestation());
            assertEquals(d.maxResidents(), parsed.maxResidents());
        }
    }

    @Test
    void anEmptyFileIsTheDefault() {
        var parsed = HydeHabitat.parse(ID, new JsonObject());
        assertEquals(ID, parsed.id());
        assertEquals(HydeHabitat.DEFAULT.dimensions(), parsed.dimensions());
        assertEquals(HydeHabitat.DEFAULT.wildMaturity(), parsed.wildMaturity());
    }

    @Test
    void oldFilesWithFourWeightsStillParse() {
        var h = HydeHabitat.parse(ID, JsonParser.parseString("""
                {"groups": {"social_weights": {"solitary_adult": 9, "pack": 3}}}""").getAsJsonObject());
        assertEquals(HydeSocial.values().length, h.socialWeights().length);
        assertEquals(9, h.socialWeights()[HydeSocial.SOLITARY_ADULT.ordinal()]);
        assertEquals(3, h.socialWeights()[HydeSocial.PACK.ordinal()]);
    }

    @Test
    void overridesReachEveryGroup() {
        var json = JsonParser.parseString("""
                {
                  "dimensions": ["minecraft:the_nether"],
                  "biomes": ["#minecraft:is_nether", "minecraft:basalt_deltas"],
                  "min_circle": 3,
                  "wanderers": {"chance": 0.1},
                  "groups": {"social_weights": {"breeding_pair": 0}, "phenotype_weights": {"quartz": 5}},
                  "territory": {"recolonize_cooldown": 100},
                  "life": {"max_residents": 5},
                  "hunting": {"chase_ticks": 60}
                }""").getAsJsonObject();
        var h = HydeHabitat.parse(ID, json);
        assertTrue(h.dimensions().contains(ResourceLocation.withDefaultNamespace("the_nether")));
        assertEquals(ResourceLocation.withDefaultNamespace("is_nether"), h.biomeTag().location());
        assertTrue(h.biomeIds().contains(ResourceLocation.withDefaultNamespace("basalt_deltas")));
        assertEquals(3, h.minCircle());
        assertEquals(.1F, h.wandererChance());
        assertEquals(0, h.socialWeights()[HydeSocial.BREEDING_PAIR.ordinal()]);
        assertEquals(40, h.socialWeights()[HydeSocial.FAMILY.ordinal()], "unnamed weights keep the default");
        assertEquals(5, h.phenotypeWeights()[HydePhenotype.fromId("quartz").ordinal()]);
        assertEquals(100, h.recolonizeCooldown());
        assertEquals(5, h.maxResidents());
        assertEquals(60, h.chaseTicks());
        assertArrayEquals(new int[] {0, 0, 25, 20, 40, 15}, HydeHabitat.DEFAULT.socialWeights(), "parsing never edits the default");
    }

    @Test
    void denGroupsAreNeverAlone() {
        var random = RandomSource.create(5);
        var d = HydeHabitat.DEFAULT;
        int animals = 0, n = 20_000;
        for (int i = 0; i < n; i++) {
            var social = d.rollSocial(random);
            int size = social.members(random, d.twinChance()).size();
            assertTrue(size >= 2 && size <= 4, social + " has " + size);
            animals += size;
        }
        assertTrue(animals / (double) n > 2.7, "a den holds about three on average, not " + animals / (double) n);
        assertEquals(3, HydeEcology.capacity("rock_shelter_small", d), "a small den holds three");
        assertEquals(4, HydeEcology.capacity("cavern_large", d));
        assertEquals(4, HydeEcology.capacity("range", d));
    }

    @Test
    void coatsAreEvenByDefaultAndFollowWeights() {
        var random = RandomSource.create(11);
        var even = new EnumMap<HydePhenotype, Integer>(HydePhenotype.class);
        int n = 30_000;
        for (int i = 0; i < n; i++) even.merge(HydeHabitat.DEFAULT.rollPhenotype(random), 1, Integer::sum);
        for (HydePhenotype p : HydePhenotype.values()) {
            assertEquals(1.0 / HydePhenotype.values().length, even.getOrDefault(p, 0) / (double) n, .015, p.id());
        }
        var json = JsonParser.parseString("{\"groups\":{\"phenotype_weights\":{\"basalt\":0,\"quartz\":0}}}").getAsJsonObject();
        var onlyOne = HydeHabitat.parse(ID, json);
        for (int i = 0; i < 200; i++) {
            var coat = onlyOne.rollPhenotype(random);
            assertNotEquals(HydePhenotype.fromId("basalt"), coat);
            assertNotEquals(HydePhenotype.fromId("quartz"), coat);
        }
    }

    @Test
    void cubsMostlyTakeAParentsCoat() {
        var random = RandomSource.create(5);
        var basalt = HydePhenotype.fromId("basalt");
        var quartz = HydePhenotype.fromId("quartz");
        int inherited = 0, n = 10_000;
        for (int i = 0; i < n; i++) {
            var coat = HydeHabitat.DEFAULT.cubPhenotype(basalt, quartz, random);
            if (coat == basalt || coat == quartz) inherited++;
        }
        // 90% inherit outright, and two thirds of the rest roll a parent's coat anyway.
        assertEquals(.9 + .1 * 2 / 3.0, inherited / (double) n, .015);
    }
}
