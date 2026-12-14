package dev.zsskayr.merlins_inferno.block.witchlight;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;

/**
 * The Evergarden's green fire, Soul Fire's twin: it lives only on {@code witchlight_fire_base_blocks} (Mire Soil, Dawn Coal Block), never
 * spreads, never ticks, and goes out the moment its base is gone. Every vanilla way of lighting a fire lands here on that base
 * (see {@code BaseFireBlockMixin}). Damage is Soul Fire's.
 */
public class WitchlightFireBlock extends BaseFireBlock {
    public static final MapCodec<WitchlightFireBlock> CODEC = simpleCodec(WitchlightFireBlock::new);

    public WitchlightFireBlock(Properties properties) {
        super(properties, 2.0F);
    }

    @Override
    protected MapCodec<? extends BaseFireBlock> codec() {
        return CODEC;
    }

    public static boolean canSurviveOnBlock(BlockState below) {
        return below.is(WitchlightCollection.WITCHLIGHT_FIRE_BASE_BLOCKS);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return this.canSurvive(state, level, pos) ? this.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSurviveOnBlock(level.getBlockState(pos.below()));
    }

    @Override
    protected boolean canBurn(BlockState state) {
        return true;
    }
}
