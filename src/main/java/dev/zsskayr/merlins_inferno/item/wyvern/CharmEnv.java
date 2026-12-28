package dev.zsskayr.merlins_inferno.item.wyvern;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What the land round somebody is like, to the things that fill from it. */
final class CharmEnv {
    private CharmEnv() {}

    static boolean green(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) || state.is(Blocks.VINE) || state.is(BlockTags.FLOWERS);
    }
    /** Plants or leaves within reach of them, not the mere turf under their feet. */
    static boolean amidGreen(Level level, BlockPos at) {
        for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1)))
            if (green(level.getBlockState(near))) return true;
        return false;
    }
    static boolean onSoil(Level level, BlockPos at) {
        BlockState under = level.getBlockState(at.below());
        return under.is(BlockTags.DIRT) || under.is(BlockTags.LEAVES) || under.is(Blocks.MOSS_BLOCK);
    }
    static boolean cold(Level level, BlockPos at) { return level.getBiome(at).value().coldEnoughToSnow(at); }
    static boolean hot(Level level) { return level.dimensionType().ultraWarm(); }
}
