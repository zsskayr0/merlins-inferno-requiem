package dev.zsskayr.merlins_inferno.block.witchlight;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/** Two-block Fae Flora: a vanilla tall flower that also roots in Gloommire mud. Bone meal drops a copy. */
public class FaeTallHerbBlock extends TallFlowerBlock {
    private static final VoxelShape BOTTOM = box(1, 0, 1, 15, 16, 15);
    private final VoxelShape top;

    /** Takes the height of the upper half, in pixels. */
    public FaeTallHerbBlock(Properties properties, int topHeight) {
        super(properties);
        top = box(1, 0, 1, 15, topHeight, 15);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? top : BOTTOM;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(Blocks.FARMLAND) || state.is(ModBlocks.MIRE_SOIL.get());
    }
}
