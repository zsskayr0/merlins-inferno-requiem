package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Cue;
import dev.zsskayr.merlins_inferno.entity.creature.scene.KrandalBreed;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Together;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.function.Supplier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;

/** A Krandal's part in what it does with another of its owner's: on dry ground, or where it is at home. */
public final class KrandalTogether extends Together {
    private final KrandalEntity mob;
    private boolean down, gait;
    private double pace, tilt;
    private Medium medium = Medium.LAND;

    KrandalTogether(KrandalEntity mob) {
        super(mob, KrandalBreed.KRANDAL);
        this.mob = mob;
    }
    @Override protected boolean spare() { return mob.behaviour().spare(); }
    @Override protected boolean fit() {
        return mob.hurtTime == 0 && !mob.staggers() && !mob.combat().busy() && !mob.taming().yielding();
    }
    @Override protected boolean dry() { return mob.medium() == Medium.LAND && !mob.isInLava(); }
    @Override protected boolean afloat() { return mob.medium().lava() && mob.getFluidHeight(FluidTags.LAVA) > 0; }
    @Override protected boolean tadpole() { return mob.tadpole(); }
    @Override protected boolean lies() { return mob.mood().lying() && !mob.acting(); }
    @Override protected boolean stands() { return !mob.mood().lying() && still(); }
    @Override protected boolean asleep() { return false; }
    @Override protected boolean ready() { return !mob.mood().lying() && !mob.acting(); }
    @Override protected boolean still() { return Math.abs(mob.pace()) < .02; }
    @Override protected boolean along() { return mob.goesAlong(); }
    @Override protected double heading() { return Vec.fromGameYaw(mob.getYRot()); }
    @Override protected void led(String move, double heading, double pace) {
        down = Breed.lies(move);
        gait = move.equals("walk") || move.equals("run");
        this.pace = pace / 20;
        mob.bears(down ? KrandalMood.REST : KrandalMood.NEUTRAL);
        medium = Medium.LAND;
        tilt = 0;
    }
    @Override protected void floated(double over, double tilt) {
        double size = mob.getScale();
        medium = over > -WADE_DEPTH * .5 * size ? Medium.AIR : over < -DEEP_BELOW * size ? Medium.DEEP : Medium.SURFACE;
        this.tilt = tilt;
    }
    /** Where that has it now, and how far its nose is up, in radians. */
    Medium medium() { return medium; }
    double tilt() { return tilt; }
    @Override protected void released() {
        loosened();
        mob.behaviour().leftOff(down);
        down = false;
        pace = tilt = 0;
    }
    /** Blocks a tick that it goes at. */
    double pace() { return pace; }

    @Override protected double footfall() { return 1.1 * mob.getScale(); }
    /** Those of its gaits are heard where they are seen. */
    @Override protected void steps() { if (!gait) sound(ModSounds.KRANDAL_STEP, .5F, 1); }
    @Override protected void calls() { mob.play(KrandalClip.JAW_CLACK); }
    @Override protected void cued(Cue what, int tick) {
        switch (what) {
            case CLACK -> { if (tick == 0) sound(ModSounds.KRANDAL_CLACK, 1.6F, 1); }
            case RATTLE -> { if (tick == 0) sound(ModSounds.KRANDAL_SWEEP, 1.2F, 1); }
            case THUD -> {
                if (tick > 0 || medium != Medium.LAND) return; // back in the lava it is heard as anything that goes into that
                sound(ModSounds.KRANDAL_LAND, .7F, 1);
                dust(14, 2.6, .12);
            }
            case RUMBLE -> {
                if (tick == 0) sound(ModSounds.KRANDAL_GROWL, .8F, .55F);
                if (tick % 2 == 0) dust(6, 4.5, .05);
            }
            case GROWL -> { if (tick == 0) sound(ModSounds.KRANDAL_GROWL, 1.4F, .9F); }
            case ROAR -> { if (tick == 0) sound(ModSounds.KRANDAL_ROAR, 4, 1); }
            case CHIRP -> { if (tick == 0) sound(ModSounds.KRANDAL_CHIRP, 1, 1); }
            case WHINE -> { if (tick == 0) sound(ModSounds.KRANDAL_WHINE, 1, 1); }
            case SNIFF -> { if (tick % 14 == 0) sound(() -> SoundEvents.FOX_SNIFF, 1, .55F); }
            case SNORT -> { if (tick == 0) sound(() -> SoundEvents.HORSE_BREATHE, 1.2F, .55F); }
            case MURMUR -> { if (tick == 0) sound(ModSounds.KRANDAL_MURMUR, .9F, 1); }
            case CALL -> {}
        }
    }
    private void sound(Supplier<SoundEvent> sound, float volume, float pitch) {
        mob.playSound(sound.get(), volume * Mth.clamp(Mth.sqrt(mob.getScale()), .35F, 1.4F), mob.getVoicePitch() * pitch * (.95F + mob.getRandom().nextFloat() * .1F));
    }
}
