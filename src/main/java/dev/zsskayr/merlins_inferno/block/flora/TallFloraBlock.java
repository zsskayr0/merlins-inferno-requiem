package dev.zsskayr.merlins_inferno.block.flora;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A family of decorative plants two blocks tall. Both halves share one model seed, so they always turn the same way. */
public abstract class TallFloraBlock extends DoublePlantBlock implements FloraFamily {
    private final MapCodec<? extends TallFloraBlock> codec;

    protected TallFloraBlock(Properties properties, MapCodec<? extends TallFloraBlock> codec) {
        super(properties);
        this.codec = codec;
    }

    @Override
    public MapCodec<? extends DoublePlantBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        if (species().getPossibleValues().size() > 1) builder.add(species());
    }

    /** As vanilla, but the upper half is of the same species. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        BlockPos above = pos.above();
        level.setBlock(above, copyWaterloggedFrom(level, above, state.setValue(HALF, DoubleBlockHalf.UPPER)), UPDATE_ALL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FloraBlock.outline(speciesOf(state));
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(ModBlocks.MIRE_SOIL.get());
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return stackOf(state);
    }

    /** The wildflowers that need two blocks. It has no item of its own: {@link FloraItem} places it. */
    public static class TallWildflowers extends TallFloraBlock {
        public static final MapCodec<TallWildflowers> CODEC = simpleCodec(TallWildflowers::new);

        public TallWildflowers(Properties properties) {
            super(properties, CODEC);
        }

        @Override
        public EnumProperty<FloraSpecies> species() {
            return FloraSpecies.TALL_WILDFLOWERS;
        }
    }

    /** Grows on the banks and with its foot in water one block deep. */
    public static class Reeds extends TallFloraBlock implements SimpleWaterloggedBlock {
        public static final MapCodec<Reeds> CODEC = simpleCodec(Reeds::new);
        public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

        public Reeds(Properties properties) {
            super(properties, CODEC);
            registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false));
        }

        @Override
        public EnumProperty<FloraSpecies> species() {
            return FloraSpecies.REEDS;
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(WATERLOGGED);
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return super.mayPlaceOn(state, level, pos) || state.is(BlockTags.SAND) || state.is(Blocks.CLAY) || state.is(Blocks.GRAVEL)
                    || state.is(ModTags.Blocks.RIVER_PEBBLES);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockPos pos = context.getClickedPos();
            BlockState state = super.getStateForPlacement(context);
            return state == null || !context.getLevel().getFluidState(pos.above()).isEmpty()
                    ? null : copyWaterloggedFrom(context.getLevel(), pos, state);
        }

        @Override
        protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
            if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return super.updateShape(state, side, beside, level, pos, besidePos);
        }

        @Override
        protected FluidState getFluidState(BlockState state) {
            return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
        }
    }
}
