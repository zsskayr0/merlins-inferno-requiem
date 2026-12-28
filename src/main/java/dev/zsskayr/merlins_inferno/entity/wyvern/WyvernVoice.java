package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;

/**
 * What a wyvern says, on the server: which clip or gesture comes with which sound, and how long after it begins the mouth
 * opens. It has one throat: while it is saying something, only a roar or a shot talks over it.
 */
final class WyvernVoice {
    /** A sound, how far it carries (times 16 blocks), how many ticks it takes, and whether it cuts in. */
    record Line(Supplier<SoundEvent> sound, float volume, int lasts, boolean cutsIn) {}
    private record Cue(Line line, int after) {}

    static final Line ROAR = new Line(() -> ModSounds.WYVERN_ROAR.get(), 4, 74, true), CALL = new Line(() -> ModSounds.WYVERN_CALL.get(), 3, 75, false),
            TRILL = new Line(() -> ModSounds.WYVERN_TRILL.get(), 1.4F, 33, false), QUESTION = new Line(() -> ModSounds.WYVERN_QUESTION.get(), 1.4F, 23, false),
            CHARGE = new Line(() -> ModSounds.WYVERN_CHARGE.get(), 2.2F, 12, true), TIRED = new Line(() -> ModSounds.WYVERN_TIRED.get(), 1.4F, 115, false),
            EXHAUSTED = new Line(() -> ModSounds.WYVERN_EXHAUSTED.get(), 1.4F, 125, false), SLEEP = new Line(() -> ModSounds.WYVERN_SLEEP.get(), 1, 130, false);

    private static final Line PANTING = new Line(() -> ModSounds.TEMPEST_TIRED.get(), 1.4F, 105, false);
    /** What a Tempest says in its place, in its own lighter and quicker voice. */
    private static final Map<Line, Line> TEMPEST = Map.of(TIRED, PANTING, EXHAUSTED, PANTING,
            CHARGE, new Line(() -> ModSounds.TEMPEST_CHARGE.get(), 2.2F, 12, true), SLEEP, new Line(() -> ModSounds.TEMPEST_SLEEP.get(), 1, 100, false),
            ROAR, new Line(() -> ModSounds.TEMPEST_ROAR.get(), 4, 44, true), CALL, new Line(() -> ModSounds.TEMPEST_CALL.get(), 3, 39, false),
            TRILL, new Line(() -> ModSounds.TEMPEST_TRILL.get(), 1.4F, 35, false), QUESTION, new Line(() -> ModSounds.TEMPEST_QUESTION.get(), 1.4F, 31, false));

    /** A Boreal's: deep and slow, half whale and half saurian. */
    private static final Line HEAVING = new Line(() -> ModSounds.BOREAL_TIRED.get(), 1.4F, 112, false);
    private static final Map<Line, Line> BOREAL = Map.of(TIRED, HEAVING, EXHAUSTED, HEAVING,
            CHARGE, new Line(() -> ModSounds.BOREAL_CHARGE.get(), 2.2F, 14, true), SLEEP, new Line(() -> ModSounds.BOREAL_SLEEP.get(), 1, 100, false),
            ROAR, new Line(() -> ModSounds.BOREAL_ROAR.get(), 5, 66, true), CALL, new Line(() -> ModSounds.BOREAL_CALL.get(), 4, 104, false),
            TRILL, new Line(() -> ModSounds.BOREAL_TRILL.get(), 1.4F, 72, false), QUESTION, new Line(() -> ModSounds.BOREAL_QUESTION.get(), 1.4F, 40, false));

    /** A Verdant's: hoarse and light, part cat and part snake. */
    private static final Line GASPING = new Line(() -> ModSounds.VERDANT_TIRED.get(), 1.4F, 72, false);
    private static final Map<Line, Line> VERDANT = Map.of(TIRED, GASPING, EXHAUSTED, GASPING,
            CHARGE, new Line(() -> ModSounds.VERDANT_CHARGE.get(), 2.2F, 14, true), SLEEP, new Line(() -> ModSounds.VERDANT_SLEEP.get(), 1, 110, false),
            ROAR, new Line(() -> ModSounds.VERDANT_ROAR.get(), 4, 37, true), CALL, new Line(() -> ModSounds.VERDANT_CALL.get(), 3, 83, false),
            TRILL, new Line(() -> ModSounds.VERDANT_TRILL.get(), 1.4F, 35, false), QUESTION, new Line(() -> ModSounds.VERDANT_QUESTION.get(), 1.4F, 29, false));

