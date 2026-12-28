package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Cue;
import dev.zsskayr.merlins_inferno.entity.creature.scene.HydeBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Together;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** A Hyde's part in what it does with another of its owner's. */
public final class HydeTogether extends Together {
    private final HydeEntity mob;
    private boolean down;

    HydeTogether(HydeEntity mob) {
        super(mob, HydeBreed.HYDE);
        this.mob = mob;
    }
    @Override protected boolean spare() { return mob.behaviour().spare(); }
    @Override protected boolean fit() { return !mob.isLeashed() && mob.hurtTime == 0 && !mob.behaviour().disturbed(); }
    @Override protected boolean lies() { return mob.movementState() == HydeMovementState.LIE; }
    @Override protected boolean stands() { return mob.movementState() == HydeMovementState.IDLE || mob.movementState() == HydeMovementState.SIT; }
    @Override protected boolean asleep() { return false; }
    @Override protected boolean ready() { return mob.movementState() == HydeMovementState.IDLE; }
    @Override protected boolean still() { return mob.groundSpeed() < .02F && mob.getNavigation().isDone(); }
    @Override protected boolean along() { return mob.behaviour().followsOwner(); }
    @Override protected double heading() { return Vec.fromGameYaw(mob.yBodyRot); }
    @Override protected void led(String move, double heading, double pace) {
        mob.behaviour().leaves();
        down = Breed.lies(move);
        mob.yBodyRot = mob.yHeadRot = Vec.toGameYaw(heading);
    }
    @Override protected void released() {
        loosened();
        mob.behaviour().leftOff(down);
        down = false;
    }
    @Override protected double footfall() { return .8 * mob.getScale(); }
    @Override protected void steps() { mob.steps(); }
    /** Its howl, its roar and the snap in a clip are heard with the clip and the face for them. */
    @Override protected void cued(Cue what, int tick) {
        if (what == Cue.SNIFF && tick % 12 == 0) mob.playSound(SoundEvents.FOX_SNIFF, .9F, mob.getVoicePitch() * .8F);
        if (tick > 0) return;
        float weight = Mth.clamp(mob.getScale(), .2F, 1.2F);
        if (what == Cue.THUD) {
            mob.playSound(ModSounds.HYDE_LAND_HARD.get(), .9F * weight, .96F + mob.getRandom().nextFloat() * .08F);
            dust(14, 1.6, .12);
        }
        switch (what) {
            case MURMUR -> mob.playSound(ModSounds.HYDE_NUZZLE.get(), 1, mob.getVoicePitch());
            case GROWL -> mob.playSound(ModSounds.HYDE_GROWL.get(), 1.6F, mob.getVoicePitch());
            case CLACK -> { if (meeting()) mob.playSound(ModSounds.HYDE_BITE.get(), 1.2F, mob.getVoicePitch()); }
            case CHIRP -> mob.playSound(ModSounds.HYDE_QUESTION.get(), 1, mob.getVoicePitch() * 1.08F);
            case WHINE -> mob.playSound(ModSounds.HYDE_QUESTION.get(), .7F, mob.getVoicePitch() * 1.25F);
            case SNORT -> mob.playSound(SoundEvents.HORSE_BREATHE, 1, mob.getVoicePitch() * .75F);
            default -> {}
        }
    }
    @Override protected void calls() { mob.show(HydeLife.Event.JOY); }

    /** How it is while it waits for it, and what it goes on from when it is let go. */
    HydeMovementState pose() { return leads() ? down ? HydeMovementState.LIE : HydeMovementState.IDLE : waitsLying() ? HydeMovementState.LIE : HydeMovementState.IDLE; }
}
