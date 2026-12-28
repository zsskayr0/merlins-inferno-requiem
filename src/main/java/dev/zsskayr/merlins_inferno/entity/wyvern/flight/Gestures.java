package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernLibrary;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Small acts laid over the flight as offsets of the same angles: a look back at the rider, a yawn, a breath of fire. Sampled at a fixed rate. */
public final class Gestures {
    private record Curve(String name, WyvernPose.Channel channel, boolean wing, double[] values) {}
    private record Gesture(double rate, List<Curve> curves) {}
    private final Map<String, Gesture> all = new HashMap<>();
    private final WyvernLibrary library;

    public Gestures(JsonObject json, WyvernLibrary library) {
        this.library = library;
        for (var entry : json.entrySet()) {
            JsonObject g = entry.getValue().getAsJsonObject();
            List<Curve> curves = new ArrayList<>();
            for (var c : g.getAsJsonObject("c").entrySet()) {
                var list = c.getValue().getAsJsonArray();
                double[] values = new double[list.size()];
                for (int i = 0; i < values.length; i++) values[i] = list.get(i).getAsDouble();
                curves.add(new Curve(c.getKey(), WyvernPose.channel(c.getKey()), c.getKey().startsWith("wing") || c.getKey().equals("cross"), values));
            }
            all.put(entry.getKey(), new Gesture(g.get("rate").getAsDouble(), curves));
        }
    }
    public boolean has(String name) { return all.containsKey(name); }

    /** What one animal is in the middle of. A new act takes over from the last, which fades. */
    public final class Layers {
        private static final class Layer {
            final String name;
            double t, w = 1;
            boolean off;
            Layer(String name) { this.name = name; }
        }
        private final List<Layer> layers = new ArrayList<>();

        public void play(String name) {
            quiet();
            if (all.containsKey(name)) layers.add(new Layer(name));
        }
        /** Takes over from another that does the same: already as far in as where it goes round, and it comes as that one goes. */
        public void goOn(String name) {
            play(name);
            if (!all.containsKey(name)) return;
            Layer l = layers.getLast();
            l.t = library.gesture(name).from();
            l.w = 0;
        }
        public void quiet() { for (Layer l : layers) l.off = true; }
        /** The one that is being acted, and for how long it has been; null for none. */
        public String current() {
            for (int i = layers.size() - 1; i >= 0; i--) if (!layers.get(i).off) return layers.get(i).name;
            return null;
        }
        public double age() {
            for (int i = layers.size() - 1; i >= 0; i--) if (!layers.get(i).off) return layers.get(i).t;
            return 0;
        }
        public void advance(double dt) {
            for (Iterator<Layer> it = layers.iterator(); it.hasNext(); ) {
                Layer l = it.next();
                var clip = library.gesture(l.name);
                l.t += dt;
                if (clip.held() && l.t >= clip.seconds()) l.t -= clip.seconds() - clip.from();
                l.w = l.off ? l.w - dt / .25 : Math.min(1, l.w + dt / .25);
                if (l.off && l.w <= 0 || !clip.loop() && l.t >= clip.seconds()) it.remove();
            }
        }
        /** The pose to draw: the flight's, and what it is doing meanwhile. */
        public WyvernPose over(WyvernPose flight, double tuck) {
            if (layers.isEmpty()) return flight;
            WyvernPose o = flight.copy();
            double open = 1 - .9 * Vec.clamp(tuck, 0, 1);
            for (Layer l : layers) {
                Gesture g = all.get(l.name);
                var clip = library.gesture(l.name);
                double x = (clip.loop() ? l.t % clip.seconds() : l.t) * g.rate, w = Vec.smooth(l.w);
                for (Curve c : g.curves) c.channel.add(o, curve(c.values, x, clip.loop()) * w * (c.wing ? open : 1));
            }
            o.jaw = Math.max(0, o.jaw);
            return o;
        }
    }

    private static double curve(double[] c, double x, boolean loop) {
        int n = c.length, i = (int) Math.floor(x);
        double t = x - i, a = at(c, i - 1, n, loop), b = at(c, i, n, loop), d = at(c, i + 1, n, loop), e = at(c, i + 2, n, loop);
        return b + .5 * t * (d - a + t * (2 * a - 5 * b + 4 * d - e + t * (3 * (b - d) + e - a)));
    }
    private static double at(double[] c, int j, int n, boolean loop) {
        return loop ? c[(j % (n - 1) + n - 1) % (n - 1)] : c[Math.clamp(j, 0, n - 1)];
    }
}
