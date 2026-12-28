package dev.zsskayr.merlins_inferno.worldgen.feature;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.flora.HangingVerdantVineBlock;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.VineHang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** One Verdant Vine under a low Rowanwood branch of the Emerald Grove, its coil ready, if the chunk has such a branch. The trees are structures, so they stand by now. */
public final class HangingVineFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<Biome> GROVE = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "emerald_grove"));
    /** Columns looked at before giving up. */
    private static final int TRIES = 24;

    public HangingVineFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        for (int i = 0; i < TRIES; i++) {
            int x = (context.origin().getX() & ~15) + context.random().nextInt(16), z = (context.origin().getZ() & ~15) + context.random().nextInt(16);
            if (hang(context.level(), x, z, context.random().nextFloat())) return true;
        }
        return false;
    }

    private static boolean hang(WorldGenLevel level, int x, int z, float roll) {
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), free = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, ground, z);
        // flowers may stand under it, water may not
        while (free <= VineHang.HIGH && (free < 2 ? passable(level.getBlockState(pos)) : level.isEmptyBlock(pos))) pos.setY(ground + ++free);
        int length = VineHang.length(free, roll);
        if (length == 0) return false;
        BlockState branch = level.getBlockState(pos);
        if (!branch.is(ModBlocks.ROWANWOOD_LEAVES.get()) && !branch.is(ModBlocks.ROWANWOOD_WOOD.get()) && !branch.is(ModBlocks.ROWANWOOD_LOG.get())) return false;
        if (!level.getBiome(pos).is(GROVE)) return false;
        BlockState vine = ModBlocks.HANGING_VERDANT_VINE.get().defaultBlockState();
        for (int i = 1; i <= length; i++) {
            HangingVerdantVineBlock.Part part = i == length ? HangingVerdantVineBlock.Part.READY : HangingVerdantVineBlock.Part.BODY;
            level.setBlock(pos.setY(ground + free - i), vine.setValue(HangingVerdantVineBlock.PART, part), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static boolean passable(BlockState state) {
        return !state.blocksMotion() && state.getFluidState().isEmpty();
    }
}
