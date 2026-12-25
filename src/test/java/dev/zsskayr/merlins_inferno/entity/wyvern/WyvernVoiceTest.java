package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WyvernVoiceTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");

    @Test void everythingItSpeaksWithIsAClipOrAGesture() {
        for (var species : WyvernSpecies.values()) {
            Set<String> known = new HashSet<>();
            for (int i = 0; i < species.library.clips(); i++) known.add(species.library.clip(i).name());
            for (int i = 0; i < species.library.gestures(); i++) known.add(species.library.gesture(i).name());
            for (String name : WyvernVoice.names()) assertTrue(known.contains(name), species + " " + name);
        }
    }
    @Test void everySoundHasItsFilesInMonoAndItsSubtitles() throws IOException {
        JsonObject sounds = read("sounds.json"), en = read("lang/en_us.json"), pt = read("lang/pt_br.json");
        Set<String> used = new HashSet<>();
        for (var entry : sounds.entrySet()) {
            if (!entry.getKey().startsWith("entity.wyvern.")) continue;
            String subtitle = entry.getValue().getAsJsonObject().get("subtitle").getAsString();
            assertTrue(en.has(subtitle) && pt.has(subtitle), subtitle);
            for (var file : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                Path ogg = ASSETS.resolve("sounds/" + (file.isJsonObject() ? file.getAsJsonObject().get("name") : file).getAsString().replace("merlins_inferno:", "") + ".ogg");
                byte[] head = Files.readAllBytes(ogg);
                assertEquals("vorbis", new String(head, 29, 6, StandardCharsets.US_ASCII), ogg.toString());
                assertEquals(1, head[39], ogg + " must be mono, or it has no place in the world");
                used.add(ogg.getFileName().toString());
            }
        }
        try (var files = Files.list(ASSETS.resolve("sounds/entity/wyvern"))) { assertEquals(files.count(), used.size()); }
    }
    @Test void theFireCatchesRoarsAndGoesOutInTheSameTake() throws IOException {
        JsonObject sounds = read("sounds.json");
        for (String breath : new String[]{"fire", "boreal_frost", "verdant_gas"}) {
            int takes = sounds.getAsJsonObject("entity.wyvern." + breath).getAsJsonArray("sounds").size();
            for (String part : new String[]{"_start", "_end"}) assertEquals(takes, sounds.getAsJsonObject("entity.wyvern." + breath + part).getAsJsonArray("sounds").size());
        }
    }
    private static JsonObject read(String file) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject(); }
}
