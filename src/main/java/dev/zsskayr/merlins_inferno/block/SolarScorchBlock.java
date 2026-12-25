package dev.zsskayr.merlins_inferno.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathType;

/**
 * The mark of a Solstice's fire: white-hot, then embers, then soot. The first two hurt whoever steps on them, as magma does, and
 * set them alight while it is white-hot. Flames stand on much of it, which are its own and neither spread nor burn anything down.
 */
public class SolarScorchBlock extends BreathMarkBlock {
    public static final MapCodec<SolarScorchBlock> CODEC = simpleCodec(SolarScorchBlock::new);
    /** Seconds it is white-hot, embers and soot. */
    public static final int HOT = 6, EMBERS = 34, SOOT = 190;

    public static final BooleanProperty FLAMES = BooleanProperty.create("flames");
    /** How likely flames stand up where the fire comes first, and with every lick of it after that; and how likely they outlast the white heat. */
    private static final float CATCHES = .3F, CATCHES_ON = .06F, STAYS = .7F;
    /** Ticks they go on over the embers, at the least and at the most. */
    private static final int FLAMES_LEAST = 60, FLAMES_MOST = 280;
    /** Seconds somebody burns after a step on it. */
    private static final int BURNS = 3;

    public SolarScorchBlock(Properties properties) {
        super(properties, HOT, EMBERS, SOOT);
        registerDefaultState(defaultBlockState().setValue(FLAMES, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FLAMES);
    }
    /** The fire that is drawn on it: on the ground when it has any, else up its walls. */
    public static BlockState flames(BlockState state) {
        BlockState fire = Blocks.FIRE.defaultBlockState();
        if (!hasFace(state, Direction.DOWN)) for (Direction face : Direction.values()) if (face != Direction.DOWN) fire = fire.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face), hasFace(state, face));
        return fire;
    }
    @Override public BlockState licked(BlockState now, BlockState was, ServerLevel level, BlockPos pos, float strength) {
        now = super.licked(now, was, level, pos, strength);
        if (level.isRainingAt(pos)) return now;
        boolean there = was.is(this) && active(was);
        return now.setValue(FLAMES, there && was.getValue(FLAMES) || level.random.nextFloat() < (there ? CATCHES_ON : CATCHES) * (.6F + strength * .6F));
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(FLAMES)) {
            super.tick(state, level, pos, random);
            return;
        }
        boolean stay = state.getValue(STAGE) == Stage.FRESH && random.nextFloat() < STAYS && !level.isRainingAt(pos);
        // they go out one after the other, and the embers under them last on
        level.setBlock(pos, state.setValue(STAGE, Stage.FADING).setValue(FLAMES, stay), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        level.scheduleTick(pos, this, stay ? random.nextIntBetweenInclusive(FLAMES_LEAST, FLAMES_MOST) : ticks(Stage.FADING, .1F + random.nextFloat() * .5F));
    }
    @Override protected MapCodec<SolarScorchBlock> codec() { return CODEC; }

    @Override protected boolean holds(BlockState on) { return !on.is(BlockTags.ICE) && !on.is(BlockTags.SNOW) && !(on.getBlock() instanceof BorealIceBlock) && !(on.getBlock() instanceof ThinIceBlock); }
    @Override public void release(ServerLevel level, BlockPos behind) { MoltenStoneBlock.cool(level, behind); }
    /** Its flames go first. */
    @Override public void quench(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getValue(FLAMES)) level.setBlock(pos, state.setValue(FLAMES, false), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        else super.quench(level, pos, state);
    }
    @Override protected void touch(Level level, LivingEntity who, Stage stage) {
        if (who.isSteppingCarefully() || who.fireImmune()) return;
        who.hurt(level.damageSources().hotFloor(), 1);
        if (stage == Stage.FRESH) who.igniteForSeconds(BURNS);
    }
    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (level.isClientSide || !state.getValue(FLAMES) || entity.fireImmune() || !(entity instanceof LivingEntity)) return; // in the flames themselves, creeping or not
        entity.hurt(level.damageSources().inFire(), 1);
        entity.igniteForSeconds(BURNS);
    }
    @Override public PathType getBlockPathType(BlockState state, BlockGetter level, BlockPos pos, Mob mob) { return active(state) && hasFace(state, Direction.DOWN) ? PathType.DAMAGE_FIRE : null; }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(FLAMES)) {
            if (random.nextInt(60) == 0) level.playLocalSound(pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, .7F + random.nextFloat() * .5F, .5F + random.nextFloat() * .6F, false);
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + random.nextDouble(), pos.getY() + .5 + random.nextDouble() * .5, pos.getZ() + random.nextDouble(), 0, 0, 0);
        }
        if (!active(state) || !hasFace(state, Direction.DOWN) || random.nextInt(state.getValue(STAGE) == Stage.FRESH ? 6 : 14) != 0) return;
        level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, pos.getX() + random.nextDouble(), pos.getY() + .08, pos.getZ() + random.nextDouble(), 0, .02, 0);
    }
}
