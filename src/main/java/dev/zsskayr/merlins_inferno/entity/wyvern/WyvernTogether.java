package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Cue;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Together;
import dev.zsskayr.merlins_inferno.entity.creature.scene.WyvernBreed;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import net.minecraft.sounds.SoundEvents;

/** A wyvern's part in what it does with another of its owner's. */
final class WyvernTogether extends Together {
    private final WyvernEntity mob;

    WyvernTogether(WyvernEntity mob) {
        super(mob, WyvernBreed.of(mob.kind()));
        this.mob = mob;
    }
    @Override protected boolean spare() { return mob.behaviour().spare(); }
    @Override protected boolean fit() { return !mob.flying() && !mob.emerging() && !mob.perched(); }
    @Override protected boolean lies() { return mob.ground().in("lie"); }
    @Override protected boolean stands() { return mob.ground().in("stand"); }
    @Override protected boolean asleep() { return mob.ground().in("sleep"); }
    @Override protected boolean ready() { return mob.ground().free(); }
    @Override protected boolean still() { return mob.ground().pace() == 0; }
    @Override protected boolean along() { return mob.behaviour().along(); }
    @Override protected double heading() { return mob.ground().yaw; }
    @Override protected void led(String move, double heading, double pace) { mob.ground().led(move, heading, pace); }
    @Override protected void released() {
        mob.ground().released();
        mob.settle();
        mob.behaviour().leftOff();
    }
    @Override protected double footfall() { return mob.footfall(); }
    @Override protected void steps() { mob.stepSound(); }
    @Override protected void calls() { mob.ground().act("greet_call"); }
    @Override protected void cued(Cue what, int tick) {
        if (what == Cue.SNIFF && tick % 12 == 0) mob.voice().breathes(SoundEvents.FOX_SNIFF, .9F, .7F);
        if (tick > 0) return;
        WyvernVoice voice = mob.voice();
        switch (what) {
            case CALL -> voice.mourns();
            case RUMBLE -> voice.hums();
            case GROWL -> voice.says(WyvernVoice.CHARGE, .7F, .72F, 14);
            case ROAR -> voice.roars();
            case CHIRP -> voice.says(WyvernVoice.QUESTION, 1, 1.12F, 20);
            case WHINE -> voice.says(WyvernVoice.QUESTION, .6F, 1.25F, 20);
            case MURMUR -> voice.says(WyvernVoice.TRILL, .7F, .9F, 24);
            case CLACK -> mob.playSound(voice.bite(), .8F, voice.pitch() * 1.1F);
            case SNORT -> voice.breathes(SoundEvents.HORSE_BREATHE, 1, .7F);
            default -> {}
        }
    }

    /** Null when it is not at it. Until it begins it waits where it is. */
    Step step() { return !on() ? null : waitsLying() ? Step.rest(mob.ground().yaw, false) : Step.stand(mob.ground().yaw); }
}
