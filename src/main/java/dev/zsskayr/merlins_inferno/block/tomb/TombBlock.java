package dev.zsskayr.merlins_inferno.block.tomb;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * A Gloommire tomb: a headstone or monument. It holds nothing; geometries with a blank plaque or candle stubs get a
 * block entity at their origin for the epitaph and the candles, the rest are plain blocks.
 */
public abstract class TombBlock extends FuneraryBlock {
    protected TombBlock(FuneraryLayout layout, Properties properties) {
        super(layout, properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isOrigin(state) && (plaques(state).length > 0 || sockets(state).length > 0) ? new TombBlockEntity(pos, state) : null;
    }

    // --- one class per size, because each size has its own set of properties ---

    public static class Small extends TombBlock {
        public Small(Properties properties) {
            super(FuneraryLayout.TOMB_SMALL, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.TOMB_SMALL.define(builder);
        }
    }

    public static class Standard extends TombBlock {
        public Standard(Properties properties) {
            super(FuneraryLayout.TOMB_STANDARD, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.TOMB_STANDARD.define(builder);
        }
    }

    public static class Grand extends TombBlock {
        public Grand(Properties properties) {
            super(FuneraryLayout.TOMB_GRAND, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.TOMB_GRAND.define(builder);
        }
    }

    public static class Monumental extends TombBlock {
        public Monumental(Properties properties) {
            super(FuneraryLayout.TOMB_MONUMENTAL, properties);
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            FuneraryLayout.TOMB_MONUMENTAL.define(builder);
        }
    }
}