    private static final Map<String, Cue> CUES = new HashMap<>();
    /** What goes on for as long as the clip does. */
    private static final Map<String, Line> BREATHS = new HashMap<>();
    static {
        cue(ROAR, 8, "roar", "roar_low", "roar_sky", "takeoff_roar", "roar_air", "roar_air_sweep", "roar_air_sky", "boom_roar");
        cue(CALL, 5, "joy_call", "greet_call");
        cue(TRILL, 14, "hatch_squeak");
        cue(TRILL, 20, "hatch_play");
        cue(QUESTION, 12, "hatch_flap");
        cue(TRILL, 6, "greet", "greet_bow", "pet", "pet_chin", "pet_push", "rider_nudge", "rider_over", "joy_waggle", "joy_bounce");
        cue(TRILL, 13, "shield_right_end", "shield_left_end"); // as it looks at whoever is under its wing
        cue(QUESTION, 6, "head_tilt", "view_track");
        cue(QUESTION, 42, "rider_worry");
        cue(TIRED, 0, "tired_pant");
        cue(EXHAUSTED, 0, "spent_fade", "spent_buckle", "spent_plead");
        for (String clip : new String[]{"hatch_sleep", "sleep", "sleep_chin", "sleep_wing", "sleep_twitch"}) BREATHS.put(clip, SLEEP);
        for (String clip : new String[]{"exhausted", "exhausted_look", "exhausted_cough", "walk_tired"}) BREATHS.put(clip, TIRED);
        for (String clip : new String[]{"exhausted_extreme", "exhausted_down"}) BREATHS.put(clip, EXHAUSTED);
    }
    private static void cue(Line line, int after, String... names) { for (String name : names) CUES.put(name, new Cue(line, after)); }

    private final WyvernEntity mob;
    private Cue next;
    private int in, busy;

    WyvernVoice(WyvernEntity mob) { this.mob = mob; }

    /** A clip or a gesture of this name has just begun; whatever the last one was still about to say goes unsaid. */
    void began(String name) {
        next = CUES.get(name);
        if (next != null) in = next.after;
    }
    void tick() {
        if (busy > 0) busy--;
        if (next != null && in-- <= 0) {
            say(next.line);
            next = null;
        }
        Line breath = breath();
        if (breath != null) say(breath);
    }
    void say(Line line) {
        line = own(line);
        if (busy > 0 && !line.cutsIn) return;
        busy = line.lasts;
        mob.playSound(line.sound.get(), line.volume, pitch());
    }
    /** Low and soft, for one who is not there any more. */
    void mourns() {
        if (busy > 0) return;
        Line call = own(CALL);
        busy = call.lasts;
        mob.playSound(call.sound.get(), call.volume * .5F, pitch() * .9F);
    }
    /** Deep in its chest, for the one it courts. */
    void hums() {
        if (busy > 0) return;
        Line trill = own(TRILL);
        busy = trill.lasts;
        mob.playSound(trill.sound.get(), trill.volume, pitch() * .8F);
    }
    /** A line of its own said otherwise, unless it is saying something: so much louder, and so much higher. */
    void says(Line line, float louder, float higher, int lasts) {
        if (busy > 0) return;
        busy = lasts;
        mob.playSound(own(line).sound.get(), own(line).volume * louder, pitch() * higher);
    }
    /** With all it has; a clip it roars in has said that already. */
    void roars() { if (busy <= 30) say(ROAR); }
    void breathes(SoundEvent sound, float volume, float pitch) { mob.playSound(sound, volume, pitch * pitch()); }
    /** What it says to itself while it stands about. */
    SoundEvent murmur() {
        if (busy > 0 || mob.flying() || breath() != null || !mob.ground().in("stand")) return null;
        Line line = own(mob.getRandom().nextInt(3) == 0 ? TRILL : QUESTION);
        busy = line.lasts;
        return line.sound.get();
    }
    private <T> T of(T solstice, T tempest, T boreal, T verdant) {
        return switch (mob.kind()) {
            case SOLSTICE -> solstice;
            case TEMPEST -> tempest;
            case BOREAL -> boreal;
            case VERDANT -> verdant;
        };
    }
    SoundEvent hurt() { return of(ModSounds.WYVERN_HURT, ModSounds.TEMPEST_HURT, ModSounds.BOREAL_HURT, ModSounds.VERDANT_HURT).get(); }
    SoundEvent death() { return of(ModSounds.WYVERN_DEATH, ModSounds.TEMPEST_DEATH, ModSounds.BOREAL_DEATH, ModSounds.VERDANT_DEATH).get(); }
    SoundEvent bite() { return of(ModSounds.WYVERN_BITE, ModSounds.TEMPEST_BITE, ModSounds.BOREAL_BITE, ModSounds.VERDANT_BITE).get(); }
    SoundEvent step() { return of(ModSounds.WYVERN_STEP, ModSounds.WYVERN_STEP, ModSounds.BOREAL_STEP, ModSounds.WYVERN_STEP).get(); }
    /** One beat of its wings; four of them make another sound. */
    SoundEvent flap() { return of(ModSounds.WYVERN_FLAP, ModSounds.WYVERN_FLAP, ModSounds.BOREAL_FLAP, ModSounds.WYVERN_FLAP).get(); }
    SoundEvent boom() { return of(ModSounds.WYVERN_BOOM, ModSounds.WYVERN_BOOM, ModSounds.BOREAL_BOOM, ModSounds.WYVERN_BOOM).get(); }
    private Line own(Line line) { return of(Map.<Line, Line>of(), TEMPEST, BOREAL, VERDANT).getOrDefault(line, line); }
    /** Its call, for when it is heard from further off than it is. */
    SoundEvent call() { return own(CALL).sound.get(); }
    private Line breath() { return mob.flying() ? null : BREATHS.get(mob.ground().clip()); }
    /** Hardly ever the same twice, and never far from the recording. */
    float pitch() { return (.97F + mob.getRandom().nextFloat() * .06F) * (float) WyvernAge.voice(mob.ageDays()); }

    static java.util.Set<String> names() {
        var all = new java.util.HashSet<>(CUES.keySet());
        all.addAll(BREATHS.keySet());
        return all;
    }
}
