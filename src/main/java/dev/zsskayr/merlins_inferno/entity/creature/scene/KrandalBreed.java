package dev.zsskayr.merlins_inferno.entity.creature.scene;

import dev.zsskayr.merlins_inferno.entity.creature.ties.Life;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalMotion;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The Krandal. */
public final class KrandalBreed extends Breed {
    public static final KrandalBreed KRANDAL = new KrandalBreed();
    /** Blocks that one round of a gait takes it, as it was modelled. */
    private static final Map<String, Double> STRIDE = Map.of("walk", 1.1875, "run", 1.75);
    /** What a scene calls a move, and the clip of it. */
    public static final Map<String, String> CALLED = Map.of("run", "sprint", "lie", "belly_rest", "lie_watch", "rest_watch", "lie_rise", "rise");

    private KrandalBreed() {
        super("krandal", "krandal", List.of("idle", "walk", "run", "lie", "lie_watch"), List.of("idle", "run", "lie"), List.of("idle", "lie"), new int[]{8, 15, 30, 120, 260, 1000}, "neck", "nape");
    }
    @Override public double size(boolean female, double days) { return KrandalAge.scale(Math.round(days * KrandalAge.DAY), female); }
    @Override public double length() { return KrandalAge.DRAWN; }
    @Override double clock(double days) { return Math.log(1 + Math.max(0, days) / 8); }
    public static KrandalClip clip(String move) { return KrandalClip.valueOf(CALLED.getOrDefault(move, move).toUpperCase(Locale.ROOT)); }
    @Override public double seconds(String clip) { return clip(clip).ticks / 20.0; }
    @Override double pace(String gait) { return STRIDE.get(gait) / seconds(gait); }
    @Override public double grows() { return KrandalAge.Stage.ADULT.fromDay; }
    @Override public double leaves() { return KrandalAge.Stage.YOUNG.fromDay; }
    @Override Life.Event taught() { return Life.Event.TAUGHT_NOTE; }
    @Override Life.Event learned() { return Life.Event.LEARNED_NOTE; }
    /** Until its arms are out it stays in the lava. */
    @Override public double starts() { return KrandalAge.Stage.JUVENILE.fromDay; }
    @Override public Gait gait(String gait, double days) {
        if (days >= KrandalMotion.JUVENILE || !STRIDE.containsKey(gait)) return null;
        boolean hatch = days < KrandalMotion.HATCHLING;
        String name = (hatch ? "hatch_" : "juv_") + gait;
        KrandalClip own = KrandalClip.valueOf(name.toUpperCase(Locale.ROOT));
        return new Gait(name, hatch ? 4 : 2, own.ticks / 20.0, own.stride / (hatch ? 4 : 2));
    }
    @Override public String called(String move, double days) { return days < KrandalMotion.SETTLED && move.equals("idle") ? "hatch_idle" : CALLED.getOrDefault(move, move); }
    @Override public double ahead() { return 0; }
    @Override double girth(double scale) { return 2.1 * scale; }
    @Override double rough(double scale) { return Math.max(1, 1.5 * scale); }
    @Override double heavy(double scale) { return 2.1 * Math.sqrt(scale); }
    @Override double brisk() { return 1.7; }
    @Override int nears() { return 2; }
    @Override boolean courts() { return true; }
    @Override Stage plan(Scene scene, Scene.Cast cast) { return KrandalScenes.plan(scene, cast); }
}
