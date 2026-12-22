package dev.zsskayr.merlins_inferno.entity.cinder;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import com.google.gson.Gson;

/**
 * What the Cinder does, as opposed to how it moves. {@link CinderBody} owns locomotion: the path, the
 * swimming and crawling waves, the depth, the ground. This layer plays authored action clips over it
 * (rearing into the cobra stance, winding up and striking, the jaw, the jolt of a hit, the death roll)
 * from {@code cinder.gestures.json}, each fading in and out so a change of action never pops.
 *
 * <p>A clip is a few channels of keyframed values; the body turns each channel into a deformation of the
 * spine it is already laying along its path. Everything here is a pure function of time, so a render frame
 * between two ticks samples exactly in between, and the server's hurtboxes see the same pose.
 */
public final class CinderGestures {
    /** The deformations a clip can drive; see the JSON's notes for units. */
    public enum Channel { LIFT, COIL, RIPPLE, ROLL, DROOP, HEAD_PITCH, JAW }

    record Clip(String name, double length, boolean loop, double in, double out, boolean sync, boolean additive,
                Map<Channel, double[][]> channels) {
        double value(Channel channel, double t) {
            double[][] keys = channels.get(channel);
            if (keys == null) return 0;
            if (loop) t = ((t % length) + length) % length;
            return sample(keys, t);
        }
    }

    private record Json(Map<String, JsonClip> clips) {}
    private record JsonClip(double length, boolean loop, double in, double out, boolean sync, boolean additive,
                            Map<String, double[][]> channels) {}

    private static final Map<String, Clip> CLIPS = load();

