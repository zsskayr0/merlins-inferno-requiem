package dev.zsskayr.merlins_inferno.block.witchlight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.registry.ModParticles;

/** A vanilla candle (1-4 per block, lit and snuffed the same way) whose flame burns green. */
public class WitchlightCandleBlock extends CandleBlock {
    public WitchlightCandleBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        for (Vec3 offset : getParticleOffsets(state)) {
            double x = pos.getX() + offset.x;
            double y = pos.getY() + offset.y;
            double z = pos.getZ() + offset.z;
            float f = random.nextFloat();
            if (f < 0.3F) {
                level.addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
                if (f < 0.17F) {
                    level.playLocalSound(x + 0.5, y + 0.5, z + 0.5, SoundEvents.CANDLE_AMBIENT, SoundSource.BLOCKS,
                            1.0F + random.nextFloat(), random.nextFloat() * 0.7F + 0.3F, false);
                }
            }
            level.addParticle(ModParticles.SMALL_WITCHLIGHT_FLAME_TYPE, x, y, z, 0.0, 0.0, 0.0);
        }
    }
}
