package dev.zsskayr.merlins_inferno.block;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Falls like sand and sets into cement on its own, without water. It cures over two random ticks (a bit over two minutes on
 * average, different for each block): a scheduled tick would collide with the one gravity needs.
 */
public class CementPowderBlock extends FallingBlock {
    public static final MapCodec<CementPowderBlock> CODEC = simpleCodec(CementPowderBlock::new);
    public static final IntegerProperty AGE = BlockStateProperties.AGE_1;

    public CementPowderBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override protected MapCodec<CementPowderBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState next = state.getValue(AGE) == 0 ? state.setValue(AGE, 1) : ModBlocks.CEMENT.get().defaultBlockState();
        level.setBlock(pos, next, Block.UPDATE_CLIENTS);
    }

    @Override public int getDustColor(BlockState state, BlockGetter level, BlockPos pos) { return 0xB3AB9D; }
}
