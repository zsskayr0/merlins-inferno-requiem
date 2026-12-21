package dev.zsskayr.merlins_inferno.compat.epicfight.vigil;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Vigil's Sorrow's Epic Fight clips held to what VigilAnimations registers, without a client: every clip exists and
 * parses as Epic Fight reads it, attacks carry their root motion (Coord) first, every joint keys matching time and matrix
 * counts, and each attack's hit window ends inside its clip.
 */
class VigilClipsTest {
    static final Path DIR = Path.of("src/main/resources/assets/merlins_inferno/animmodels/animations/biped/vigils_sorrow");
    static final Set<String> LIVING = Set.of("idle", "walk", "run", "sneak", "kneel", "jump", "fall", "guard", "guard_hit",
            "parry1", "parry2", "vigil_charge");
    /** Attack clip -> the latest time its window or recovery reaches, as registered in VigilAnimations. */
    static final Map<String, Float> ATTACKS = Map.of("auto1", 0.55F, "auto2", 0.58F, "auto3", 0.78F, "auto4", 0.60F,
            "auto5", 1.00F, "dash", 0.72F, "low", 0.58F, "riposte", 0.56F, "vigil_release", 1.40F);
    /** The twin style's attacks, in twin/. */
    static final Map<String, Float> TWIN_ATTACKS = Map.of("twin/auto1", 0.55F, "twin/auto2", 0.58F, "twin/auto3", 0.80F,
            "twin/auto4", 0.92F, "twin/auto5", 0.98F, "twin/dash", 0.62F, "twin/vigil_release", 1.40F);
    static final Set<String> JOINTS = Set.of("Root", "Thigh_R", "Leg_R", "Knee_R", "Thigh_L", "Leg_L", "Knee_L", "Torso", "Chest",
            "Head", "Shoulder_R", "Arm_R", "Hand_R", "Elbow_R", "Tool_R", "Shoulder_L", "Arm_L", "Hand_L", "Elbow_L", "Tool_L");

    static JsonArray read(String clip) throws IOException {
        Path file = DIR.resolve(clip + ".json");
        assertTrue(Files.exists(file), "Missing clip " + file);
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("animation");
        }
    }

    static float length(JsonArray joints) {
        float max = 0;
        for (JsonElement j : joints) {
            JsonArray t = j.getAsJsonObject().getAsJsonArray("time");
            max = Math.max(max, t.get(t.size() - 1).getAsFloat());
        }
        return max;
    }

    static void wellFormed(String clip, JsonArray joints) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (JsonElement e : joints) {
            JsonObject j = e.getAsJsonObject();
            String name = j.get("name").getAsString();
            JsonArray time = j.getAsJsonArray("time"), transform = j.getAsJsonArray("transform");
            assertEquals(time.size(), transform.size(), clip + "/" + name + ": time and transform counts differ");
            float prev = -1;
            for (int i = 0; i < time.size(); i++) {
                float t = time.get(i).getAsFloat();
                assertTrue(t > prev, clip + "/" + name + ": times not increasing");
                prev = t;
                assertEquals(16, transform.get(i).getAsJsonArray().size(), clip + "/" + name + ": not a 4x4 matrix");
            }
            seen.add(name);
        }
        assertTrue(seen.containsAll(JOINTS), clip + ": joints missing");
    }

    @Test
    void livingAndGuardClips() throws IOException {
        for (String base : LIVING) {
            for (String clip : new String[] {base, "twin/" + base}) {
                JsonArray joints = read(clip);
                wellFormed(clip, joints);
                assertNotEquals("Coord", joints.get(0).getAsJsonObject().get("name").getAsString(), clip + " should not move the player");
            }
        }
    }

    @Test
    void attacksCarryRootMotionAndFitTheirWindows() throws IOException {
        Map<String, Float> all = new java.util.HashMap<>(ATTACKS);
        all.putAll(TWIN_ATTACKS);
        for (Map.Entry<String, Float> e : all.entrySet()) {
            JsonArray joints = read(e.getKey());
            wellFormed(e.getKey(), joints);
            assertEquals("Coord", joints.get(0).getAsJsonObject().get("name").getAsString(), e.getKey() + " needs Coord first");
            assertTrue(length(joints) >= e.getValue(), e.getKey() + " ends before its recovery");
        }
        // the air attack keeps Epic Fight's no-root-motion air slash
        for (String clip : new String[] {"air", "twin/air"}) {
            JsonArray air = read(clip);
            wellFormed(clip, air);
            assertTrue(length(air) >= 0.48F, clip + " ends before its recovery");
        }
    }

    @Test
    void trailsSitInsideTheirClips() throws IOException {
        java.util.Set<String> all = new java.util.HashSet<>(ATTACKS.keySet());
        all.addAll(TWIN_ATTACKS.keySet());
        for (String clip : all) {
            int slash = clip.lastIndexOf('/');
            Path data = DIR.resolve(clip.substring(0, slash + 1) + "data/" + clip.substring(slash + 1) + ".json");
            assertTrue(Files.exists(data), "No trail for " + clip);
            float len = length(read(clip));
            try (Reader r = Files.newBufferedReader(data, StandardCharsets.UTF_8)) {
                for (JsonElement t : JsonParser.parseReader(r).getAsJsonObject().getAsJsonArray("trail_effects")) {
                    float end = t.getAsJsonObject().get("end_time").getAsFloat();
                    assertTrue(end <= len, clip + ": trail ends after the clip");
                }
            }
        }
    }
}
