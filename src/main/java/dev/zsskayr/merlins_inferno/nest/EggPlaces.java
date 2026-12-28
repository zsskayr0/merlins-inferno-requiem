package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Where each kind of egg comes along: in its own nest, or in a place like those its kind nests in. */
public final class EggPlaces {
    /** Over this the wind is a Tempest's. */
    public static final int HIGH = 120;
    static final int HOT = 4, COLD = 4, GREEN = 6;
    /** How much sooner in a nest, and how much more for each other egg beside it. */
    static final double NESTED = 1.25, TOGETHER = .1;

    private EggPlaces() {}

    /** How fast it comes along there, 1 being its own time; 0 when the place is wrong and it only waits. */
    static double speed(Level level, BlockPos pos, WyvernSpecies species) {
        double nest = NestBlockEntity.warmth(level, pos, species);
        return Math.max(nest, wild(level, pos, species));
    }
    static double nested(int eggs) { return NESTED * (1 + TOGETHER * (eggs - 1)); }
    private static double wild(Level level, BlockPos pos, WyvernSpecies species) {
        BlockState under = level.getBlockState(pos.below());
        return switch (species) {
            case SOLSTICE -> count(level, pos, 2, EggPlaces::hot) >= HOT ? 1 : 0;
            case TEMPEST -> pos.getY() < HIGH || !level.canSeeSky(pos) ? 0 : level.isThundering() ? 2 : 1;
            case VERDANT -> under.is(Blocks.MOSS_BLOCK) && count(level, pos, 3, EggPlaces::green) >= GREEN ? 1 : 0;
            case BOREAL -> cold(under) && count(level, pos, 2, EggPlaces::cold) >= COLD && count(level, pos, 3, EggPlaces::hot) == 0 ? 1 : 0;
        };
    }
    static boolean hot(BlockState state) {
        return state.getFluidState().is(FluidTags.LAVA) || state.getBlock() instanceof MagmaBlock || state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state);
    }
    static boolean cold(BlockState state) { return state.is(BlockTags.ICE) || state.is(BlockTags.SNOW); }
    static boolean green(BlockState state) { return state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.getBlock() instanceof BushBlock; }
    private static int count(Level level, BlockPos pos, int far, Predicate<BlockState> what) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-far, -far, -far), pos.offset(far, far, far))) if (what.test(level.getBlockState(p))) n++;
        return n;
    }
}
