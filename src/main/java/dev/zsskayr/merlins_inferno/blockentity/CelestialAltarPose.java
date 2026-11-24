package dev.zsskayr.merlins_inferno.blockentity;

import software.bernie.geckolib.animatable.GeoBlockEntity;

/**
 * What the shared altar renderer ({@code client.CelestialAltarRenderer}) needs to know about an altar drawn with the
 * celestial altar model: the Sacred Altar of the church and the Virtue Altar both are. The cross turns to the nearest
 * player, and the crystal's glow follows the clip that is playing.
 */
public interface CelestialAltarPose extends GeoBlockEntity {
    /** Client only: where the cross currently looks (radians, in the model's frame) and when that was last updated (ms). */
    float crossYaw();

    void setCrossYaw(float yaw);

    long crossClock();

    void setCrossClock(long clock);

    /** The altar is awake - idle motion or a ritual - so the cross may turn to the players. */
    boolean isAwakeClip(float partialTick);

    /** 1 while the glow is lit; less while it fades out or in. */
    double glowScale(float partialTick);

    /** Seconds into the clip that is playing, for the glow's resonance. */
    double clipSeconds(float partialTick);

    /** The ritual clip is playing (the glow speeds up and flashes). */
    boolean isInActivation(float partialTick);
}
