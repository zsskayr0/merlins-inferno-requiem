package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Shared bits of the dungeon pieces: a position hash for deterministic per-block chances, and the masonry palette. */
final class Masonry {
    private Masonry() {
    }

    /** A stable value in [0, 1) for this block, seed and purpose: the same world always weathers the same way. */
    static float roll(long seed, BlockPos pos, int salt) {
        long h = seed ^ (pos.asLong() * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 40) / (float) (1L << 24);
    }

    static BlockState wall(long seed, BlockPos pos) {
        float r = roll(seed, pos, 1);
        if (r < 0.25F) {
            return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        }
        if (r < 0.42F) {
            return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        }
        if (r < 0.48F) {
            return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        }
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    static BlockState floor(long seed, BlockPos pos) {
        float r = roll(seed, pos, 2);
        if (r < 0.3F) {
            return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        }
        if (r < 0.5F) {
            return Blocks.DEEPSLATE_TILES.defaultBlockState();
        }
        if (r < 0.62F) {
            return Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
        }
        if (r < 0.78F) {
            return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    static BlockState vault(long seed, BlockPos pos, Direction facing) {
        BlockState s = (roll(seed, pos, 3) < 0.3F ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS).defaultBlockState();
        return s.setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, Half.TOP);
    }

    static BlockState step(long seed, BlockPos pos, Direction facing) {
        BlockState s = (roll(seed, pos, 4) < 0.3F ? Blocks.MOSSY_STONE_BRICK_STAIRS : Blocks.STONE_BRICK_STAIRS).defaultBlockState();
        return s.setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, Half.BOTTOM);
    }

    static void set(WorldGenLevel level, BoundingBox box, BlockPos pos, BlockState state) {
        if (box.isInside(pos)) {
            level.setBlock(pos, state, 2);
        }
    }
}
