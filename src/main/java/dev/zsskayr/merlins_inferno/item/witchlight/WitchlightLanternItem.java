package dev.zsskayr.merlins_inferno.item.witchlight;

import org.joml.Vector3f;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** Witchlight Lantern item. The two public methods match Iris' IrisItemLightProvider, which Iris adds to every item. */
public class WitchlightLanternItem extends BlockItem {
    public static final int LIGHT = 14;

    public WitchlightLanternItem(Block block, Properties properties) {
        super(block, properties);
    }

    public int getLightEmission(Player player, ItemStack stack) {
        return WitchlightCarriedLight.emission(player, LIGHT);
    }

    public Vector3f getLightColor(Player player, ItemStack stack) {
        return WitchlightCarriedLight.COLOR;
    }
}
