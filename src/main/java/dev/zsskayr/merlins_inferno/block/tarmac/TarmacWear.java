package dev.zsskayr.merlins_inferno.block.tarmac;

import dev.zsskayr.merlins_inferno.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * How tarmac breaks up: intact (0), worn (1), cracked (2), potholed (3). A random tick moves a block one stage on, with the
 * configured chance scaled by how hard the road is hit where the block stands; the last stage stops ticking and nothing is
 * ever removed, so a road never opens under anyone. The stage is only a block state: the client draws it over the top face
 * (see {@code client/TarmacWearOverlayModel}).
 */
public final class TarmacWear {
    public static final int LAST_STAGE = 3;
    public static final IntegerProperty WEAR = IntegerProperty.create("wear", 0, LAST_STAGE);
    /** Roads wear in patches, not block by block: the pace changes smoothly over about this many blocks. */
    private static final int PATCH = 6;
    private static final double SLOWEST = 0.25, FASTEST = 1.75;

    private TarmacWear() {}

    public static boolean canWear(BlockState state) {
        return state.getValue(WEAR) < LAST_STAGE;
    }

    public static void wear(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextDouble() < Config.tarmacWearChance * pace(pos)) {
            level.setBlock(pos, state.setValue(WEAR, state.getValue(WEAR) + 1), Block.UPDATE_CLIENTS);
        }
    }

    /** From {@link #SLOWEST} to {@link #FASTEST} times the configured chance, in patches. */
    static double pace(BlockPos pos) {
        return SLOWEST + (FASTEST - SLOWEST) * patch(pos.getX(), pos.getZ(), 0);
    }

    /** Smooth value noise over the ground plane, in [0, 1): it changes over about {@link #PATCH} blocks, differently for each salt. */
    public static double patch(int blockX, int blockZ, long salt) {
        double x = (double) blockX / PATCH, z = (double) blockZ / PATCH;
        int x0 = Mth.floor(x), z0 = Mth.floor(z);
        double fx = smooth(x - x0), fz = smooth(z - z0);
        double north = Mth.lerp(fx, corner(x0, z0, salt), corner(x0 + 1, z0, salt));
        double south = Mth.lerp(fx, corner(x0, z0 + 1, salt), corner(x0 + 1, z0 + 1, salt));
        return Mth.lerp(fz, north, south);
    }

    /** White noise in [0, 1) for one block, to break up the patches. */
    public static double grain(int blockX, int blockZ, long salt) {
        return corner(blockX, blockZ, salt ^ 0x55);
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double corner(int x, int z, long salt) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ salt;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }
}
