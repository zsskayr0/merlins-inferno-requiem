package dev.zsskayr.merlins_inferno.worldgen.feature;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/** Places a complete authored tree at its root, for both worldgen and vanilla sapling growth. */
public final class AmberwoodTreeFeature extends Feature<StructurePasteConfiguration> {
    public AmberwoodTreeFeature() { super(StructurePasteConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<StructurePasteConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var pool = context.config().structures();
        if (pool.isEmpty()) return false;
        var loaded = level.getLevel().getServer().getStructureManager().get(pool.get(random.nextInt(pool.size())));
        if (loaded.isEmpty()) return false;
        var tree = loaded.get();
        var settings = new StructurePlaceSettings().setIgnoreEntities(true)
                .addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        var roots = tree.filterBlocks(BlockPos.ZERO, settings, Blocks.OAK_LOG).stream()
                .filter(info -> info.pos().getY() == 0).toList();
        if (roots.isEmpty()) return false;
        var size = tree.getSize();
        var anchor = roots.stream().min(java.util.Comparator.comparingInt(info ->
                Math.abs(info.pos().getX()-size.getX()/2) + Math.abs(info.pos().getZ()-size.getZ()/2))).orElseThrow().pos();
        BlockPos corner = context.origin().subtract(anchor);
        if (corner.getY() < level.getMinBuildHeight() || corner.getY()+size.getY() > level.getMaxBuildHeight()) return false;
        // Check every authored voxel before writing anything: never clip a crown or overwrite terrain/buildings.
        var logs = tree.filterBlocks(corner, settings, Blocks.OAK_LOG);
        var leaves = tree.filterBlocks(corner, settings, ModBlocks.AMBER_LEAVES.get());
        for (var root : roots) {
            var pos = corner.offset(root.pos());
            if (!level.ensureCanWrite(pos) || !Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, pos)) return false;
        }
        for (var info : java.util.stream.Stream.concat(logs.stream(), leaves.stream()).toList()) {
            var pos = info.pos();
            if (!level.ensureCanWrite(pos)) return false;
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty() || !(state.isAir() || state.canBeReplaced())) return false;
        }
        if (!tree.placeInWorld(level, corner, corner, settings, random, 3)) return false;
        return true;
    }
}
