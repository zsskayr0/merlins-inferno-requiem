package dev.zsskayr.merlins_inferno.block.flora;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.IShearable;
import org.jetbrains.annotations.Nullable;

/** The weeds of the river bed. Like seagrass they live only under water, and their blocks are always full of it. */
public class RiverWeedBlock extends FloraBlock implements LiquidBlockContainer, IShearable {
    public static final MapCodec<RiverWeedBlock> CODEC = simpleCodec(RiverWeedBlock::new);

    public RiverWeedBlock(Properties properties) {
        super(properties, CODEC);
    }

    @Override
    public EnumProperty<FloraSpecies> species() {
        return FloraSpecies.RIVER_WEED;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return roots(state, level, pos);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return deep(context.getLevel(), context.getClickedPos()) ? super.getStateForPlacement(context) : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        return flow(super.updateShape(state, side, beside, level, pos, besidePos), level, pos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return Fluids.WATER.getSource(false);
    }

    @Override
    public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        return false;
    }

    private static boolean roots(BlockState state, BlockGetter level, BlockPos pos) {
        return state.isFaceSturdy(level, pos, Direction.UP) && !state.is(Blocks.MAGMA_BLOCK);
    }

    private static boolean deep(LevelReader level, BlockPos pos) {
        FluidState fluid = level.getFluidState(pos);
        return fluid.is(Fluids.WATER) && fluid.getAmount() == 8;
    }

    private static BlockState flow(BlockState state, LevelAccessor level, BlockPos pos) {
        if (!state.isAir()) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return state;
    }

    /** The weed that needs two blocks of water. It has no item of its own: {@link FloraItem} places it. */
    public static class Tall extends TallFloraBlock implements LiquidBlockContainer, IShearable {
        public static final MapCodec<Tall> CODEC = simpleCodec(Tall::new);

        public Tall(Properties properties) {
            super(properties, CODEC);
        }

        @Override
        public EnumProperty<FloraSpecies> species() {
            return FloraSpecies.TALL_RIVER_WEED;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return roots(state, level, pos);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return super.canSurvive(state, level, pos) && (state.getValue(HALF) == DoubleBlockHalf.UPPER || deep(level, pos));
        }

        @Nullable
        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockPos pos = context.getClickedPos();
            return deep(context.getLevel(), pos) && deep(context.getLevel(), pos.above()) ? super.getStateForPlacement(context) : null;
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
            return flow(super.updateShape(state, side, beside, level, pos, besidePos), level, pos);
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return Fluids.WATER.getSource(false);
        }

        @Override
        public boolean canPlaceLiquid(@Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
            return false;
        }

        @Override
        public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
            return false;
        }
    }
}
