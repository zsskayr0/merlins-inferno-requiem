package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CharmVoiceTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");
    private static final List<String> THINGS = List.of("ember_flask", "gale_fan", "moss_mantle", "winter_orb", "verdant_vine");

    @Test void everySoundOfTheItemsHasItsFilesInMonoAndItsSubtitles() throws IOException {
        JsonObject sounds = read("sounds.json"), en = read("lang/en_us.json"), pt = read("lang/pt_br.json");
        Set<String> used = new HashSet<>();
        int events = 0;
        for (var entry : sounds.entrySet()) {
            String id = entry.getKey();
            if (!id.equals("charm.temper") && THINGS.stream().noneMatch(thing -> id.startsWith("item." + thing + "."))) continue;
            events++;
            JsonObject sound = entry.getValue().getAsJsonObject();
            // the middle and the end of a breath go with its start
            if (!id.endsWith(".breath") && !id.endsWith("_end")) {
                String subtitle = sound.get("subtitle").getAsString();
                assertTrue(en.has(subtitle) && pt.has(subtitle), subtitle);
            }
            for (var file : sound.getAsJsonArray("sounds")) {
                Path ogg = ASSETS.resolve("sounds/" + file.getAsString().replace("merlins_inferno:", "") + ".ogg");
                byte[] head = Files.readAllBytes(ogg);
                assertEquals("vorbis", new String(head, 29, 6, StandardCharsets.US_ASCII), ogg.toString());
                assertEquals(1, head[39], ogg + " must be mono, or it has no place in the world");
                used.add(ogg.toString());
            }
        }
        // three of them are breaths, with a start and an end besides
        assertEquals(26 + 2 * 3, events);
        int files = 0;
        for (String thing : List.of("ember_flask", "gale_fan", "moss_mantle", "winter_orb", "verdant_vine", "charm"))
            try (var list = Files.list(ASSETS.resolve("sounds/item/" + thing))) { files += (int) list.count(); }
        assertEquals(files, used.size());
    }
    private static JsonObject read(String file) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject(); }
}
