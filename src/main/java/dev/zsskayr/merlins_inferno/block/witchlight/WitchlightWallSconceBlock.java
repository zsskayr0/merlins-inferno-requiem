package dev.zsskayr.merlins_inferno.block.witchlight;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wall form of the Witchlight Torch (adaptive Dawn light, see {@link DawnLighting}): an iron plate and collar hold it 5px out, leaning 22.5 degrees away from the wall. */
public class WitchlightWallSconceBlock extends WallTorchBlock {
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(
            Direction.EAST, Block.box(0, 2, 4, 11, 16, 12),
            Direction.WEST, Block.box(5, 2, 4, 16, 16, 12),
            Direction.SOUTH, Block.box(4, 2, 0, 12, 16, 11),
            Direction.NORTH, Block.box(4, 2, 5, 12, 16, 16)));
    private final SimpleParticleType flame;

    public WitchlightWallSconceBlock(SimpleParticleType flame, Properties properties) {
        super(flame, properties);
        this.flame = flame;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DawnLighting.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(DawnLighting.LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null
                : state.setValue(DawnLighting.LIT, DawnLighting.litOnPlacement(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        DawnLighting.onPlace(state, level, pos, oldState);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DawnLighting.check(state, level, pos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        DawnLighting.bootstrap(state, level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(DawnLighting.LIT)) return;
        Direction facing = state.getValue(FACING);
        double out = 7.3 / 16 - 0.5;
        double x = pos.getX() + 0.5 + out * facing.getStepX();
        double y = pos.getY() + 15.5 / 16;
        double z = pos.getZ() + 0.5 + out * facing.getStepZ();
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
        level.addParticle(this.flame, x, y, z, 0.0, 0.0, 0.0);
    }
}
