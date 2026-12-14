package dev.zsskayr.merlins_inferno.item.witchlight;

import org.joml.Vector3f;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;

/** Witchlight Torch item. The two public methods match Iris' IrisItemLightProvider, which Iris adds to every item. */
public class WitchlightTorchItem extends StandingAndWallBlockItem {
    public static final int LIGHT = 12;

    public WitchlightTorchItem(Block block, Block wallBlock, Properties properties) {
        super(block, wallBlock, properties, Direction.DOWN);
    }

    public int getLightEmission(Player player, ItemStack stack) {
        return WitchlightCarriedLight.emission(player, LIGHT);
    }

    public Vector3f getLightColor(Player player, ItemStack stack) {
        return WitchlightCarriedLight.COLOR;
    }
}
