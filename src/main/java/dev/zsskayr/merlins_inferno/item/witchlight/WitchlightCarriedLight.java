package dev.zsskayr.merlins_inferno.item.witchlight;

import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import net.minecraft.world.entity.player.Player;

/**
 * Hand light of a Witchlight item under Iris shaders (read through Iris' item light hook, see the items): the pack lights the
 * player's hand itself. The server decides when the Dawn flame burns and which light source to use.
 */
public final class WitchlightCarriedLight {
    /** The Witchlight flame #65C99A. */
    public static final Vector3f COLOR = new Vector3f(0x65 / 255F, 0xC9 / 255F, 0x9A / 255F);

    private WitchlightCarriedLight() {}

    public static int emission(Player player, int light) {
        return player == null ? light : Math.min(light, player.getData(ModAttachments.WITCHLIGHT_HAND_LIGHT));
    }
}
