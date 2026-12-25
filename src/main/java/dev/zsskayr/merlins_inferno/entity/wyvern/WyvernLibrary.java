package dev.zsskayr.merlins_inferno.entity.wyvern;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A species' animations as both sides know them: how long each clip lasts, how fast it walks, what it answers to and how
 * the choice among variations leans on the mood. The keyframes themselves are the client's (WyvernModel).
 */
public final class WyvernLibrary {
    /**
     * {@code speed} in blocks a second at the clip's own rate. With a {@code from} it is held: from there to its end it goes
     * round until it is let go. {@code spin} is how far it turns round in one go, in degrees; {@code go} and {@code up} are how fast
     * and how high it is all along it, thirty to the second and in the model's own units, null when it stays where it is.
     */
    public record Clip(String name, int index, double seconds, boolean loop, double speed, String face, double from, double spin, float[] go, float[] up) {
        static double at(float[] track, double t) {
            double x = Math.clamp(t * 30, 0, track.length - 1);
            int i = Math.min(track.length - 2, (int) x);
            return track[i] + (track[i + 1] - track[i]) * (x - i);
        }
        public boolean held() { return from > 0; }
        public int ticks() { return (int) Math.ceil(seconds * 20); }
    }
    private record Choice(String name, double weight, Map<String, Double> moods) {}

    private final Map<String, Clip> clips = new HashMap<>(), gestures = new HashMap<>();
    private final List<Clip> clipList = new ArrayList<>(), gestureList = new ArrayList<>();
    private final Map<String, List<Choice>> pools = new HashMap<>();
    private final Map<String, Map<String, Double>> weights = new HashMap<>();
    private final Set<String> joins = new java.util.HashSet<>();
    private final WingCover his, hers;

    static WyvernLibrary load(String species) {
        try (var in = new InputStreamReader(Objects.requireNonNull(WyvernLibrary.class.getResourceAsStream(
                "/data/merlins_inferno/wyvern/" + species + ".json")), StandardCharsets.UTF_8)) {
            return new WyvernLibrary(new Gson().fromJson(in, JsonObject.class));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private WyvernLibrary(JsonObject json) {
        read(json.getAsJsonObject("clips"), clips, clipList);
        read(json.getAsJsonObject("gestures"), gestures, gestureList);
        for (var pool : json.getAsJsonObject("pools").entrySet()) {
            List<Choice> choices = new ArrayList<>();
            Map<String, Double> plain = new LinkedHashMap<>();
            for (var c : pool.getValue().getAsJsonObject().entrySet()) {
                Map<String, Double> moods = new LinkedHashMap<>();
                double weight = 0;
                for (var m : c.getValue().getAsJsonObject().entrySet()) {
                    if (m.getKey().equals("weight")) weight = m.getValue().getAsDouble();
                    else moods.put(m.getKey(), m.getValue().getAsDouble());
                }
                choices.add(new Choice(c.getKey(), weight, moods));
                plain.put(c.getKey(), weight);
            }
            pools.put(pool.getKey(), choices);
            weights.put(pool.getKey(), plain);
        }
        for (var join : json.getAsJsonArray("joins")) joins.add(join.getAsString());
        JsonObject shield = json.getAsJsonObject("shield");
        his = WingCover.of(shield.getAsJsonObject("male"));
        hers = WingCover.of(shield.getAsJsonObject("female"));
    }
    private static float[] track(JsonObject o, String key) {
        if (!o.has(key)) return null;
        var a = o.getAsJsonArray(key);
        float[] out = new float[a.size()];
        for (int i = 0; i < out.length; i++) out[i] = a.get(i).getAsFloat();
        return out;
    }
    private static void read(JsonObject json, Map<String, Clip> byName, List<Clip> list) {
        for (var e : json.entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            Clip clip = new Clip(e.getKey(), list.size(), o.get("len").getAsDouble(), o.get("loop").getAsBoolean(),
                    o.has("speed") ? o.get("speed").getAsDouble() : 0, o.get("face").getAsString(),
                    o.has("from") ? o.get("from").getAsDouble() : 0, o.has("spin") ? o.get("spin").getAsDouble() : 0, track(o, "go"), track(o, "up"));
            byName.put(e.getKey(), clip);
            list.add(clip);
        }
    }

    /** The wing it holds over somebody. */
    WingCover cover(boolean female) { return female ? hers : his; }
    public Clip clip(String name) { return Objects.requireNonNull(clips.get(name), name); }
    public Clip clip(int index) { return clipList.get(Math.clamp(index, 0, clipList.size() - 1)); }
    public Clip gesture(String name) { return Objects.requireNonNull(gestures.get(name), name); }
    public Clip gesture(int index) { return gestureList.get(Math.clamp(index, 0, gestureList.size() - 1)); }
    public int clips() { return clipList.size(); }
    public int gestures() { return gestureList.size(); }
    public Map<String, Double> weights(String pool) { return Objects.requireNonNull(weights.get(pool), pool); }
    public Set<String> pool(String pool) { return weights(pool).keySet(); }
    public Set<String> pools() { return pools.keySet(); }
    /** The end of one is the beginning of the other: they need no blending. */
    public boolean joined(String from, String to) { return joins.contains(from + ">" + to); }

    /** One of a pool, leaning on the moods named. A choice of weight 0 comes up only in a mood of its own. */
    public String pick(String pool, double roll, Set<String> moods) {
        List<Choice> choices = Objects.requireNonNull(pools.get(pool), pool);
        double[] w = new double[choices.size()];
        double sum = 0;
        for (int i = 0; i < w.length; i++) {
            Choice c = choices.get(i);
            boolean called = false;
            double factor = 1;
            for (var m : c.moods.entrySet()) if (moods.contains(m.getKey())) {
                called = true;
                factor *= m.getValue();
            }
            sum += w[i] = (c.weight > 0 ? c.weight : called ? 1 : 0) * factor;
        }
        double x = roll * sum;
        for (int i = 0; i < w.length; i++) if (w[i] > 0 && (x -= w[i]) < 0) return choices.get(i).name;
        return choices.getFirst().name;
    }
}
