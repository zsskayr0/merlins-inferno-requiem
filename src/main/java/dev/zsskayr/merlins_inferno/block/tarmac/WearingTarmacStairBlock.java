package dev.zsskayr.merlins_inferno.block.tarmac;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/** Stairs of tarmac that wear; see {@link TarmacWear}. */
public class WearingTarmacStairBlock extends StairBlock {
    public WearingTarmacStairBlock(BlockState base, Properties properties) {
        super(base, properties);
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
