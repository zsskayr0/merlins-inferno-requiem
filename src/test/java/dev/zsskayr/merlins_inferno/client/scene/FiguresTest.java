package dev.zsskayr.merlins_inferno.client.scene;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.CourserBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Figure;
import dev.zsskayr.merlins_inferno.entity.creature.scene.HydeBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.WyvernBreed;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The measures that a server goes by are those of the bodies that are drawn. Run with {@code -Dfigures=} and the path of the data's folder
 * to take them again after a body or a clip has changed; {@code -Dbreed=} for only one folder of them.
 */
class FiguresTest {
    @Test void theServersMeasuresOfTheWyvernsAreThoseOfTheModels() throws Exception { same(Stream.of(WyvernSpecies.values()).map(k -> (Breed) WyvernBreed.of(k)).toList()); }
    @Test void andThoseOfTheHydes() throws Exception { same(List.of(HydeBreed.HYDE)); }
    @Test void andThoseOfTheKrandals() throws Exception { same(List.of(KrandalBreed.KRANDAL)); }

    @Test void andThoseOfTheCoursers() throws Exception { same(List.of(CourserBreed.COURSER)); }

    private static void same(List<Breed> breeds) throws Exception {
        record One(Breed breed, boolean female, int days) {}
        String folder = breeds.getFirst().figures, to = System.getProperty("figures");
        if (to != null && !System.getProperty("breed", folder).equals(folder)) return;
        var all = breeds.stream().flatMap(b -> IntStream.range(0, b.days.length * 2).mapToObj(i -> new One(b, i % 2 == 1, b.days[i / 2]))).toList();
        Map<String, JsonObject> now = new ConcurrentHashMap<>();
        all.parallelStream().forEach(o -> now.put(Figure.key(o.breed, o.female, o.days), Figure.write(Figures.measure(o.breed, o.female, o.days))));
        if (to != null) {
            JsonObject out = new JsonObject();
            for (One o : all) out.add(Figure.key(o.breed, o.female, o.days), now.get(Figure.key(o.breed, o.female, o.days)));
            Path file = Path.of(to, folder, "figures.json");
            Files.createDirectories(file.getParent());
            Files.writeString(file, out + "\n");
            return;
        }
        JsonObject kept;
        try (var in = new InputStreamReader(Objects.requireNonNull(FiguresTest.class.getResourceAsStream("/data/merlins_inferno/" + folder + "/figures.json")), StandardCharsets.UTF_8)) { kept = new Gson().fromJson(in, JsonObject.class); }
        assertEquals(now.keySet(), kept.keySet());
        now.forEach((key, o) -> same(key, o, kept.get(key)));
    }
    private static void same(String at, JsonElement a, JsonElement b) {
        if (a.isJsonObject()) {
            assertEquals(a.getAsJsonObject().keySet(), b.getAsJsonObject().keySet(), at);
            for (var e : a.getAsJsonObject().entrySet()) same(at + " " + e.getKey(), e.getValue(), b.getAsJsonObject().get(e.getKey()));
        } else if (a.isJsonArray()) {
            assertEquals(a.getAsJsonArray().size(), b.getAsJsonArray().size(), at);
            for (int i = 0; i < a.getAsJsonArray().size(); i++) same(at, a.getAsJsonArray().get(i), b.getAsJsonArray().get(i));
        } else assertEquals(a.getAsDouble(), b.getAsDouble(), 1.001, at);
    }
}
