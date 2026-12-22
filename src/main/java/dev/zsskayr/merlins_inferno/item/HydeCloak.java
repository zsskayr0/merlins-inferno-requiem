package dev.zsskayr.merlins_inferno.item;

import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import dev.zsskayr.merlins_inferno.compat.OptionalCurios;
import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * Hyde Cloak: the pelt of a thing born in fire, worn on the back. Its wearer never burns, by flame or by lava (Soul
 * Lava is no flame and burns on), and runs as a Hyde does where a Hyde runs best. See {@code event.HydeCloakHandler}.
 */
public final class HydeCloak {
    /** What a Hyde's own feet gain on soul ground; the cloak gives the same on soul ground and on a Hyde road. */
    public static final double STRIDE = .4;

    private HydeCloak() {
    }

    /** With Curios the cloak must be in a Curios slot; without it, anywhere in the inventory counts. */
    public static boolean wearing(Player player) {
        if (!ModList.get().isLoaded("curios")) return player.getInventory().contains(stack -> stack.is(ModItems.HYDE_CLOAK.get()));
        for (var stack : OptionalCurios.equipped(player)) if (stack.is(ModItems.HYDE_CLOAK.get())) return true;
        return false;
    }

    /** Worn and meant to be seen: with Curios, the slot's eye is on. */
    public static boolean shown(Player player) {
        if (!ModList.get().isLoaded("curios")) return wearing(player);
        for (var stack : OptionalCurios.visible(player)) if (stack.is(ModItems.HYDE_CLOAK.get())) return true;
        return false;
    }
}
