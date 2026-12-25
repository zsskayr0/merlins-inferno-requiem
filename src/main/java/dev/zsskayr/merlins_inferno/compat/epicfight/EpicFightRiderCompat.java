package dev.zsskayr.merlins_inferno.compat.epicfight;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;

/**
 * Epic Fight draws a player with a body of its own, sat as in a boat, which knows nothing of these mounts' seats, reins and
 * postures, nor of the pencil of an unseen wyvern's rider. Whoever is on one is left to the game's drawing. No blow is lost:
 * Epic Fight has none from the back of an animal that does not jump as a horse does. Only loaded when Epic Fight is present.
 */
public final class EpicFightRiderCompat {
    private EpicFightRiderCompat() {}

    public static void register() {
        EpicFightClientEventHooks.Render.VALIDATE_PLAYER_MODEL_TO_RENDER.registerEvent(event -> {
            if (event.getPlayerPatch().getOriginal().getVehicle() instanceof CreatureMount) event.setShouldRender(false);
        });
    }
}
