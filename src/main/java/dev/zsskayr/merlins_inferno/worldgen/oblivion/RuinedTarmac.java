package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.block.tarmac.TarmacWear;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/**
 * The old roads were tarmac, and they have worn for a long time: the tarmac of a ruin's road layer is laid in a stage of
 * wear that changes in patches along the road, mostly cracked or worse. Only the world's seed and the
 * block's column decide it, so no chunk reads another and a ruin looks the same however it is generated.
 */
final class RuinedTarmac {
    /** Where the noise (0.8 patches, 0.2 grain) crosses into the next stage: about 5% intact, 15% worn, 40% cracked, 40% potholed. */
    private static final double[] CUTS = {0.20, 0.33, 0.55};

    private RuinedTarmac() {}

    /** The state a block of a ruin's road layer is laid as: worn tarmac for its tarmac, itself for everything else. */
    static BlockState lay(BlockState piece, int x, int z, long seed) {
        if (!piece.is(ModBlocks.TARMAC.get())) {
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
