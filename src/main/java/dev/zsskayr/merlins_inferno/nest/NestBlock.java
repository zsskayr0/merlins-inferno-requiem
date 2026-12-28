package dev.zsskayr.merlins_inferno.nest;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A bowl of twigs that is fed with blocks and builds a wyvern's nest of them round itself. See {@link NestBlockEntity}. */
public class NestBlock extends BaseEntityBlock {
    /** Whose nest it is to be; plain until it is chosen. */
    public enum Kind implements StringRepresentable {
        PLAIN, SOLSTICE, TEMPEST, BOREAL, VERDANT;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
        static Kind of(WyvernSpecies species) { return species == null ? PLAIN : valueOf(species.name()); }
    }
    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final MapCodec<NestBlock> CODEC = simpleCodec(NestBlock::new);
    /** Wider than a block: the largest egg fits in it. */
    private static final VoxelShape SHAPE = Shapes.join(Block.box(-5, 0, -5, 21, 7, 21), Block.box(-3, 2, -3, 19, 7, 19), BooleanOp.ONLY_FIRST);

    public NestBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, Kind.PLAIN).setValue(FACING, Direction.SOUTH));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(KIND, FACING); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    /** The nest opens towards whoever set it down. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof NestBlockEntity nest)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.getItem() instanceof WyvernEggItem egg) {
            // what is left of the last one is cleared out
            if (level.getBlockState(pos.above()).getBlock() instanceof WyvernEggBlock && !WyvernEggBlock.lies(level, pos.above())) level.removeBlock(pos.above(), false);
            BlockPlaceContext on = new BlockPlaceContext(player, hand, stack, new BlockHitResult(pos.above().getBottomCenter(), Direction.UP, pos.above(), false));
            return egg.place(on).consumesAction() ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.FAIL;
        }
        if (nest.takes(stack, player) <= 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            int given = nest.give(stack, player);
            stack.consume(given, player);
            nest.tell(player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (WyvernEggBlock.lies(level, pos.above())) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof NestBlockEntity nest) nest.open((ServerPlayer) player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** What was handed over and is not in the nest yet comes back with it; the nest itself stays as it is. */
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new java.util.ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY) instanceof NestBlockEntity nest) drops.addAll(nest.leftovers());
        return drops;
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NestBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, NestContent.NEST_ENTITY.get(), level.isClientSide ? (l, pos, s, nest) -> nest.clientTick() : (l, pos, s, nest) -> nest.tick((ServerLevel) l));
    }
    static Component name(NestPlan.Material material) { return Component.translatable("nest.merlins_inferno." + material.id()); }
}
