package dev.zsskayr.merlins_inferno.entity.creature.scene;

import dev.zsskayr.merlins_inferno.entity.creature.ties.Life;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLibrary;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMotion;
import java.util.List;
import java.util.Map;

/** The Hyde. */
public final class HydeBreed extends Breed {
    public static final HydeBreed HYDE = new HydeBreed();
    /** Units of the model that one round of a gait takes it. */
    private static final Map<String, Double> STRIDE = Map.of("walk", 23.0, "run", 55.0);

    private HydeBreed() {
        super("hyde", "hyde", List.of("idle", "walk", "run", "lie", "lie_chin", "lie_watch", "sleep_chin", "sleep_side", "sleep_curl", "sit"), List.of("idle", "run", "lie", "lie_chin", "sleep_side"),
                List.of("lie", "lie_chin", "sleep_chin"), new int[]{1, 4, 8, 25, 60, 90}, "neck");
    }
    @Override public double size(boolean female, double days) { return HydeAge.scale(Math.round(days * HydeAge.DAY), female); }
    @Override public double length() { return 5.5; }
    @Override double clock(double days) { return Math.log(1 + Math.max(0, days) / 4); }
    @Override public double seconds(String clip) { return HydeLibrary.ticks(clip) / 20.0; }
    @Override double pace(String gait) { return STRIDE.get(gait) / 16 / seconds(gait); }
    @Override public double grows() { return HydeAge.Stage.ADULT.fromDay; }
    @Override public double leaves() { return HydeAge.Stage.TEEN.fromDay; }
    @Override Life.Event taught() { return Life.Event.TAUGHT_HOWL; }
    @Override Life.Event learned() { return Life.Event.LEARNED_HOWL; }
    @Override public Gait gait(String gait, double days) {
        String who = HydeMotion.youth(days);
        if (who == null || !STRIDE.containsKey(gait)) return null;
        var own = HydeLibrary.clip(who + "_" + gait);
        int strides = who.equals("baby") ? 4 : 2;
        return new Gait(who + "_" + gait, strides, own.ticks() / 20.0, own.stride() / strides);
    }
    /** The newborn stand and sleep in their own way. */
    @Override public String called(String move, double days) {
        return !"baby".equals(HydeMotion.youth(days)) ? move : move.equals("idle") ? "baby_idle" : move.equals("sleep_curl") ? "baby_sleep" : move;
    }
    @Override public double ahead() { return 0; }
    @Override double girth(double scale) { return .95; }
    @Override int nears() { return 2; }
    @Override String sits() { return "sit_down"; }
    @Override boolean courts() { return true; }
    @Override Stage plan(Scene scene, Scene.Cast cast) { return HydeScenes.plan(scene, cast); }
}
