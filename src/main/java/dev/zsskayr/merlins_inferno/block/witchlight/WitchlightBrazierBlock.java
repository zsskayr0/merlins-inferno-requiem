package dev.zsskayr.merlins_inferno.block.witchlight;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.zsskayr.merlins_inferno.registry.ModParticles;

/** Stone-footed iron bowl with a bed of Dawn Coal; the fire is the model's animated planes, the particles only accents. */
public class WitchlightBrazierBlock extends WitchlightLightBlock {
    public static final MapCodec<WitchlightBrazierBlock> CODEC = simpleCodec(WitchlightBrazierBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 2, 13), Block.box(5, 2, 5, 11, 8, 11),
            Block.box(2, 8, 2, 14, 13, 14));
    private static final Vec3[] FLAMES = {new Vec3(0.5, 0.95, 0.5)};

    public WitchlightBrazierBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected Vec3[] flames(BlockState state) {
        return FLAMES;
    }

    @Override
    protected float particleChance() {
        return 0.25F;
    }

    @Override
    protected ParticleOptions flameParticle() {
        return ModParticles.WITCHLIGHT_FLAME_TYPE;
    }
}
