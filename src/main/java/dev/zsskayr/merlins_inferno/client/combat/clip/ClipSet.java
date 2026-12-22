package dev.zsskayr.merlins_inferno.client.combat.clip;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.annotation.Nullable;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The clips of a GeckoLib animation file, read once into flat arrays and sampled at any tick. GeckoLib's controllers
 * run on a clock of their own and spend a transition before a clip starts; a fight needs the opposite, a clip that is
 * at tick 12 exactly when the server's move is, so the combat renderers sample here and hand GeckoLib only the pose.
 * <p>
 * Times are ticks (a twentieth of a second). Angles and offsets are kept exactly as authored; see {@link Skeleton}.
 */
public final class ClipSet {
    /** Something the clip says at a tick: a footfall, a gust, the instant a fist meets the ground. */
    public record Event(int tick, String name) {
    }

    public static final class Clip {
        public final String name;
        /** Length in ticks. */
        public final float ticks;
        public final boolean loop;
        public final List<Event> events;
        /** Bones this clip keys that the model does not have. */
        public final Set<String> strays;
        private final int[] bones, offsets;
        private final float[][] times, values;

        private Clip(String name, float ticks, boolean loop, List<Event> events, Set<String> strays, int[] bones, int[] offsets,
                     float[][] times, float[][] values) {
            this.name = name;
            this.ticks = ticks;
            this.loop = loop;
            this.events = events;
            this.strays = strays;
            this.bones = bones;
            this.offsets = offsets;
            this.times = times;
            this.values = values;
        }

        /** The tick actually shown for {@code tick}: wrapped round a loop, held at either end otherwise. */
        public float local(float tick) {
            if (this.ticks <= 0) return 0;
            if (this.loop) {
                float wrapped = tick % this.ticks;
                return wrapped < 0 ? wrapped + this.ticks : wrapped;
            }
            return Math.clamp(tick, 0, this.ticks);
        }

        /** Writes this clip's pose at {@code tick} over {@code pose}; channels it does not key are left as they are. */
        public void sample(float tick, float[] pose) {
            float at = local(tick);
            for (int track = 0; track < this.bones.length; track++) {
                float[] time = this.times[track], value = this.values[track];
                int out = this.bones[track] * Skeleton.CHANNELS + this.offsets[track];
                int last = time.length - 1;
                if (at <= time[0] || last == 0) {
                    System.arraycopy(value, 0, pose, out, 3);
                    continue;
                }
                if (at >= time[last]) {
                    System.arraycopy(value, last * 3, pose, out, 3);
                    continue;
                }
                int low = 0, high = last;
                while (high - low > 1) {
                    int mid = (low + high) >>> 1;
                    if (time[mid] <= at) low = mid;
                    else high = mid;
                }
                float f = (at - time[low]) / (time[high] - time[low]);
                for (int axis = 0; axis < 3; axis++) {
                    float a = value[low * 3 + axis];
                    pose[out + axis] = a + (value[high * 3 + axis] - a) * f;
                }
            }
        }

        /** Whether the clip keys this bone at all. */
        public boolean keys(int bone) {
            for (int b : this.bones) if (b == bone) return true;
            return false;
        }

        public boolean says(String event, int tick) {
            for (Event e : this.events) if (e.tick == tick && e.name.equals(event)) return true;
            return false;
        }

        public boolean says(String event) {
            for (Event e : this.events) if (e.name.equals(event)) return true;
            return false;
        }
    }

    private final Map<String, Clip> clips = new LinkedHashMap<>();

    /** Reads {@code animation}, dropping {@code prefix} from every clip's name, for the bones of {@code skeleton}. */
    public static ClipSet read(Reader animation, String prefix, Skeleton skeleton) {
        ClipSet set = new ClipSet();
        JsonObject all = JsonParser.parseReader(animation).getAsJsonObject().getAsJsonObject("animations");
        for (Map.Entry<String, JsonElement> entry : all.entrySet()) {
            String name = entry.getKey().startsWith(prefix) ? entry.getKey().substring(prefix.length()) : entry.getKey();
            set.clips.put(name, clip(name, entry.getValue().getAsJsonObject(), skeleton));
        }
        return set;
    }

