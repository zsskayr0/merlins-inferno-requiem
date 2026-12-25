package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/** The rush of air past a flying wyvern. Past the barrier it is left behind, and there is almost nothing to hear. */
final class WyvernWind extends AbstractTickableSoundInstance {
    private final WyvernEntity mob;

    WyvernWind(WyvernEntity mob) {
        super(ModSounds.WYVERN_WIND.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.mob = mob;
        looping = true;
        delay = 0;
        volume = .01F;
        tick();
    }
    @Override public boolean canStartSilent() { return true; }
    @Override public void tick() {
        FlightState now = mob.moment();
        if (mob.isRemoved() || !mob.flying() || now == null) {
            stop();
            return;
        }
        x = mob.getX();
        y = mob.getY();
        z = mob.getZ();
        double V = mob.species().drawn(Vec.len(now.v));
        float goal = (float) (now.has(FlightState.SUPERSONIC) ? .06 : Math.min(.95, V * V / 2400));
        volume += (goal - volume) * .25F;
        pitch = (float) (.65 + V / 95 + now.buffet * .25);
    }
}
