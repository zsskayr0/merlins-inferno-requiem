package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A tomb or sarcophagus origin block entity that keeps an epitaph for its blank plaque. */
public interface EpitaphHolder {
    Inscription inscription();

    @Nullable
    default TombEpitaph epitaph() {
        return inscription().epitaph();
    }

    /** The plaques of this block's geometry; empty when it has no blank plaque to write on. */
    default double[][] plaques() {
        BlockState state = ((BlockEntity) this).getBlockState();
        return state.getBlock() instanceof FuneraryBlock block ? block.plaques(state) : new double[0][];
    }

    /** Carves the epitaph if there is a plaque and nothing was ever written on it. */
    default boolean carve(boolean ancient, List<String> lines) {
        if (plaques().length == 0 || !inscription().carve(ancient, lines)) {
            return false;
        }
        BlockEntity be = (BlockEntity) this;
        be.setChanged();
        if (be.getLevel() != null) {
            BlockState state = be.getBlockState();
            be.getLevel().sendBlockUpdated(be.getBlockPos(), state, state, Block.UPDATE_CLIENTS);
        }
        return true;
    }
}
