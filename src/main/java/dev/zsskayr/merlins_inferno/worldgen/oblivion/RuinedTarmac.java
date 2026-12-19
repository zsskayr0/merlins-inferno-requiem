package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.block.tarmac.TarmacWear;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/**
 * The old roads were tarmac, and they have worn for a long time: the polished carmite of a ruin's road surface is laid as
 * tarmac in a stage of wear that changes in patches along the road, mostly worn or worse. Only the world's seed and the
 * block's column decide it, so no chunk reads another and a ruin looks the same however it is generated.
 */
final class RuinedTarmac {
    /** Where the noise (0.8 patches, 0.2 grain) crosses into the next stage: about 10% intact, 25% worn, 35% cracked, 30% potholed. */
    private static final double[] CUTS = {0.26, 0.42, 0.61};

    private RuinedTarmac() {}

    /** The state a ruin's block is laid as: tarmac for its road surface, itself for everything else. */
    static BlockState lay(BlockState piece, int x, int z, long seed) {
        if (!piece.is(ModBlocks.POLISHED_CARMITE.get())) {
            return piece;
        }
        double n = 0.8 * TarmacWear.patch(x, z, seed) + 0.2 * TarmacWear.grain(x, z, seed);
        int stage = 0;
        while (stage < CUTS.length && n >= CUTS[stage]) {
            stage++;
        }
        return ModBlocks.TARMAC.get().defaultBlockState().setValue(TarmacWear.WEAR, stage);
    }
}
