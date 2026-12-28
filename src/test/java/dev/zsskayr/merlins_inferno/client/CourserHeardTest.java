package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.courser.CourserClip;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CourserHeardTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");

    @Test void aLoopIsHeardAsOftenAsItGoesRound() {
        assertEquals(20, heard(10, .137, 0, .5));
        assertEquals(10, heard(10, .11, 0));
        assertEquals(1, heard(1, .0263, .26));
    }
    private static int heard(int rounds, double step, double... at) {
        int n = 0;
        double before = -1e-6;
        while (before < rounds - 1e-9) {
            double now = Math.min(before + step, rounds - 1e-6);
            n += CourserHeard.passed(before, now, at);
            if (now >= rounds - 1e-6) break;
            before = now;
        }
        return n;
    }
    @Test void aRunIsHeardOnceAStrideAndTheGapLetsEveryOneOfThemThrough() {
        for (CourserClip clip : new CourserClip[]{CourserClip.RUN, CourserClip.SPRINT}) {
            assertEquals(1, CourserHeard.HEARD.get(clip).at().length);
            assertTrue(clip.seconds(0) * 20 >= CourserHeard.GAP);
        }
    }
    @Test void itIsHeardWithinTheClip() {
        for (var map : java.util.List.of(CourserHeard.HEARD, CourserHeard.FEET)) for (var one : map.entrySet()) for (double at : one.getValue().at()) assertTrue(at >= 0 && at < 1, one.getKey().name());
        assertTrue(CourserHeard.CALLS > 0 && CourserHeard.CALLS < 1);
    }
    @Test void noTwoFootfallsComeCloserThanTheGap() {
        for (var one : CourserHeard.FEET.entrySet()) assertTrue(one.getKey().seconds(0) * 20 / one.getValue().at().length >= CourserHeard.GAP, one.getKey().name());
    }
    @Test void everySoundHasItsFilesInMonoAndItsSubtitles() throws IOException {
        JsonObject sounds = read("sounds.json"), en = read("lang/en_us.json"), pt = read("lang/pt_br.json");
        Set<String> used = new HashSet<>();
        for (var entry : sounds.entrySet()) {
            if (!entry.getKey().startsWith("entity.courser.")) continue;
            String subtitle = entry.getValue().getAsJsonObject().get("subtitle").getAsString();
            assertTrue(en.has(subtitle) && pt.has(subtitle), subtitle);
            for (var file : entry.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                String name = file.isJsonObject() ? file.getAsJsonObject().get("name").getAsString() : file.getAsString();
                Path ogg = ASSETS.resolve("sounds/" + name.replace("merlins_inferno:", "") + ".ogg");
                byte[] head = Files.readAllBytes(ogg);
                assertEquals("vorbis", new String(head, 29, 6, StandardCharsets.US_ASCII), ogg.toString());
                assertEquals(1, head[39], ogg + " must be mono, or it has no place in the world");
                used.add(ogg.getFileName().toString());
            }
        }
        try (var files = Files.list(ASSETS.resolve("sounds/entity/courser"))) { assertEquals(files.count(), used.size()); }
    }
    private static JsonObject read(String file) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject(); }
}
