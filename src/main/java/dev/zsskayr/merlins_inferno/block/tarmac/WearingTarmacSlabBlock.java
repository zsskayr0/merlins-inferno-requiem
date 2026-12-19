package dev.zsskayr.merlins_inferno.block.tarmac;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** A slab of tarmac that wears; see {@link TarmacWear}. */
public class WearingTarmacSlabBlock extends SlabBlock {
    public WearingTarmacSlabBlock(Properties properties) {
        super(properties);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TarmacWear.WEAR);
    }

    @Override protected boolean isRandomlyTicking(BlockState state) {
        return TarmacWear.canWear(state);
    }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        TarmacWear.wear(state, level, pos, random);
    }
}
