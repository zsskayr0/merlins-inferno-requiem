package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;

/** What a Nest block sounds like while it builds, each kind of nest in its own way. */
final class NestSounds {
    private NestSounds() {}

    /** A block on its way. */
    static SoundEvent coming(WyvernSpecies kind) {
        return (switch (kind) {
            case SOLSTICE -> ModSounds.NEST_COMING_SOLSTICE;
            case TEMPEST -> ModSounds.NEST_COMING_TEMPEST;
            case VERDANT -> ModSounds.NEST_COMING_VERDANT;
            case BOREAL -> ModSounds.NEST_COMING_BOREAL;
        }).get();
    }
    static SoundEvent lands(WyvernSpecies kind) {
        return (switch (kind) {
            case SOLSTICE -> ModSounds.NEST_LAND_SOLSTICE;
            case TEMPEST -> ModSounds.NEST_LAND_TEMPEST;
            case VERDANT -> ModSounds.NEST_LAND_VERDANT;
            case BOREAL -> ModSounds.NEST_LAND_BOREAL;
        }).get();
    }
    /** All of it stands. */
    static SoundEvent whole(WyvernSpecies kind) {
        return (switch (kind) {
            case SOLSTICE -> ModSounds.NEST_WHOLE_SOLSTICE;
            case TEMPEST -> ModSounds.NEST_WHOLE_TEMPEST;
            case VERDANT -> ModSounds.NEST_WHOLE_VERDANT;
            case BOREAL -> ModSounds.NEST_WHOLE_BOREAL;
        }).get();
    }
}
