package dev.zsskayr.merlins_inferno.entity.hyde;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Hyde's clips and the pools they are drawn from. {@code clips.json} is written by {@code scripts/hyde/life_motion.py}
 * together with the animations; {@code pools.json} is tuned by hand.
 *
 * <p>An entry has a base weight and a factor for each tag it cares about: a personality, a trait, an age, a stage of
 * friendship, or what is going on ({@code wild, tame, near, tired, ridden, equipped, night}). {@code only} asks for any
 * of its tags, {@code needs} for all of them and {@code not} for none.</p>
 */
public final class HydeLibrary {
    public record Clip(int ticks, boolean loop) {}

    record Entry(String clip, double weight, Map<String, Double> factors, List<String> only, List<String> needs, List<String> not) {
        double weight(Set<String> tags) {
            if (!only.isEmpty() && only.stream().noneMatch(tags::contains) || !tags.containsAll(needs)
                    || not.stream().anyMatch(tags::contains)) return 0;
            double w = weight;
            for (var factor : factors.entrySet()) if (tags.contains(factor.getKey())) w *= factor.getValue();
            return w;
        }
    }

    private static final String FOLDER = "/assets/merlins_inferno/hyde/";
    private static final Map<String, Clip> CLIPS = new LinkedHashMap<>();
    private static final Map<String, List<Entry>> POOLS = new LinkedHashMap<>();

    static {
        for (var clip : read("clips.json").entrySet()) {
            var o = clip.getValue().getAsJsonObject();
            CLIPS.put(clip.getKey(), new Clip(o.get("ticks").getAsInt(), o.get("loop").getAsBoolean()));
        }
        for (var pool : read("pools.json").entrySet()) {
            List<Entry> entries = new ArrayList<>();
            for (var e : pool.getValue().getAsJsonObject().entrySet()) entries.add(entry(e.getKey(), e.getValue().getAsJsonObject()));
            POOLS.put(pool.getKey(), List.copyOf(entries));
        }
    }

    private HydeLibrary() {}

    private static JsonObject read(String file) {
        try (InputStream in = HydeLibrary.class.getResourceAsStream(FOLDER + file)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            throw new IllegalStateException("Hyde's " + file + " cannot be read", e);
        }
    }

    private static Entry entry(String clip, JsonObject o) {
        Map<String, Double> factors = new LinkedHashMap<>();
        for (var field : o.entrySet()) switch (field.getKey()) {
            case "weight", "only", "needs", "not" -> { }
            default -> factors.put(field.getKey(), field.getValue().getAsDouble());
        }
        return new Entry(clip, o.has("weight") ? o.get("weight").getAsDouble() : 1, Map.copyOf(factors),
                tags(o.getAsJsonArray("only")), tags(o.getAsJsonArray("needs")), tags(o.getAsJsonArray("not")));
    }

    private static List<String> tags(JsonArray array) {
        List<String> tags = new ArrayList<>();
        if (array != null) array.forEach(t -> tags.add(t.getAsString()));
        return List.copyOf(tags);
    }

    public static Set<String> clips() { return java.util.Collections.unmodifiableSet(CLIPS.keySet()); }
    public static Set<String> pools() { return java.util.Collections.unmodifiableSet(POOLS.keySet()); }
    public static boolean has(String clip) { return CLIPS.containsKey(clip); }
    public static int ticks(String clip) {
        var c = CLIPS.get(clip);
        return c == null ? 0 : c.ticks();
    }
    public static boolean loops(String clip) {
        var c = CLIPS.get(clip);
        return c != null && c.loop();
    }
    static List<Entry> pool(String name) { return POOLS.getOrDefault(name, List.of()); }

    /** What each clip of a pool is worth to somebody with these tags. Nothing it would never do. */
    public static Map<String, Double> weights(String pool, Set<String> tags) {
        Map<String, Double> weights = new LinkedHashMap<>();
        for (Entry e : pool(pool)) {
            double w = e.weight(tags);
            if (w > 0) weights.put(e.clip(), w);
        }
        return weights;
    }

    /** A clock's factor: how much longer or shorter than usual this one takes. */
    static double pace(String clock, Set<String> tags) {
        return weights(clock, tags).getOrDefault("pace", 1D);
    }
}
