package dev.zsskayr.merlins_inferno.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Mire Soil: the Gloommire's soft mud, as heavy as soul sand: whoever walks on it sinks two pixels (its floor lies
 * lower, as the Mouth Block's does when it opens) and wades at soul sand's pace, but is never held. Boots with
 * Druid's Touch walk it as Soul Speed walks soul sand: no slowing, and a stride a little quicker than on firm ground
 * (see {@link dev.zsskayr.merlins_inferno.event.MireStride}). Its shape for light and faces stays a full block.
 */
public class MireSoilBlock extends Block {
    private static final VoxelShape SUNK = Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0);

    public MireSoilBlock(Properties properties) {
        super(properties);
    }

    /** Soul sand's speed factor. */
    public static final float SLOW = 0.4F;

    @Override
    public void stepOn(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.Entity entity) {
        if (entity instanceof dev.zsskayr.merlins_inferno.entity.HydeEntity) {
            // Broad traction paws: the species neither sinks nor slows.
        } else if (entity instanceof net.minecraft.world.entity.LivingEntity living && dev.zsskayr.merlins_inferno.event.MireStride.striding(living)) {
            dev.zsskayr.merlins_inferno.event.MireStride.stride(living);
        } else {
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(SLOW, 1.0, SLOW));
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // A Hyde's broad paws stay on top of the mud.
        if (context instanceof net.minecraft.world.phys.shapes.EntityCollisionContext entity
                && entity.getEntity() instanceof dev.zsskayr.merlins_inferno.entity.HydeEntity) return Shapes.block();
        return SUNK;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 0.2F;
    }
}
