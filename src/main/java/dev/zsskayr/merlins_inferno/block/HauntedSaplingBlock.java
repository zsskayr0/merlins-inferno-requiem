package dev.zsskayr.merlins_inferno.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.registry.ModTags;
import dev.zsskayr.merlins_inferno.worldgen.ModTreeGrowers;

/** Grows a Haunted Tree; takes root only in netherrack and the nyliums, like the trees in the Oblivion Forest. */
public final class HauntedSaplingBlock extends SaplingBlock {
    public HauntedSaplingBlock(Properties properties) {
        super(ModTreeGrowers.HAUNTED, properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(ModTags.Blocks.HAUNTED_TREE_SOIL);
    }
}
