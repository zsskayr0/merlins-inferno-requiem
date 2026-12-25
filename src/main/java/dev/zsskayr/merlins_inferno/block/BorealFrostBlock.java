package dev.zsskayr.merlins_inferno.block;

import com.mojang.serialization.MapCodec;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The mark of a Boreal's breath: thick ice, then rime, then wet ground. One slips on it as on ice; the thick ice slows whoever the cold can touch, and hurts nobody. */
public class BorealFrostBlock extends BreathMarkBlock {
    public static final MapCodec<BorealFrostBlock> CODEC = simpleCodec(BorealFrostBlock::new);
    /** Seconds it is thick, rime and wet. */
    public static final int THICK = 15, RIME = 60, WET = 65;
    /** How slippery it is while there is any ice in it, as ice is. */
    private static final float SLIPPERY = .98F;
    /** Ticks somebody is still slow after a step on it. */
    private static final int SLOWS = 15;

    public BorealFrostBlock(Properties properties) { super(properties, THICK, RIME, WET); }
    @Override protected MapCodec<BorealFrostBlock> codec() { return CODEC; }

    @Override protected boolean holds(BlockState on) { return !on.is(BlockTags.ICE) && !on.is(BlockTags.SNOW) && !(on.getBlock() instanceof BorealIceBlock); }
    @Override public void release(ServerLevel level, BlockPos behind) { ThinIceBlock.thaw(level, behind); }
    /** What is left of the hold that {@code who} has on the ground, which holds as well as {@code ground} where nothing lies on it. */
    public static float grip(LivingEntity who, float ground) {
        BlockState on = who.level().getBlockState(who.blockPosition());
        return on.getBlock() instanceof BorealFrostBlock && active(on) && hasFace(on, Direction.DOWN) && !ofTheNorth(who) ? Math.max(ground, SLIPPERY) : ground;
    }
    private static boolean ofTheNorth(LivingEntity who) { return who instanceof WyvernEntity wyvern && wyvern.kind() == WyvernSpecies.BOREAL; }
    @Override protected void touch(Level level, LivingEntity who, Stage stage) {
        if (stage == Stage.FRESH && who.canFreeze() && !ofTheNorth(who)) who.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOWS, 1, false, false));
    }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(STAGE) != Stage.FRESH || !hasFace(state, Direction.DOWN) || random.nextInt(12) != 0) return;
        level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + random.nextDouble(), pos.getY() + .1, pos.getZ() + random.nextDouble(), 0, .015, 0);
    }
}