    private static int tick(String seconds) {
        return Math.round(Float.parseFloat(seconds) * 20);
    }

    private static Clip clip(String name, JsonObject json, Skeleton skeleton) {
        float ticks = json.has("animation_length") ? json.get("animation_length").getAsFloat() * 20 : 0;
        JsonElement loopValue = json.get("loop");
        boolean loop = loopValue != null && loopValue.isJsonPrimitive() && loopValue.getAsJsonPrimitive().isBoolean() && loopValue.getAsBoolean();
        List<Event> events = new ArrayList<>();
        if (json.has("timeline")) {
            for (Map.Entry<String, JsonElement> at : json.getAsJsonObject("timeline").entrySet()) {
                int tick = tick(at.getKey());
                if (at.getValue().isJsonArray()) {
                    for (JsonElement one : at.getValue().getAsJsonArray()) events.add(new Event(tick, one.getAsString()));
                } else {
                    events.add(new Event(tick, at.getValue().getAsString()));
                }
            }
            events.sort(Comparator.comparingInt(Event::tick));
        }
        List<Integer> bones = new ArrayList<>(), offsets = new ArrayList<>();
        List<float[]> times = new ArrayList<>(), values = new ArrayList<>();
        Set<String> strays = new TreeSet<>();
        if (json.has("bones")) {
            for (Map.Entry<String, JsonElement> bone : json.getAsJsonObject("bones").entrySet()) {
                int index = skeleton.index(bone.getKey());
                if (index < 0) {
                    strays.add(bone.getKey());
                    continue;
                }
                JsonObject channels = bone.getValue().getAsJsonObject();
                for (int channel = 0; channel < 2; channel++) {
                    JsonElement keys = channels.get(channel == 0 ? "rotation" : "position");
                    if (keys == null) continue;
                    float[][] track = track(keys);
                    bones.add(index);
                    offsets.add(channel * 3);
                    times.add(track[0]);
                    values.add(track[1]);
                }
            }
        }
        return new Clip(name, ticks, loop, List.copyOf(events), strays, bones.stream().mapToInt(Integer::intValue).toArray(),
                offsets.stream().mapToInt(Integer::intValue).toArray(), times.toArray(float[][]::new), values.toArray(float[][]::new));
    }

    /** A channel's keyframes as {times, xyz...}, in time order. A channel may also be one bare triple. */
    private static float[][] track(JsonElement keys) {
        if (keys.isJsonArray()) return new float[][] {{0}, triple(keys.getAsJsonArray())};
        JsonObject object = keys.getAsJsonObject();
        int count = object.size();
        Integer[] order = new Integer[count];
        float[] time = new float[count];
        float[][] raw = new float[count][];
        int i = 0;
        for (Map.Entry<String, JsonElement> key : object.entrySet()) {
            time[i] = Float.parseFloat(key.getKey()) * 20;
            JsonElement value = key.getValue();
            // A keyframe written with "pre"/"post" halves reads as the pose it arrives at.
            if (value.isJsonObject()) value = value.getAsJsonObject().has("post") ? value.getAsJsonObject().get("post") : value.getAsJsonObject().get("pre");
            raw[i] = triple(value.getAsJsonArray());
            order[i] = i;
            i++;
        }
        Arrays.sort(order, Comparator.comparingDouble(k -> time[k]));
        float[] times = new float[count], values = new float[count * 3];
        for (int k = 0; k < count; k++) {
            times[k] = time[order[k]];
            System.arraycopy(raw[order[k]], 0, values, k * 3, 3);
        }
        return new float[][] {times, values};
    }

    private static float[] triple(JsonArray array) {
        return new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    @Nullable
    public Clip get(String name) {
        return this.clips.get(name);
    }

    public Set<String> names() {
        return this.clips.keySet();
    }

    /** The whole pose of {@code clip} at {@code tick}: every channel it does not key is at rest. */
    public static void pose(Clip clip, float tick, float[] pose) {
        Arrays.fill(pose, 0);
        clip.sample(tick, pose);
    }
}
