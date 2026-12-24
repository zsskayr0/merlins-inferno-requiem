package dev.zsskayr.merlins_inferno.block.witchlight;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import dev.zsskayr.merlins_inferno.registry.ModParticles;

/**
 * Fae mushroom: lives on dirt and fungal soils in any light, or on any solid block in the dark, and creeps to nearby spots on its
 * own like a vanilla mushroom (at most five in a 9x3x9 box). Bone meal plants one more nearby.
 */
public class FaeMushroomBlock extends FaeHerbBlock {
    public static final MapCodec<FaeMushroomBlock> CODEC = simpleCodec(FaeMushroomBlock::new);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public FaeMushroomBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Spores drift up from the caps, more of them in the dark. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(level.getMaxLocalRawBrightness(pos) < 8 ? 3 : 8) != 0) return;
        level.addParticle(ModParticles.WITCHSPORE.get(), pos.getX() + random.nextDouble(), pos.getY() + 0.5 + random.nextDouble() * 0.5,
                pos.getZ() + random.nextDouble(), 0, 0, 0);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState ground = level.getBlockState(below);
        if (ground.is(BlockTags.MUSHROOM_GROW_BLOCK) || mayPlaceOn(ground, level, below)) {
            return true;
        }
        return level.getRawBrightness(pos, 0) < 13 && ground.isSolidRender(level, below);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(25) != 0) {
            return;
        }
        int room = 5;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, 1, 4))) {
            if (level.getBlockState(near).is(this) && --room <= 0) {
                return;
            }
        }
        BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(2) - random.nextInt(2), random.nextInt(3) - 1);
        if (level.isEmptyBlock(target) && state.canSurvive(level, target)) {
            level.setBlock(target, state, Block.UPDATE_CLIENTS);
        }
    }
}
