package dev.zsskayr.merlins_inferno.block.tomb;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A tomb or sarcophagus origin block entity that keeps the candles stood on its wax stubs. */
public interface CandleHolder {
    CandleSockets candles();

    /** Saves and sends the candles to the clients that see this monument. */
    default void candlesChanged() {
        BlockEntity be = (BlockEntity) this;
        be.setChanged();
        if (be.getLevel() != null) {
            BlockState state = be.getBlockState();
            be.getLevel().sendBlockUpdated(be.getBlockPos(), state, state, Block.UPDATE_CLIENTS);
        }
    }
}
