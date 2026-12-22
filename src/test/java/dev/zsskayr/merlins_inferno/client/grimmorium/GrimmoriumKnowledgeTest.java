package dev.zsskayr.merlins_inferno.client.grimmorium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryFormat;
import dev.zsskayr.merlins_inferno.grimmorium.knowledge.Knowledge;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class GrimmoriumKnowledgeTest {
    private static Entry read(String path, String json) {
        return EntryFormat.read("merlins_inferno", path, JsonParser.parseString(json).getAsJsonObject());
    }

    @Test void itemsAreTheDefaultWay() {
        Entry e = read("codex/x", "{\"category\": \"materials\", \"icon\": \"merlins_inferno:ebony_bar\"}");
        assertEquals(Entry.Discover.Kind.ITEMS, e.discover().kind());
        assertEquals(List.of(ResourceLocation.parse("merlins_inferno:ebony_bar")), e.discover().ids());
    }

    @Test void creaturesAndPlaces() {
        Entry imp = read("bestiary/imp", "{\"category\": \"creatures\", \"icon\": \"minecraft:stone\", \"discover\": {\"entity\": \"merlins_inferno:imp\"}}");
        assertEquals(new Entry.Discover(Entry.Discover.Kind.ENTITY, List.of(ResourceLocation.parse("merlins_inferno:imp"))), imp.discover());
        Entry place = read("atlas/x", "{\"category\": \"biomes\", \"icon\": \"minecraft:stone\", \"discover\": {\"biome\": [\"merlins_inferno:a\", \"merlins_inferno:b\"]}}");
        assertEquals(2, place.discover().ids().size());
        Entry always = read("teachings/x", "{\"category\": \"lessons\", \"icon\": \"minecraft:stone\", \"discover\": {\"always\": true}}");
        assertEquals(Entry.Discover.ALWAYS, always.discover());
    }

    @Test void badWaysAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> read("codex/x",
                "{\"category\": \"materials\", \"icon\": \"minecraft:stone\", \"discover\": {\"smell\": \"x:y\"}}"));
        assertThrows(IllegalArgumentException.class, () -> read("codex/x",
                "{\"category\": \"materials\", \"icon\": \"minecraft:stone\", \"discover\": {\"entity\": \"x:y\", \"biome\": \"x:z\"}}"));
        assertThrows(IllegalArgumentException.class, () -> read("codex/x",
                "{\"category\": \"bosses\", \"icon\": \"minecraft:stone\"}"));
    }

    private static Knowledge k(Set<String> items, Map<String, Integer> kills, Set<String> seen) {
        return new Knowledge(1, false, items, kills, seen, Set.of(), Set.of(), Set.of(), Set.of(), Map.of());
    }

    @Test void onlyRealNewsIsAnnounced() {
        Knowledge before = k(Set.of("a"), Map.of("imp", 1), Set.of());
        assertFalse(k(Set.of("a"), Map.of("imp", 1), Set.of("imp")).addsTo(before), "a creature only seen is not announced");
        assertTrue(k(Set.of("a", "b"), Map.of("imp", 1), Set.of()).addsTo(before));
        assertTrue(k(Set.of("a"), Map.of("imp", 2), Set.of()).addsTo(before));
        assertTrue(k(Set.of("a"), Map.of("imp", 1), Set.of("imp")).differs(before));
    }
}
