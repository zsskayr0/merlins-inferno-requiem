package dev.zsskayr.merlins_inferno.block.witchlight;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/** Two-block Fae Flora: a vanilla tall flower that also roots in Gloommire mud. Bone meal drops a copy. */
public class FaeTallHerbBlock extends TallFlowerBlock {
    public FaeTallHerbBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND) || state.is(ModBlocks.MIRE_SOIL.get());
    }
}
