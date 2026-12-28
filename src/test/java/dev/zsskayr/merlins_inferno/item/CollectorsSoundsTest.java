package dev.zsskayr.merlins_inferno.item;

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

class CollectorsSoundsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");

    @Test void everySoundOfLensAndGlassesHasItsFilesInMonoAndItsSubtitles() throws IOException {
        JsonObject en = read("lang/en_us.json"), pt = read("lang/pt_br.json");
        String registered = Files.readString(Path.of("src/main/java/dev/zsskayr/merlins_inferno/registry/ModSounds.java"));
        Set<String> used = new HashSet<>();
        for (var entry : read("sounds.json").entrySet()) {
            if (!entry.getKey().startsWith("item.collectors_lens.") && !entry.getKey().startsWith("item.collectors_glasses.")) continue;
            assertTrue(registered.contains("\"" + entry.getKey() + "\""), entry.getKey());
            JsonObject sound = entry.getValue().getAsJsonObject();
            String subtitle = sound.get("subtitle").getAsString();
            assertTrue(en.has(subtitle) && pt.has(subtitle), subtitle);
            for (var file : sound.getAsJsonArray("sounds")) {
                Path ogg = ASSETS.resolve("sounds/" + (file.isJsonObject() ? file.getAsJsonObject().get("name") : file).getAsString().replace("merlins_inferno:", "") + ".ogg");
                byte[] head = Files.readAllBytes(ogg);
                assertEquals("vorbis", new String(head, 29, 6, StandardCharsets.US_ASCII), ogg.toString());
                assertEquals(1, head[39], ogg + " must be mono, or it has no place in the world");
                used.add(ogg.toString());
            }
        }
        int files = 0;
        for (String thing : List.of("collectors_lens", "collectors_glasses"))
            try (var list = Files.list(ASSETS.resolve("sounds/item/" + thing))) { files += (int) list.count(); }
        assertEquals(files, used.size());
        assertTrue(files > 0);
    }
    private static JsonObject read(String file) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject(); }
}
