package dev.zsskayr.merlins_inferno.entity.creature.scene;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** A species of wyvern. */
public final class WyvernBreed extends Breed {
    private static final Map<WyvernSpecies, WyvernBreed> ALL = new EnumMap<>(WyvernSpecies.class);
    static { for (WyvernSpecies kind : WyvernSpecies.values()) ALL.put(kind, new WyvernBreed(kind)); }

    public final WyvernSpecies kind;
    private WyvernBreed(WyvernSpecies kind) {
        super(kind.id(), "wyvern", List.of("idle", "walk", "run", "lie", "sleep", "lie_down", "fall_asleep", "lie_chin", "sleep_chin", "sad_lie", "sleep_wing", "snort_ground", "shake_body", "greet_call"),
                List.of("idle", "run", "lie", "sad_lie"), List.of("idle", "lie"), new int[]{3, 10, 50, 300, 1200}, "neck_1", "neck_2", "neck_3", "neck_4", "neck_5");
        this.kind = kind;
    }
    public static WyvernBreed of(WyvernSpecies kind) { return ALL.get(kind); }

    @Override public double size(boolean female, double days) { return kind.size(female) * WyvernAge.size(days); }
    @Override public double length() { return kind.body.length(); }
    @Override double clock(double days) { return WyvernAge.along(days); }
    @Override public double seconds(String clip) { return kind.library.clip(clip).seconds(); }
    @Override double pace(String gait) { return kind.library.clip(gait).speed(); }
    private static final String[][] GAITS = {{"hatch_walk", "juv_walk"}, {"hatch_run", "juv_run"}};
    private static final int[] STRIDES = {4, 2, 1};
    /** By a gait of its age: strides a second, and how far one goes. As the game has it (WyvernAnimator). */
    private double[] steps(String gait, double days) {
        double age = Math.min(WyvernAge.gait(days), 2), often = 0, far = 0;
        int i = Math.min(1, (int) age);
        for (int k = i; k <= i + 1; k++) {
            var clip = kind.library.clip(k == 2 ? gait : GAITS[gait.equals("run") ? 1 : 0][k]);
            double w = k == i ? 1 - (age - i) : age - i;
            often += w * STRIDES[k] / clip.seconds();
            far += w * clip.speed() * clip.seconds() / STRIDES[k];
        }
        return new double[]{often, far};
    }
    @Override double pace(String gait, double days) { return WyvernAge.gait(days) >= 2 ? pace(gait) : steps(gait, days)[1] / seconds(gait); }
    @Override double often(String gait, double days) { return WyvernAge.gait(days) >= 2 ? 1 : steps(gait, days)[0] * seconds(gait); }
    @Override public double grows() { return WyvernAge.ADULT; }
    @Override public double leaves() { return WyvernAge.Stage.ADOLESCENT.fromDay; }
    @Override public double ahead() { return 3 / 16.0; }
    @Override double inset() { return .5; }
    @Override boolean courts() { return true; }
    @Override Stage plan(Scene scene, Scene.Cast cast) { return WyvernScenes.plan(scene, cast); }
}
