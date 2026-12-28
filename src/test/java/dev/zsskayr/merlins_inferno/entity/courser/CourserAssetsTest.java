package dev.zsskayr.merlins_inferno.entity.courser;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** All that the Courser is drawn, moved and spoken of with is there. */
class CourserAssetsTest {
    private static JsonObject read(String path) throws IOException {
        try (var in = CourserAssetsTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
    @Test void everyAgeOfEveryBreedHasItsBody() throws IOException {
        for (var kind : CourserKind.values()) for (String sex : new String[]{"male", "female"}) for (var stage : CourserAge.Stage.values()) {
            String path = "/assets/merlins_inferno/geo/courser/" + kind.id() + "_" + sex + "_" + stage.body + ".geo.json";
            assertTrue(read(path).has("minecraft:geometry"), path);
        }
    }
    @Test void everyMoveIsInItsFile() throws IOException {
        String[] sets = {"male", "female", "baby", "child", "teen"};
        for (int set = 0; set < sets.length; set++) {
            var clips = read("/assets/merlins_inferno/animations/courser_" + sets[set] + ".animation.json").getAsJsonObject("animations");
            for (var clip : CourserClip.values()) {
                assertEquals(clips.has(clip.animation()), clip.has(set), sets[set] + " " + clip);
                if (clip.has(set)) assertEquals(clips.getAsJsonObject(clip.animation()).get("animation_length").getAsDouble(), clip.seconds(set), .02, sets[set] + " " + clip);
            }
        }
    }
    @Test void allOfItIsSaidInBothLanguages() throws IOException {
        List<String> keys = new ArrayList<>(List.of("entity.merlins_inferno.courser", "item.merlins_inferno.courser_kibble", "stat.merlins_inferno.courser_attack",
                "stat.merlins_inferno.courser_blow_cost", "message.merlins_inferno.courser.bond", "part.merlins_inferno.courser.breed", "gui.merlins_inferno.mount_hud.leap", "grimmorium.entry.courser"));
        for (var kind : CourserKind.values()) keys.addAll(List.of(kind.translationKey(), kind.breedKey(), "item.merlins_inferno." + kind.id() + "_courser_spawn_egg"));
        for (var part : CourserDye.Part.values()) keys.add("part.merlins_inferno.courser." + part.name().toLowerCase(Locale.ROOT));
        for (var stage : CourserAge.Stage.values()) keys.add("courser_age.merlins_inferno." + stage.name().toLowerCase(Locale.ROOT));
        // and whatever its code tells its rider
        for (String file : new String[]{"CourserEntity", "CourserBehaviour", "CourserEscape"}) {
            var said = Pattern.compile("CourserBehaviour\\.tell\\([^;]*?\"([a-z_]+)\"|return (?:\\w+\\(\\w+\\) \\? )?\"([a-z]+_[a-z_]+|mature)\"").matcher(Files.readString(Path.of("src/main/java/dev/zsskayr/merlins_inferno/entity/courser/" + file + ".java")));
            while (said.find()) keys.add("message.merlins_inferno.courser." + (said.group(1) != null ? said.group(1) : said.group(2)));
        }
        assertTrue(keys.contains("message.merlins_inferno.courser.tamed") && keys.contains("message.merlins_inferno.courser.great_saddle_young"), keys + "");
        for (String language : new String[]{"en_us", "pt_br"}) {
            var words = read("/assets/merlins_inferno/lang/" + language + ".json");
            for (String key : keys) assertTrue(words.has(key), language + " " + key);
        }
    }
}