    private static Map<String, Clip> load() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(CinderGestures.class.getResourceAsStream(
                "/assets/merlins_inferno/cinder/cinder.gestures.json")), StandardCharsets.UTF_8)) {
            Json json = new Gson().fromJson(reader, Json.class);
            Map<String, Clip> clips = new java.util.HashMap<>();
            json.clips().forEach((name, c) -> {
                Map<Channel, double[][]> channels = new EnumMap<>(Channel.class);
                c.channels().forEach((key, keys) -> {
                    for (int i = 1; i < keys.length; i++)
                        if (keys[i][0] <= keys[i - 1][0]) throw new IllegalStateException(name + "." + key + ": keys out of order");
                    channels.put(Channel.valueOf(key.toUpperCase(java.util.Locale.ROOT)), keys);
                });
                if (c.length() <= 0) throw new IllegalStateException(name + ": no length");
                clips.put(name, new Clip(name, c.length(), c.loop(), c.in(), c.out(), c.sync(), c.additive(), channels));
            });
            for (String needed : List.of("rest", "slump", "cobra", "rise", "land_strike", "leap", "dash", "hurt", "death"))
                if (!clips.containsKey(needed)) throw new IllegalStateException("Missing Cinder gesture " + needed);
            return clips;
        } catch (Exception e) { throw new IllegalStateException("Cannot load Cinder gestures", e); }
    }

    static Clip clip(String name) { return CLIPS.get(name); }

    /** Which clip an action plays, or null for plain locomotion (swimming). */
    static String clipFor(CinderBody.State state) {
        return switch (state.action()) {
            case DEATH -> "death";
            case HURT -> "hurt";
            case LAND_ATTACK -> "land_strike";
            case LEAP -> "leap";
            case DASH -> "dash";
            case RISE -> state.onLand() ? state.alert() ? "rise" : "rest" : null;
            case LAND_IDLE -> state.onLand() ? state.alert() ? "cobra" : "rest" : null;
            case COOLING -> state.onLand() ? state.alert() ? "cobra" : "slump" : null;
            case SWIM, FAST -> null;
        };
    }

    /** One clip as it plays: when it started (for its keys), when it appeared and when it was let go (for its fades). */
    private static final class Playing {
        final Clip clip;
        final double start, appeared;
        double released = Double.NaN;
        Playing(Clip clip, double start, double appeared) { this.clip = clip; this.start = start; this.appeared = appeared; }

        double weight(double t) {
            double w = clip.in <= 0 ? 1 : smooth((t - appeared) / clip.in);
            if (!Double.isNaN(released)) w *= clip.out <= 0 ? 0 : 1 - smooth((t - released) / clip.out);
            return w;
        }
        boolean gone(double t) { return !Double.isNaN(released) && t >= released + clip.out; }
    }

    private final List<Playing> playing = new ArrayList<>();
    private String base, overlay;
    private long overlayStart = Long.MIN_VALUE;

    /** Starts and lets go of clips as the action changes. Call once a tick. */
    public void tick(CinderBody.State state) {
        double now = state.gameTime();
        String wanted = clipFor(state);
        Clip clip = wanted == null ? null : clip(wanted);
        long actionStart = Math.round(state.gameTime() - state.age());
        if (clip != null && clip.additive) {
            // Plays over whatever stance is held; a new action of the same kind restarts it.
            if (!wanted.equals(overlay) || overlayStart != actionStart) {
                release(overlay, now);
                playing.add(new Playing(clip, actionStart, now));
                overlay = wanted;
                overlayStart = actionStart;
            }
        } else {
            if (overlay != null) { overlay = null; } // The overlay finishes its own keys and fades on release below.
            if (!Objects.equals(wanted, base) || clip != null && clip.sync && startOf(base) != actionStart) {
                release(base, now);
                if (clip != null) playing.add(new Playing(clip, clip.sync ? actionStart : now, now));
                base = wanted;
            }
        }
        // An additive clip that ran its course lets itself go.
        for (Playing p : playing)
            if (p.clip.additive && Double.isNaN(p.released) && now - p.start >= p.clip.length) p.released = now;
        playing.removeIf(p -> p.gone(now));
    }

    private double startOf(String name) {
        for (int i = playing.size() - 1; i >= 0; i--) {
            Playing p = playing.get(i);
            if (p.clip.name.equals(name) && Double.isNaN(p.released)) return p.start;
        }
        return Double.NaN;
    }

    private void release(String name, double now) {
        if (name == null) return;
        for (Playing p : playing) if (p.clip.name.equals(name) && Double.isNaN(p.released)) p.released = now;
    }

    /** Drops every clip at once (a teleport or a load). */
    public void restart() { playing.clear(); base = overlay = null; }

    /**
     * The channel's value at time {@code t} (game time, partial ticks included): the stance clips
     * cross-fade into each other (a weighted mean), additive clips add on top.
     */
    public double value(Channel channel, double t) {
        double sum = 0, weights = 0, extra = 0;
        for (Playing p : playing) {
            double w = p.weight(t);
            if (w <= 0) continue;
            double v = p.clip.value(channel, t - p.start);
            // A jolt swings side to side from the moment of the hit, to a side that changes hit to hit.
            if (channel == Channel.RIPPLE)
                v *= Math.sin((t - p.start) * CinderTuning.RIPPLE_FREQUENCY) * (((long)p.start & 1) == 0 ? 1 : -1);
            if (p.clip.additive) extra += w * v;
            else { sum += w * v; weights += w; }
        }
        return sum / Math.max(1, weights) + extra;
    }

    /** True while some clip still drives the pose. */
    public boolean active() { return !playing.isEmpty(); }

    // Curves.

    /**
     * A smooth curve through the keys that never overshoots them (monotone cubic): a key between a rise
     * and a fall is a peak the curve eases into, two equal keys are a hold. Flat before the first and
     * after the last key.
     */
    static double sample(double[][] keys, double t) {
        int n = keys.length;
        if (t <= keys[0][0]) return keys[0][1];
        if (t >= keys[n - 1][0]) return keys[n - 1][1];
        int i = 0;
        while (keys[i + 1][0] < t) i++;
        double h = keys[i + 1][0] - keys[i][0], u = (t - keys[i][0]) / h;
        double m1 = tangent(keys, i) * h, m2 = tangent(keys, i + 1) * h, p1 = keys[i][1], p2 = keys[i + 1][1];
        double u2 = u * u, u3 = u2 * u;
        return (2 * u3 - 3 * u2 + 1) * p1 + (u3 - 2 * u2 + u) * m1 + (-2 * u3 + 3 * u2) * p2 + (u3 - u2) * m2;
    }

    /** Slope at key k: zero at the ends and at peaks, otherwise the harmonic mean of the slopes either side. */
    private static double tangent(double[][] keys, int k) {
        if (k == 0 || k == keys.length - 1) return 0;
        double a = (keys[k][1] - keys[k - 1][1]) / (keys[k][0] - keys[k - 1][0]);
        double b = (keys[k + 1][1] - keys[k][1]) / (keys[k + 1][0] - keys[k][0]);
        return a * b <= 0 ? 0 : 2 / (1 / a + 1 / b);
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
