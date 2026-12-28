package dev.zsskayr.merlins_inferno.entity.creature.scene;

import dev.zsskayr.merlins_inferno.entity.courser.CourserAge;
import dev.zsskayr.merlins_inferno.entity.courser.CourserClip;
import java.util.List;
import java.util.Map;

/** The Courser. It stands on two legs and says things with its neck, so it does what the wyverns do; but it courts as the Hydes do, lying down before the other. */
public final class CourserBreed extends Breed {
    public static final CourserBreed COURSER = new CourserBreed();
    /** What a scene calls a move, and the clip of it: of one that is grown, and of one that is not. */
    private static final Map<String, String> GROWN = Map.ofEntries(Map.entry("lie_down", "sit_down"), Map.entry("lie", "sit"), Map.entry("lie_chin", "sit"), Map.entry("lie_watch", "sit"), Map.entry("sad_lie", "sit"),
            Map.entry("yawn_lie", "sit"), Map.entry("lie_rise", "sit_rise"), Map.entry("side_rise", "sit_rise"), Map.entry("get_up", "sit_rise")),
            YOUNG = Map.of("lie_chin", "lie", "lie_watch", "lie", "sad_lie", "lie", "sit", "lie", "yawn_lie", "lie", "lie_rise", "get_up", "side_rise", "get_up", "sit_down", "lie_down"),
            ANY = Map.ofEntries(Map.entry("sleep_chin", "sleep"), Map.entry("sleep_side", "sleep"), Map.entry("sleep_curl", "sleep"), Map.entry("sleep_wing", "sleep"), Map.entry("doze_off", "fall_asleep"), Map.entry("roll_side", "fall_asleep"),
                    Map.entry("snort_ground", "head_toss"), Map.entry("snap", "head_toss"), Map.entry("shake_body", "shake"), Map.entry("shake_coat", "shake"), Map.entry("greet_call", "call"), Map.entry("greet_bow", "greet"), Map.entry("play_bow", "startle"),
                    Map.entry("threat_wings", "idle_alert"), Map.entry("roar", "call"), Map.entry("roar_low", "call"), Map.entry("hatch_squeak", "call"), Map.entry("hatch_flap", "head_toss"), Map.entry("hatch_dizzy", "shake"), Map.entry("hatch_chase", "run"), Map.entry("sniff_air", "look_around"), Map.entry("guard", "idle_alert"));
    private static final Map<String, CourserClip> BY_NAME = java.util.Arrays.stream(CourserClip.values()).collect(java.util.stream.Collectors.toMap(CourserClip::id, c -> c));

    private CourserBreed() {
        super("courser", "courser", List.of("idle", "walk", "run", "lie", "sleep", "lie_down", "fall_asleep", "lie_chin", "lie_watch", "sleep_chin", "sad_lie", "snort_ground", "shake_body", "greet_call"), List.of("idle", "run", "lie", "sad_lie", "lie_chin"),
                List.of("idle", "lie", "lie_chin", "sleep_chin"), new int[]{1, 5, 11, 25, 60}, "neck_1", "neck_2", "neck_3", "neck_4");
    }
    @Override public double size(boolean female, double days) { return CourserAge.scale(days); }
    @Override public double length() { return CourserAge.LENGTH; }
    @Override double clock(double days) { return Math.log(1 + Math.max(0, days) / 3); }

    /** The clip of a move, by the set that one moves by. */
    public static CourserClip clip(String move, int set) {
        String name = (set < 2 ? GROWN : YOUNG).getOrDefault(move, ANY.getOrDefault(move, move));
        CourserClip clip = clip(name);
        return clip.has(set) ? clip : CourserClip.IDLE;
    }
    /** The one that goes by that name itself; it only stands for what it has no clip of. */
    public static CourserClip clip(String name) { return BY_NAME.getOrDefault(name, CourserClip.IDLE); }
    @Override public double seconds(String clip) { return clip(clip, 0).seconds(0); }
    @Override double pace(String gait) { return clip(gait).pace(0) * 20; }
    @Override public double grows() { return CourserAge.Stage.ADULT.fromDay; }
    @Override public double leaves() { return CourserAge.Stage.YOUNG_ADULT.fromDay; }
    @Override public Gait gait(String gait, double days) {
        int set = CourserClip.set(days, false);
        if (set < 2 || !gait.equals("walk") && !gait.equals("run")) return null;
        CourserClip own = clip(gait);
        return new Gait(gait, 1, own.seconds(set), own.pace(set) * 20 * own.seconds(set) / CourserAge.drawn(set));
    }
    @Override public String called(String move, double days) { return clip(move, CourserClip.set(days, false)).id(); }
    @Override public double ahead() { return 3 / 16.0; }
    @Override double inset() { return .2; }
    @Override double girth(double scale) { return Math.max(.6, 1.2 * scale); }
    @Override boolean courts() { return true; }
    @Override Stage plan(Scene scene, Scene.Cast cast) { return scene == Scene.COURT ? HydeCourtship.plan(cast) : WyvernScenes.plan(scene, cast); }
}
