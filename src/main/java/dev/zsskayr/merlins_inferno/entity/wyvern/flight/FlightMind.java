package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernLibrary;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;

/** Decides what the animal does with its attention in the air. The pools lean on how it feels right now. */
public final class FlightMind {
    private final FlightSim s;
    private final WyvernLibrary library;
    private final DoubleSupplier random;
    private final Consumer<String> act;
    private final List<String> recent = new ArrayList<>();
    private String now;
    private double t, wait = 3, worry;
    public double hurt;
    /** Nobody on its back, nobody to look back at. */
    public boolean alone;
    /** Whatever can be held is being held. */
    public boolean holding;
    /** How much more, or less, than others of its kind this one is taken by each mood. */
    public Map<String, Double> nature = Map.of();

    public FlightMind(FlightSim sim, WyvernLibrary library, DoubleSupplier random, Consumer<String> act) {
        s = sim;
        this.library = library;
        this.random = random;
        this.act = act;
    }

    public String now() { return now; }
    public double age() { return t; }

    public String pick(String pool) {
        Map<String, Double> weights = library.weights(pool);
        double sum = 0;
        for (var e : weights.entrySet()) sum += e.getValue() * (recent.contains(e.getKey()) ? .12 : 1);
        double x = random.getAsDouble() * sum;
        for (var e : weights.entrySet()) if ((x -= e.getValue() * (recent.contains(e.getKey()) ? .12 : 1)) <= 0) return e.getKey();
        return weights.keySet().iterator().next();
    }
    public void play(String name) {
        now = name;
        t = 0;
        act.accept(name);
        recent.add(name);
        if (recent.size() > 4) recent.removeFirst();
    }
    /** Out of what it is doing into a held one, without starting over: it is as far in as where that goes round. */
    public void goOn(String pool) {
        react(pool);
        t = library.gesture(now).from();
    }
    public void react(String pool) {
        play(pick(pool));
        wait = 2.5;
    }
    public void clear() { now = null; }
    /** It has nothing on its mind just now. */
    public boolean idle() { return now == null; }
    /** Nothing of its own for so many seconds. */
    public void hush(double seconds) { wait = Math.max(wait, seconds); }

    public void tick(double dt) {
        double tired = s.fatigue;
        worry = Math.max(0, worry - dt * .04);
        if (s.strain > .85) worry = Math.min(1, worry + dt * .8);
        hurt = Math.max(0, hurt - dt * .05);
        if (now != null) {
            t += dt;
            var g = library.gesture(now);
            if (g.held() && holding) {
                if (t >= g.seconds()) t -= g.seconds() - g.from();
                return;
            }
            if (g.held() ? t < g.from() : t < g.seconds()) return; // let go of too soon, it still comes out as a puff
            now = null;
        }
        wait -= dt;
        if (wait > 0 || s.calm < 1.4) return;
        wait = (2.2 + random.getAsDouble() * 5) * (1 + tired * .3);
        Map<String, Double> w = new LinkedHashMap<>();
        w.put("rider", alone ? 0 : 2 + 9 * worry);
        w.put("scenery", 5 * (1 - tired));
        w.put("checkup", 2.5 + 6 * hurt + 2 * worry);
        w.put("joy", 2.2 * (1 - tired) * (s.speed > 26 ? 1.6 : .7));
        w.put("small", 2.0);
        w.put("tired", tired > .3 && tired < .8 ? 9 * tired : 0);
        w.put("spent", tired >= .8 ? 14.0 : 0);
        w.replaceAll((mood, much) -> much * nature.getOrDefault(mood, 1.0));
        double sum = 0;
        for (double v : w.values()) sum += v;
        double x = random.getAsDouble() * sum;
        String mood = "scenery";
        for (var e : w.entrySet()) if ((x -= e.getValue()) <= 0) {
            mood = e.getKey();
            break;
        }
        if (mood.equals("rider")) worry *= .3;
        react("air_" + mood);
        wait = 2.2 + random.getAsDouble() * 5;
    }
}
