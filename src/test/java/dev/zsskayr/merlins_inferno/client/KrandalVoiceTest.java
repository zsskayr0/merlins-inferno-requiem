package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KrandalVoiceTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");

    @Test void itSpeaksWithinTheClip() {
        for (var cue : KrandalVoice.CUES.entrySet()) {
            assertTrue(cue.getValue().after() >= 0, cue.getKey().name());
            assertTrue(cue.getValue().after() < cue.getKey().ticks || cue.getKey().loops(), cue.getKey().name());
            assertTrue(cue.getValue().again() == 0 || cue.getKey().loops(), cue.getKey().name());
        }
        assertEquals(KrandalClip.BITE.cue - 2, KrandalVoice.CUES.get(KrandalClip.BITE).after());
    }
    @Test void itsBodyIsHeardWithinTheClip() {
        for (var noise : KrandalVoice.NOISES.entrySet()) assertTrue(noise.getValue().after() >= 0 && noise.getValue().after() < noise.getKey().ticks, noise.getKey().name());
        for (KrandalClip clip : KrandalClip.values()) if (KrandalVoice.beats(clip) > 0) assertTrue(clip.loops() && clip.stride != 0, clip.name());
    }
    @Test void theSmallerTheHigher() {
        assertEquals(1, KrandalAge.voice(1), 1e-6);
        assertTrue(KrandalAge.voice(.2) > 1.5 && KrandalAge.voice(.01) <= 1.8F);
        assertEquals(.85F, KrandalAge.voice(5), 1e-6);
    }
    @Test void everySoundHasItsFilesInMonoAndItsSubtitles() throws IOException {
        JsonObject sounds = read("sounds.json"), en = read("lang/en_us.json"), pt = read("lang/pt_br.json");
        Set<String> used = new HashSet<>();
        for (var entry : sounds.entrySet()) {
            if (!entry.getKey().startsWith("entity.krandal.")) continue;
            String subtitle = entry.getValue().getAsJsonObject().get("subtitle").getAsString();
            assertTrue(en.has(subtitle) && pt.has(subtitle), subtitle);
            for (var file : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                Path ogg = ASSETS.resolve("sounds/" + file.getAsString().replace("merlins_inferno:", "") + ".ogg");
                byte[] head = Files.readAllBytes(ogg);
                assertEquals("vorbis", new String(head, 29, 6, StandardCharsets.US_ASCII), ogg.toString());
                assertEquals(1, head[39], ogg + " must be mono, or it has no place in the world");
                used.add(ogg.getFileName().toString());
            }
        }
        try (var files = Files.list(ASSETS.resolve("sounds/entity/krandal"))) { assertEquals(files.count(), used.size()); }
    }
    private static JsonObject read(String file) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject(); }
}
