package dev.zsskayr.merlins_inferno.circe;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.circe.CirceEntity.Act;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** What Circe does lasts exactly as long as the clip that shows it, and every clip moves bones that she has. */
class CirceAssetsTest {
    private static final int BLEND = 4;

    private static JsonObject read(String path) throws Exception {
        try (var in = new InputStreamReader(Objects.requireNonNull(CirceAssetsTest.class.getResourceAsStream("/assets/merlins_inferno/" + path), path), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(in, JsonObject.class);
        }
    }

    @Test
    void actsLastAsLongAsTheirClips() throws Exception {
        JsonObject clips = read("animations/circe.animation.json").getAsJsonObject("animations");
        for (Act act : Act.values()) {
            if (act.clip == null) continue;
            JsonObject clip = clips.getAsJsonObject("animation.circe." + act.clip);
            assertNotNull(clip, act.clip);
            assertEquals(clip.get("animation_length").getAsDouble() * 20 + BLEND, act.length, 1.01, act.clip);
            assertTrue(act.strikes < act.length, act.clip);
        }
        for (String loop : new String[] {"idle", "idle_wild", "walk", "run", "death"}) assertTrue(clips.has("animation.circe." + loop), loop);
    }

    @Test
    void clipsMoveBonesSheHas() throws Exception {
        Set<String> bones = new HashSet<>();
        read("geo/circe.geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones").forEach(bone -> bones.add(bone.getAsJsonObject().get("name").getAsString()));
        assertTrue(bones.contains("head"));
        for (var clip : read("animations/circe.animation.json").getAsJsonObject("animations").entrySet())
            for (String bone : clip.getValue().getAsJsonObject().getAsJsonObject("bones").keySet()) assertTrue(bones.contains(bone), clip.getKey() + ": " + bone);
    }
}
