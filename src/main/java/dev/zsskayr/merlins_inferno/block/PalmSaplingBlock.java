package dev.zsskayr.merlins_inferno.block;

import dev.zsskayr.merlins_inferno.worldgen.ModTreeGrowers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Vanilla sapling growth and bonemeal, with the palm's explicit sand/dirt planting soils. */
public final class PalmSaplingBlock extends SaplingBlock {
    public PalmSaplingBlock(Properties properties) { super(ModTreeGrowers.PALM, properties); }

    public static boolean acceptsSoil(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.ROOTED_DIRT);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return acceptsSoil(state);
    }
}
