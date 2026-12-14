package dev.zsskayr.merlins_inferno.block;

import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Quicksilt: the Gloommire's sinking mud. A creature that steps in finds no floor: it goes down slowly through the
 * silt (held the way the Mouth Block holds a mob, with {@code makeStuckInBlock}), wading at a crawl, and a pocket two
 * blocks deep closes over a player's head. There is no jumping out of it. The silt can be climbed like a ladder, but
 * only where it meets firm ground: one has to struggle across to the edge and haul oneself up against the bank, which
 * takes a while, all the more with monsters about. Items and other things rest on it as on any block.
 */
public class QuicksiltBlock extends Block {
    /** How much of its motion a creature in the silt keeps each tick: a crawl sideways, a slow sinking. */
    private static final Vec3 HOLD = new Vec3(0.45, 0.25, 0.45);

    public QuicksiltBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext entityContext && entityContext.getEntity() instanceof LivingEntity living
                && !(living instanceof HydeEntity)) {
            return Shapes.empty();
        }
        return Shapes.block();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity) || entity instanceof HydeEntity) {
            return;
        }
        entity.makeStuckInBlock(state, HOLD);
        if (!level.isClientSide && level.random.nextInt(30) == 0) {
            level.playSound(null, pos, SoundEvents.MUD_STEP, SoundSource.BLOCKS, 0.6F, 0.6F + level.random.nextFloat() * 0.2F);
        }
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        if (entity instanceof HydeEntity) return false;
        // climbing only works pressed against firm ground: the bank of the pocket, not more silt
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (!(beside.getBlock() instanceof QuicksiltBlock) && beside.isFaceSturdy(level, pos.relative(side), side.getOpposite())) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return false;
    }
}
