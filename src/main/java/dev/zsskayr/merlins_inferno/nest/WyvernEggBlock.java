package dev.zsskayr.merlins_inferno.nest;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A planted egg. Nothing cracks it; an empty hand takes it up, and with nothing under it, it falls. */
public class WyvernEggBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** How far one set on a Nest block sinks into it. */
    public static final double SUNK = 13.5 / 16;

    public final WyvernSpecies species;
    private final VoxelShape shape, sunk;

    public WyvernEggBlock(WyvernSpecies species, Properties properties) {
        super(properties);
        this.species = species;
        VoxelShape all = Shapes.empty();
        for (int[] b : EggShape.BOXES.get(species)) all = Shapes.or(all, Block.box(8 - b[2] / 2.0, b[0], 8 - b[2] / 2.0, 8 + b[2] / 2.0, b[1], 8 + b[2] / 2.0));
        shape = all.optimize();
        sunk = shape.move(0, -SUNK, 0);
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(p -> new WyvernEggBlock(species, p)); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(WATERLOGGED); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    public static boolean inNest(BlockGetter level, BlockPos pos) { return level.getBlockState(pos.below()).getBlock() instanceof NestBlock; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // off the server's own thread a look at the world may wait for its chunk, and the chunk for whoever looks
        if (level instanceof ServerLevel here && !here.getServer().isSameThread()) return shape;
        return level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg && egg.opened() ? Shapes.empty() : inNest(level, pos) ? sunk : shape;
    }
    /** Asked by the light, on a thread of its own and while chunks are still being made: by the shape it would look at the block below, and never come back. */
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return !state.getValue(WATERLOGGED); }
    /** Whether an egg lies there, and not only what is left of one that hatched. */
    static boolean lies(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof WyvernEggBlock && !(level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg && egg.over());
    }
    private static boolean hatches(BlockGetter level, BlockPos pos) { return level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg && egg.hatches(); }
    /** What is left of one gives way to anything set there. */
    @Override protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) { return !lies(context.getLevel(), context.getClickedPos()) && !context.getItemInHand().is(asItem()); }
    @Override public boolean hasDynamicShape() { return true; }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
    }
    @Override protected FluidState getFluidState(BlockState state) { return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state); }
    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos, BlockPos from) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        if (side == Direction.DOWN) level.scheduleTick(pos, this, 2);
        return state;
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) { level.scheduleTick(pos, this, 2); }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this) && level instanceof ServerLevel here) EggWatch.of(here.getServer()).forget(net.minecraft.core.GlobalPos.of(level.dimension(), pos));
        super.onRemove(state, level, pos, now, moved);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (hatches(level, pos)) return;
        if (!FallingBlock.isFree(level.getBlockState(pos.below())) || pos.getY() < level.getMinBuildHeight()) return;
        robbed(level, pos, level.getNearestPlayer(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 12, false)); // the ground was dug from under it
        level.addFreshEntity(LooseEgg.at(level, pos.getBottomCenter(), take(level, pos)));
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity by, ItemStack stack) {
        if (level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg && by instanceof Player player && !level.isClientSide) egg.plantedBy(player);
    }

    /** With something in the other hand, one who crouches would pass over the block. */
    static boolean crouches(Level level, BlockPos pos, Player player) {
        return player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && level.getBlockState(pos).getBlock() instanceof WyvernEggBlock;
    }
    /** Up into the arms again, if both are free of another. One that lies in a Nest is only looked at, unless they crouch. */
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (hatches(level, pos) || !player.getMainHandItem().isEmpty() || EggCarrying.carries(player)) return InteractionResult.PASS;
        if (player instanceof net.minecraft.server.level.ServerPlayer looks && !player.isSecondaryUseActive() && level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg
                && !egg.data().waits() && NestBlockEntity.about(level, pos)) {
            dev.zsskayr.merlins_inferno.menu.EggMenu.open(looks, egg);
            return InteractionResult.CONSUME;
        }
        if (!level.isClientSide) {
            robbed(level, pos, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, take(level, pos));
            level.playSound(null, pos, dev.zsskayr.merlins_inferno.registry.ModSounds.EGG_LIFT.get(), net.minecraft.sounds.SoundSource.BLOCKS, .6F, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    /** Those of a wild nest do not let anybody have an egg of theirs. {@code by}: whose doing it was, or null. */
    private static void robbed(Level level, BlockPos pos, Player by) {
        if (level instanceof ServerLevel here && level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg && egg.data().waits())
            dev.zsskayr.merlins_inferno.entity.wyvern.NestFamily.robbed(here, pos, by);
    }
    /** One laid in the wild, set down there. */
    public void lay(LevelAccessor level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg) egg.set(EggData.wild(species, random));
    }
    /** The same of two that live there. */
    public void lay(LevelAccessor level, BlockPos pos, dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn line, RandomSource random) {
        level.setBlock(pos, defaultBlockState(), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg) egg.set(EggData.wild(line, random));
    }
    /** The egg that was there, with all that it holds, and the place left as it was before it. */
    ItemStack take(Level level, BlockPos pos) {
        EggData data = level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg ? egg.data() : EggData.plain(species);
        level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
        return NestContent.egg(species, data);
    }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof WyvernEggBlockEntity egg ? NestContent.egg(species, egg.data()) : super.getCloneItemStack(level, pos, state);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WyvernEggBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, NestContent.EGG_ENTITY.get(), level.isClientSide ? (l, pos, s, egg) -> egg.clientTick() : (l, pos, s, egg) -> egg.tick((ServerLevel) l));
    }
}
