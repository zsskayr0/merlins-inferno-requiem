package dev.zsskayr.merlins_inferno.block.witchlight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Standing Witchlight Torch (adaptive Dawn light, see {@link DawnLighting}): a banded handle topped by a basket of flared iron prongs around a coal head. Wall form: {@link WitchlightWallSconceBlock}. */
public class WitchlightSconceBlock extends TorchBlock {
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 15, 11);
    private final SimpleParticleType flame;

    public WitchlightSconceBlock(SimpleParticleType flame, Properties properties) {
        super(flame, properties);
        this.flame = flame;
        registerDefaultState(stateDefinition.any().setValue(DawnLighting.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DawnLighting.LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(DawnLighting.LIT, DawnLighting.litOnPlacement(context.getLevel(), context.getClickedPos()));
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
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(DawnLighting.LIT)) return;
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 14.0 / 16;
        double z = pos.getZ() + 0.5;
        level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
        level.addParticle(this.flame, x, y, z, 0.0, 0.0, 0.0);
    }
}
