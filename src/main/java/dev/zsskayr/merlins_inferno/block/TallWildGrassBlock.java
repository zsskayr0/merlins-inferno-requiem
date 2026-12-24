package dev.zsskayr.merlins_inferno.block;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * Two blocks of long grass, as vanilla tall grass. DoublePlantBlock gives both halves the same model seed, so the halves of a
 * weighted variant always meet.
 */
public class TallWildGrassBlock extends DoublePlantBlock {
    public static final MapCodec<TallWildGrassBlock> CODEC = simpleCodec(TallWildGrassBlock::new);

    public TallWildGrassBlock(Properties properties) {
        super(WildGrassBlock.squareInSnow(properties));
        registerDefaultState(defaultBlockState().setValue(WildGrassBlock.SNOW, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WildGrassBlock.SNOW);
    }

    @Override
    public MapCodec<TallWildGrassBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(ModBlocks.MIRE_SOIL.get());
    }
}
