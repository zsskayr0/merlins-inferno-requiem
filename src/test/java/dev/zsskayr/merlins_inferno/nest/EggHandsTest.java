package dev.zsskayr.merlins_inferno.nest;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The weapons that whoever carries an egg cannot strike with are the ones Epic Fight has in both hands, with it or without it. */
class EggHandsTest {
    private static final Path DATA = Path.of("src/main/resources/data/merlins_inferno");
    /** Epic Fight's kinds that take both hands beside anything that is no shield, and our own that does. */
    private static final Set<String> BOTH = Set.of("epicfight:longsword", "epicfight:greatsword", "epicfight:spear", "epicfight:tachi", "merlins_inferno:vigils_sorrow");

    @Test void theListIsWhatEpicFightHas() throws IOException {
        Set<String> listed = new TreeSet<>(), known = new TreeSet<>(), missing = new TreeSet<>();
        read(DATA.resolve("tags/item/two_handed.json")).getAsJsonArray("values").forEach(v -> listed.add(v.getAsString().substring("merlins_inferno:".length())));
        try (var all = Files.list(DATA.resolve("capabilities/weapons"))) {
            for (Path file : all.toList()) {
                String id = file.getFileName().toString().replace(".json", "");
                known.add(id);
                if (BOTH.contains(read(file).get("type").getAsString()) != listed.contains(id)) missing.add(id);
            }
        }
        for (String id : listed) if (!known.contains(id)) missing.add(id);
        assertTrue(missing.isEmpty(), "not alike in the list and in Epic Fight: " + missing);
    }
    private static JsonObject read(Path file) throws IOException { return JsonParser.parseString(Files.readString(file)).getAsJsonObject(); }
}
