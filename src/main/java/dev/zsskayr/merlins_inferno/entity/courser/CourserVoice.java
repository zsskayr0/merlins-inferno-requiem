package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;

/**
 * What a Courser is heard as, where the server knows of it; what goes with a clip is heard by {@code client.CourserHeard}. The young have a voice of
 * their own.
 */
final class CourserVoice {
    private CourserVoice() {}

    static SoundEvent murmur(CourserEntity mob) { return mob.small() ? ModSounds.COURSER_CHIRP.get() : ModSounds.COURSER_MURMUR.get(); }
    static SoundEvent call(CourserEntity mob) { return mob.small() ? ModSounds.COURSER_LOST.get() : ModSounds.COURSER_CALL.get(); }
    static SoundEvent angry(CourserEntity mob) { return mob.small() ? ModSounds.COURSER_LOST.get() : ModSounds.COURSER_WARN.get(); }
    static SoundEvent snort() { return ModSounds.COURSER_SNORT.get(); }
    static SoundEvent sniff() { return ModSounds.COURSER_SNIFF.get(); }
    static SoundEvent hurt() { return ModSounds.COURSER_HURT.get(); }
    static SoundEvent death() { return ModSounds.COURSER_DEATH.get(); }
    static SoundEvent chew() { return ModSounds.COURSER_CHEW.get(); }
    static SoundEvent brake() { return ModSounds.COURSER_BRAKE.get(); }
    static SoundEvent leap() { return ModSounds.COURSER_JUMP.get(); }
    static SoundEvent land(boolean heavy) { return heavy ? ModSounds.COURSER_LAND_HEAVY.get() : ModSounds.COURSER_LAND.get(); }
    /** Its head against something: only a grown male has antlers to be heard. */
    static SoundEvent butts(CourserEntity mob) { return mob.female() || mob.small() ? ModSounds.COURSER_LAND.get() : ModSounds.COURSER_ANTLERS.get(); }
}
