package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLibrary;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class HydeVoiceTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");

    @Test void everythingItSpeaksToIsAClip() {
        for (String name : HydeVoice.names()) assertTrue(HydeLibrary.has(name), name);
        for (String gait : HydeVoice.BEATS.keySet()) assertTrue(HydeLibrary.has(gait), gait);
    }
    @Test void itStepsInEveryStyleOfItsGaits() {
        assertEquals("walk", HydeVoice.gait("walk_prowl"));
        assertEquals("sprint", HydeVoice.gait("dry_sprint"));
        assertEquals("child_run", HydeVoice.gait("child_run"));
        for (String clip : new String[]{"idle", "sleep_side", "swim", "jump_run", "drift_left", "glide"}) assertNull(HydeVoice.gait(clip), clip);
        assertEquals(1, HydeVoice.strides("trot_heavy"));
        assertEquals(2, HydeVoice.strides("run_loose"));
        assertEquals(3, HydeVoice.strides("dry_sprint"));
    }
    @Test void itIsHeardTwiceAStrideAtAWalkAndOnceAtARun() {
        for (double step : new double[]{.02, .07, .19, .4}) {
            double at = 0;
            int heard = 0;
            while (at < 100) heard += HydeVoice.falls(HydeVoice.BEATS.get("walk"), at, at += step);
            assertEquals(200, heard, 2, "at " + step);
        }
    }
    @Test void itPantsAsOftenAsItsJawsOpen() {
        for (var pant : HydeVoice.PANTS.entrySet()) for (double rate : new double[]{1, 1.7}) {
            String clip = pant.getKey();
            int length = HydeLibrary.ticks(clip), turns = HydeLibrary.loops(clip) ? 10 : 1, heard = 0;
            for (double at = -4 * rate; at < turns * length; at += rate) if (HydeVoice.reached(clip, at, at + rate, 2, pant.getValue().at())) heard++;
            assertEquals(turns * pant.getValue().at().length, heard, 1, clip + " at " + rate);
        }
    }
    @Test void itsMembraneSnapsOnceAGlide() {
        var rough = new HydeVoice.Membrane();
        int heard = 0;
        for (int tick = 0; tick < 400; tick++) if (rough.opens(tick % 10 < 6)) heard++;
        assertEquals(1, heard, "in and out of it over rough ground");
        var short_ = new HydeVoice.Membrane();
        for (int tick = 0; tick < 400; tick++) assertFalse(short_.opens(tick % 10 < 3), "never long enough to be a glide");
        var glides = new HydeVoice.Membrane();
        heard = 0;
        for (int tick = 0; tick < 300; tick++) if (glides.opens(tick % 100 < 50)) heard++;
        assertEquals(3, heard, "three glides apart");
    }
    @Test void everySoundHasItsFilesInMonoAndItsSubtitles() throws IOException {
        JsonObject sounds = read("sounds.json"), en = read("lang/en_us.json"), pt = read("lang/pt_br.json");
        Set<String> used = new HashSet<>();
        for (var entry : sounds.entrySet()) {
            if (!entry.getKey().startsWith("entity.hyde.")) continue;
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
        try (var files = Files.list(ASSETS.resolve("sounds/entity/hyde"))) { assertEquals(files.count(), used.size()); }
    }
    private static JsonObject read(String file) throws IOException { return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject(); }
}
