package dev.zsskayr.merlins_inferno.worldgen.feature;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/** Sparse imported palms, anchored on dry Vestra sand without changing the beach terrain. */
public final class VestraPalmFeature extends Feature<StructurePasteConfiguration> {
    private static final ResourceLocation VESTRA = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "vestra");
    private final boolean cultivated;

    public VestraPalmFeature() {
        this(false);
    }

    public VestraPalmFeature(boolean cultivated) {
        super(StructurePasteConfiguration.CODEC);
        this.cultivated = cultivated;
    }

    @Override
    public boolean place(FeaturePlaceContext<StructurePasteConfiguration> context) {
        var pool = context.config().structures();
        if (pool.isEmpty()) return false;
        int start = context.random().nextInt(pool.size());
        // A planted sapling tries other authored shapes if the first cannot fit.
        for (int i = 0; i < (cultivated ? pool.size() : 1); i++)
            if (placeTemplate(context, pool.get((start+i)%pool.size()))) return true;
        return false;
    }

    private boolean placeTemplate(FeaturePlaceContext<StructurePasteConfiguration> context, ResourceLocation id) {
        var level = context.level();
        var random = context.random();
        var template = level.getLevel().getServer().getStructureManager().get(id);
        if (template.isEmpty()) return false;
        var palm = template.get();
        var size = palm.getSize();
        var settings = new StructurePlaceSettings().setRotation(Rotation.NONE).setMirror(Mirror.NONE)
                .setIgnoreEntities(true).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        BlockPos corner = context.origin().offset(-size.getX()/2, 0, -size.getZ()/2);
        if (cultivated) {
            var root = palm.filterBlocks(BlockPos.ZERO, settings, Blocks.JUNGLE_LOG).stream()
                    .filter(log -> log.pos().getY() == 0)
                    .min(java.util.Comparator.comparingDouble(log -> log.pos().distSqr(new BlockPos(size.getX()/2,0,size.getZ()/2))));
            if (root.isEmpty()) return false;
            corner = context.origin().subtract(root.get().pos());
        }
        if (corner.getY() < level.getMinBuildHeight() || corner.getY()+size.getY() > level.getMaxBuildHeight()) return false;
        var logs = palm.filterBlocks(corner, settings, Blocks.JUNGLE_LOG);
        var leaves = palm.filterBlocks(corner, settings, ModBlocks.PALM_LEAVES.get());
        if (logs.isEmpty() || leaves.isEmpty()) return false;
        boolean rooted = false;
        for (var log : logs) {
            BlockPos pos = log.pos();
            if ((!cultivated && !level.getBiome(pos).is(VESTRA)) || !canPlace(level, pos)) return false;
            if (pos.getY() == corner.getY()) {
                var ground = level.getBlockState(pos.below());
                if (cultivated ? !dev.zsskayr.merlins_inferno.block.PalmSaplingBlock.acceptsSoil(ground)
                        : !ground.is(Blocks.SAND) && !ground.is(ModBlocks.MONAZITE_SAND.get())) return false;
                rooted = true;
            }
        }
        if (!rooted) return false;
        for (var leaf : leaves) if (!canPlace(level, leaf.pos())) return false;
        return palm.placeInWorld(level, corner, corner, settings, random, 4);
    }

    private static boolean canPlace(net.minecraft.world.level.WorldGenLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        // Never replace water, terrain, other trunks or an existing crown.
        return state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
    }
}
