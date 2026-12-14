package dev.zsskayr.merlins_inferno.block.witchlight;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.zsskayr.merlins_inferno.event.LanternLure;

/**
 * Slim open-cage lantern (coal head + Witchlight flame inside) with three mounts: standing on a floor, hanging from a ceiling or a chain (any block that supports its
 * centre, like vanilla lanterns), or on a wall from an iron arm. FACING is the way the lantern faces; for the wall mount that is
 * away from the wall.
 */
public class WitchlightLanternBlock extends FaceAttachedHorizontalDirectionalBlock {
    public static final MapCodec<WitchlightLanternBlock> CODEC = simpleCodec(WitchlightLanternBlock::new);
    private static final VoxelShape FLOOR = Shapes.or(Block.box(4, 0, 4, 12, 14, 12), Block.box(7, 14, 7, 9, 16, 9));
    private static final VoxelShape CEILING = Shapes.or(Block.box(4, 1, 4, 12, 15, 12), Block.box(7, 15, 7, 9, 16, 9));
    private static final float LURE_CHANCE = 0.5F;
    private static final Map<Direction, VoxelShape> WALL = new EnumMap<>(Direction.class);

    static {
        VoxelShape body = Block.box(4, 0, 4, 12, 14, 12);
        WALL.put(Direction.NORTH, Shapes.or(body, Block.box(6, 4, 8, 10, 15, 16)));
        WALL.put(Direction.SOUTH, Shapes.or(body, Block.box(6, 4, 0, 10, 15, 8)));
        WALL.put(Direction.WEST, Shapes.or(body, Block.box(8, 4, 6, 16, 15, 10)));
        WALL.put(Direction.EAST, Shapes.or(body, Block.box(0, 4, 6, 8, 15, 10)));
    }

    public WitchlightLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACE, AttachFace.FLOOR).setValue(FACING, Direction.NORTH)
                .setValue(DawnLighting.LIT, false));
    }

    @Override
    protected MapCodec<? extends FaceAttachedHorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, DawnLighting.LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null
                : state.setValue(DawnLighting.LIT, DawnLighting.litOnPlacement(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        DawnLighting.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DawnLighting.check(state, level, pos);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> Block.canSupportCenter(level, pos.below(), Direction.UP);
            case CEILING -> Block.canSupportCenter(level, pos.above(), Direction.DOWN);
            case WALL -> {
                Direction facing = state.getValue(FACING);
                BlockPos wall = pos.relative(facing.getOpposite());
                yield level.getBlockState(wall).isFaceSturdy(level, wall, facing);
            }
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACE)) {
            case FLOOR -> FLOOR;
            case CEILING -> CEILING;
            case WALL -> WALL.get(state.getValue(FACING));
        };
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    /** Starts the Dawn check cycle if none is booked; at night a burning lantern now and then lures the undead (LanternLure). */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DawnLighting.bootstrap(state, level, pos);
        if (state.getValue(DawnLighting.LIT) && level.isNight() && random.nextFloat() < LURE_CHANCE) LanternLure.lureAt(level, pos);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
