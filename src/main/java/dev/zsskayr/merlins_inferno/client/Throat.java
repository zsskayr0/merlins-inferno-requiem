package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/** Something a creature says: goes along with it, and dies away in a few ticks when it is cut short. */
final class Throat extends AbstractTickableSoundInstance {
    /** The recording a creature was last heard in. */
    static final class Last { private ResourceLocation file; }

    private final LivingEntity who;
    private final Last last;
    private boolean hushed;

    Throat(LivingEntity who, Last last, SoundEvent sound, float volume, float pitch) {
        super(sound, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.who = who;
        this.last = last;
        this.volume = volume;
        this.pitch = pitch;
        follow();
    }
    void hush() { hushed = true; }

    /** Never the same recording twice running, where there is another. */
    @Override public WeighedSoundEvents resolve(SoundManager manager) {
        var found = super.resolve(manager);
        for (int i = 0; i < 6 && found != null && sound.getLocation().equals(last.file); i++) sound = found.getSound(random);
        last.file = sound.getLocation();
        return found;
    }
    private void follow() {
        x = who.getX();
        y = who.getY() + who.getBbHeight() * .7;
        z = who.getZ();
    }
    @Override public void tick() {
        if (who.isRemoved()) hushed = true;
        else follow();
        if (hushed && (volume = Math.min(1, volume) - .22F) <= 0) stop();
    }
}
