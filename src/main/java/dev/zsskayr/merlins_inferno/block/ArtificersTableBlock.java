package dev.zsskayr.merlins_inferno.block;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.menu.ArtificersMenu;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** The Artificer's Table, two blocks wide. It holds nothing. Its sides are named as whoever stands before it sees them. */
public class ArtificersTableBlock extends HorizontalDirectionalBlock {
    public enum Side implements StringRepresentable {
        LEFT, RIGHT;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        Side other() { return this == LEFT ? RIGHT : LEFT; }
    }
    public static final MapCodec<ArtificersTableBlock> CODEC = simpleCodec(ArtificersTableBlock::new);
    public static final EnumProperty<Side> SIDE = EnumProperty.create("side", Side.class);
    /** By side, then by {@link Direction#get2DDataValue}: legs, top, and the shelf or the drawers. What lies on the top is left out. */
    private static final VoxelShape[][] SHAPES = {
            turned(Shapes.or(box(0, 13, 0, 16, 16, 16), box(13, 0, 0, 16, 13, 3), box(13, 0, 13, 16, 13, 16), box(0, 4, 1, 15, 6, 15))),
            turned(Shapes.or(box(0, 13, 0, 16, 16, 16), box(0, 0, 0, 3, 13, 3), box(0, 0, 13, 3, 13, 16), box(11, 0, 0, 14, 13, 3), box(11, 0, 13, 14, 13, 16), box(3, 3, 1, 11, 13, 15)))};

    public ArtificersTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIDE, Side.LEFT));
    }
    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, SIDE); }

    /** A shape drawn facing north, turned to each way. */
    private static VoxelShape[] turned(VoxelShape north) {
        VoxelShape[] all = new VoxelShape[4];
        Direction facing = Direction.NORTH;
        for (int i = 0; i < 4; i++, facing = facing.getClockWise()) {
            all[facing.get2DDataValue()] = north;
            VoxelShape next = Shapes.empty();
            for (AABB b : north.toAabbs()) next = Shapes.or(next, Shapes.box(1 - b.maxZ, b.minY, b.minX, 1 - b.minZ, b.maxY, b.maxX));
            north = next;
        }
        return all;
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(SIDE).ordinal()][state.getValue(FACING).get2DDataValue()];
    }
    @Override protected boolean isPathfindable(BlockState state, PathComputationType type) { return false; }

    /** The way from one half to the other. */
    static Direction toOther(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(SIDE) == Side.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
    }

    /** The middle of the whole table, from either half. */
    public static Vec3 middle(BlockState state, BlockPos pos) { return pos.getCenter().add(Vec3.atLowerCornerOf(toOther(state).getNormal()).scale(.5)); }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new ArtificersMenu(id, inventory, pos), getName()), buf -> buf.writeBlockPos(pos));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** It is laid from the block aimed at to the right, or to the left where there is no room on that side. */
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        for (Side side : Side.values()) {
            BlockState half = state.setValue(SIDE, side);
            BlockPos other = context.getClickedPos().relative(toOther(half));
            if (context.getLevel().getBlockState(other).canBeReplaced(context) && context.getLevel().getWorldBorder().isWithinBounds(other)) return half;
        }
        return null;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        level.setBlock(pos.relative(toOther(state)), state.setValue(SIDE, state.getValue(SIDE).other()), UPDATE_ALL);
        level.blockUpdated(pos, Blocks.AIR);
        state.updateNeighbourShapes(level, pos, UPDATE_ALL);
    }
    /** One half does not stand without the other. */
    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction != toOther(state)) return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        boolean whole = neighbor.is(this) && neighbor.getValue(SIDE) != state.getValue(SIDE) && neighbor.getValue(FACING) == state.getValue(FACING);
        return whole ? state : Blocks.AIR.defaultBlockState();
    }
    /** Only the left half leaves the table: in creative it goes first, so that breaking the right one leaves none. */
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(SIDE) == Side.RIGHT) {
            BlockPos other = pos.relative(toOther(state));
            BlockState left = level.getBlockState(other);
            if (left.is(this) && left.getValue(SIDE) == Side.LEFT) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, other, Block.getId(left));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(SIDE, state.getValue(SIDE).other());
    }
}
