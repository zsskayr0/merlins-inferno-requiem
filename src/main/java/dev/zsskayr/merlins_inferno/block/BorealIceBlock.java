package dev.zsskayr.merlins_inferno.block;

import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a Boreal Wyvern's breath leaves standing. It only ever takes the place of nothing, of water or of a small plant, which
 * it gives back; each block of it has a time of its own, cracks and is gone, so that a wall crumbles and never vanishes.
 */
public class BorealIceBlock extends Block {
    /** What it stands in the place of. */
    public enum Under implements StringRepresentable {
        AIR(Blocks.AIR), WATER(Blocks.WATER), GRASS(Blocks.SHORT_GRASS), FERN(Blocks.FERN), SNOW(Blocks.SNOW), DEAD_BUSH(Blocks.DEAD_BUSH);
        final Block block;
        Under(Block block) { this.block = block; }
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
        /** Null for what it must leave alone. */
        static Under of(BlockState state) {
            if (state.isAir() || state.is(net.minecraft.tags.BlockTags.FIRE) || state.getBlock() instanceof BreathMarkBlock) return AIR;
            if (state.is(Blocks.WATER)) return state.getFluidState().isSource() ? WATER : AIR; // what flows comes back by itself
            for (Under one : values()) if (one != AIR && one != WATER && state == one.block.defaultBlockState()) return one;
            return null;
        }
    }
    public static final EnumProperty<Under> UNDER = EnumProperty.create("under", Under.class);
    /** Closed about somebody: clear, and sooner gone. */
    public static final BooleanProperty CLEAR = BooleanProperty.create("clear");
    /** How far it has cracked, before it goes. */
    public static final IntegerProperty CRACKS = IntegerProperty.create("cracks", 0, 3);
    /** Ticks that it stands, at the least and at the most, and those between two cracks. */
    public static final int LASTS = 600, LONGEST = 900, HELD = 200, CRACKING = 16;

    public BorealIceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(UNDER, Under.AIR).setValue(CLEAR, false).setValue(CRACKS, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(UNDER, CLEAR, CRACKS); }

    /** Whether there is room for it there. */
    public static boolean fits(BlockState state) { return Under.of(state) != null; }
    public BlockState instead(BlockState state, boolean clear) { return defaultBlockState().setValue(UNDER, Under.of(state)).setValue(CLEAR, clear); }

    /** Ticks until it begins to crack, so that the last of it is gone within its time. */
    static int stands(boolean clear, RandomSource random) { return (clear ? HELD - random.nextInt(20) : random.nextIntBetweenInclusive(LASTS, LONGEST)) - 4 * CRACKING; }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide && !before.is(this)) level.scheduleTick(pos, this, stands(state.getValue(CLEAR), level.random));
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int cracks = state.getValue(CRACKS);
        if (cracks == 3) {
            thaw(level, pos, state);
            return;
        }
        level.setBlock(pos, state.setValue(CRACKS, cracks + 1), 2);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 3, .3, .3, .3, .02);
        if (cracks == 0 && random.nextInt(8) == 0) level.playSound(null, pos, ModSounds.BOREAL_ICE_CRACK.get(), SoundSource.BLOCKS, .8F, .9F + random.nextFloat() * .2F);
        level.scheduleTick(pos, this, CRACKING - 3 + random.nextInt(7));
    }
    /** It is gone, and what was there is back. */
    public static void thaw(ServerLevel level, BlockPos pos, BlockState state) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 10, .3, .3, .3, .05);
        BlockState back = under(state);
        level.setBlock(pos, back.canSurvive(level, pos) ? back : Blocks.AIR.defaultBlockState(), 3);
    }
    private static BlockState under(BlockState state) { return state.getValue(UNDER).block.defaultBlockState(); }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player, boolean willHarvest, net.minecraft.world.level.material.FluidState fluid) {
        playerWillDestroy(level, pos, state, player);
        return level.setBlock(pos, state.getValue(UNDER) == Under.WATER ? Fluids.WATER.defaultFluidState().createLegacyBlock() : Blocks.AIR.defaultBlockState(), level.isClientSide ? 11 : 3);
    }

    // seen through where it is clear, and never its inner faces
    @Override protected boolean skipRendering(BlockState state, BlockState next, Direction side) {
        return next.is(this) && (!next.getValue(CLEAR) || state.getValue(CLEAR)) || super.skipRendering(state, next, side);
    }
    @Override protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return state.getValue(CLEAR) ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
    }
    @Override protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) { return state.getValue(CLEAR) ? 1 : .6F; }
    @Override protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) { return state.getValue(CLEAR); }
}
