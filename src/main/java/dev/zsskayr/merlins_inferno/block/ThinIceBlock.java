package dev.zsskayr.merlins_inferno.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Water that a Boreal's breath has frozen over. It bears one's weight, and is water again when it is broken or the {@link BorealFrostBlock} over it melts. */
public class ThinIceBlock extends HalfTransparentBlock {
    /** Ticks after which it looks for itself whether anything still keeps it cold. */
    private static final int LOOKS = 1200, AGAIN = 200;

    public ThinIceBlock(Properties properties) { super(properties); }

    /** Still water, with nothing else in it. */
    public static boolean freezes(BlockState state) { return state.is(Blocks.WATER) && state.getFluidState().isSource(); }
    /** It is water again, unless frost still lies on it. */
    static void thaw(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof ThinIceBlock && !BreathMarkBlock.kept(level, pos, BorealFrostBlock.class)) melt(level, pos);
    }
    public static void melt(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, level.dimensionType().ultraWarm() ? Blocks.AIR.defaultBlockState() : Blocks.WATER.defaultBlockState(), UPDATE_ALL);
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide && !before.is(this)) level.scheduleTick(pos, this, LOOKS);
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        thaw(level, pos);
        if (level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, AGAIN);
    }
    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        playerWillDestroy(level, pos, state, player);
        return level.setBlock(pos, Fluids.WATER.defaultFluidState().createLegacyBlock(), level.isClientSide ? 11 : 3);
    }
}
