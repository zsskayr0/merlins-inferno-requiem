package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.CourserBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Cue;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Together;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;

/** A Courser's part in what it does with another of its owner's. */
public final class CourserTogether extends Together {
    private final CourserEntity mob;
    private boolean down, asleep;
    private double pace;

    CourserTogether(CourserEntity mob) {
        super(mob, CourserBreed.COURSER);
        this.mob = mob;
    }
    @Override protected boolean spare() { return mob.behaviour().spare(); }
    @Override protected boolean fit() { return mob.hurtTime == 0 && !mob.staggers() && !mob.striking(); }
    @Override protected boolean dry() { return mob.onGround() && !mob.isInWater(); }
    @Override protected boolean lies() { return mob.mood().lying() && !mob.acting(); }
    @Override protected boolean stands() { return !mob.mood().lying() && still(); }
    @Override protected boolean asleep() { return mob.mood() == CourserMood.SLEEP; }
    @Override protected boolean ready() { return !mob.mood().lying() && !mob.acting(); }
    @Override protected boolean still() { return Math.abs(mob.pace()) < .02; }
    @Override protected boolean along() { return mob.goesAlong(); }
    @Override protected double heading() { return Vec.fromGameYaw(mob.getYRot()); }
    @Override protected void led(String move, double heading, double pace) {
        down = Breed.lies(move);
        asleep = move.contains("sleep");
        this.pace = pace / 20;
        mob.mood(down ? asleep ? CourserMood.SLEEP : CourserMood.SIT : CourserMood.STAND);
    }
    @Override protected void released() {
        loosened();
        mob.behaviour().leftOff(down);
        down = asleep = false;
        pace = 0;
    }
    /** Blocks a tick that it goes at. */
    double pace() { return pace; }

    @Override protected double footfall() { return 1.15 * mob.getScale(); }
    /** They are heard with its clip. */
    @Override protected void steps() {}
    @Override protected void calls() { mob.play(CourserClip.CALL); }
    @Override protected void cued(Cue what, int tick) {
        switch (what) {
            case CLACK, RATTLE -> { if (tick == 0) sound(CourserVoice.butts(mob), .8F, 1); }
            case THUD -> {
                if (tick > 0) return;
                sound(CourserVoice.land(false), 1, 1);
                dust(8, 1.4, .08);
            }
            case RUMBLE, MURMUR -> { if (tick == 0) sound(CourserVoice.murmur(mob), 1, .95F); }
            case GROWL, ROAR -> { if (tick == 0) sound(CourserVoice.angry(mob), 1, 1); }
            case CHIRP -> { if (tick == 0) sound(CourserVoice.murmur(mob), 1, 1.05F); }
            case WHINE -> { if (tick == 0) sound(mob.small() ? CourserVoice.call(mob) : CourserVoice.murmur(mob), 1, 1); }
            case SNIFF -> { if (tick % 28 == 0) sound(CourserVoice.sniff(), 1, 1); }
            case SNORT -> { if (tick == 0) sound(CourserVoice.snort(), 1, 1); }
            case CALL -> { if (tick == 0) sound(CourserVoice.call(mob), mob.small() ? 1.5F : 3, 1); }
        }
    }
    private void sound(SoundEvent sound, float volume, float pitch) {
        mob.playSound(sound, volume * Mth.clamp(Mth.sqrt(mob.getScale()), .35F, 1.2F), mob.getVoicePitch() * pitch * (.95F + mob.getRandom().nextFloat() * .1F));
    }
}
