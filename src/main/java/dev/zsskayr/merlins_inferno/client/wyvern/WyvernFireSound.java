package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * The stream of fire, or of frost, or of spring: it catches, roars for as long as it is blown, and goes out. The three events list their takes in the
 * same order, so that one seed picks the same take for all three.
 */
public final class WyvernFireSound extends AbstractTickableSoundInstance {
    private final WyvernEntity mob;
    private final long seed;
    private boolean out;

    private WyvernFireSound(WyvernEntity mob, long seed) {
        super(of(mob, ModSounds.WYVERN_FIRE, ModSounds.BOREAL_FROST, ModSounds.VERDANT_GAS), SoundSource.NEUTRAL, RandomSource.create(seed));
        this.mob = mob;
        this.seed = seed;
        looping = true;
        delay = 0;
        volume = .01F;
        follow();
    }
    public static void light(WyvernEntity mob) {
        long seed = mob.getRandom().nextLong();
        Minecraft.getInstance().getSoundManager().play(once(mob, of(mob, ModSounds.WYVERN_FIRE_START, ModSounds.BOREAL_FROST_START, ModSounds.VERDANT_GAS_START), seed));
        Minecraft.getInstance().getSoundManager().play(new WyvernFireSound(mob, seed));
    }
    private static SoundEvent of(WyvernEntity mob, Supplier<SoundEvent> fire, Supplier<SoundEvent> ice, Supplier<SoundEvent> spring) {
        return (mob.kind().breath.ice() ? ice : mob.kind().breath.spring() ? spring : fire).get();
    }
    private static EntityBoundSoundInstance once(WyvernEntity mob, SoundEvent sound, long seed) {
        return new EntityBoundSoundInstance(sound, SoundSource.NEUTRAL, 1, 1, mob, seed);
    }
    @Override public boolean canStartSilent() { return true; }
    @Override public void tick() {
        if (mob.isRemoved()) {
            stop();
            return;
        }
        follow();
        if (!out && !mob.streaming()) {
            out = true;
            // queued, not played: the engine is going through its ticking sounds right now, and one more among them would crash the game
            Minecraft.getInstance().getSoundManager().queueTickingSound(once(mob, of(mob, ModSounds.WYVERN_FIRE_END, ModSounds.BOREAL_FROST_END, ModSounds.VERDANT_GAS_END), seed));
        }
        volume = out ? volume - .16F : Math.min(.9F, volume + .1F);
        if (volume <= 0) stop();
    }
    private void follow() {
        x = mob.getX();
        y = mob.getY();
        z = mob.getZ();
    }
}
