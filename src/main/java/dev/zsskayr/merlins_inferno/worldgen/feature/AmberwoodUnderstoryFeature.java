package dev.zsskayr.merlins_inferno.worldgen.feature;

import java.util.ArrayList;
import java.util.List;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Sparse surface details placed after the trees. Never replaces ground, litter, or existing vegetation. */
public final class AmberwoodUnderstoryFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation AMBERWOOD = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "amberwood");
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    public AmberwoodUnderstoryFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        var origin = context.origin();
        boolean placed = false;
        // Independent, low budgets per chunk leave most of the floor and the clearings empty.
        if (random.nextInt(6) == 0) placed |= shrubs(level, origin, random);
        if (random.nextInt(12) == 0) placed |= fallenLog(level, origin, random);
        if (random.nextInt(3) == 0) placed |= mushrooms(level, origin, random);
        if (random.nextInt(10) == 0) placed |= pumpkins(level, origin, random);
        return placed;
    }

    /** Descend through the crown to the actual floor, stopping at rock, trunks, and other obstacles. */
    private static BlockPos floor(WorldGenLevel level, int x, int z) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        for (int y = top - 1; y >= Math.max(level.getMinBuildHeight(), top - 48); y--) {
            var pos = new BlockPos(x, y, z);
            if (!level.ensureCanWrite(pos)) return null;
            var state = level.getBlockState(pos);
            if (state.isAir() || state.is(BlockTags.LEAVES) || (state.canBeReplaced() && state.getFluidState().isEmpty())) continue;
            if (state.is(BlockTags.DIRT) || state.is(Blocks.MUD) || state.is(Blocks.MOSS_BLOCK)) return pos.above();
            return null;
        }
        return null;
    }

    private static boolean emptySurface(WorldGenLevel level, BlockPos pos) {
        return level.ensureCanWrite(pos) && level.getBiome(pos).is(AMBERWOOD)
                && level.getBlockState(pos).isAir() && level.getFluidState(pos).isEmpty();
    }

    private static boolean pumpkins(WorldGenLevel level, BlockPos origin, RandomSource random) {
        boolean placed = false;
        for (int i = 0, count = 2 + random.nextInt(2); i < count; i++) {
            var pos = floor(level, origin.getX()+random.nextInt(7)-3, origin.getZ()+random.nextInt(7)-3);
            if (pos == null || !emptySurface(level, pos)
                    || !Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, pos)) continue;
            level.setBlock(pos, Blocks.PUMPKIN.defaultBlockState(), 2);
            placed = true;
        }
        return placed;
    }

    private static boolean shrubs(WorldGenLevel level, BlockPos origin, RandomSource random) {
        boolean placed = false;
        var leaf = ModBlocks.AMBER_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int i = 0, count = 2 + random.nextInt(2); i < count; i++) {
            var center = floor(level, origin.getX()+random.nextInt(7)-3, origin.getZ()+random.nextInt(7)-3);
            if (center == null || !emptySurface(level, center)) continue;
            List<BlockPos> patch = new ArrayList<>();
            patch.add(center);
            var side = HORIZONTAL[random.nextInt(HORIZONTAL.length)];
            patch.add(center.relative(side));
            if (random.nextBoolean()) patch.add(center.relative(side.getClockWise()));
            // Each bush stays one block high and rests on soil rather than hanging over a slope.
            if (patch.stream().anyMatch(pos -> !emptySurface(level, pos)
                    || !Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, pos))) continue;
            for (var pos : patch) level.setBlock(pos, leaf, 2);
            placed = true;
        }
        return placed;
    }

    private static boolean fallenLog(WorldGenLevel level, BlockPos origin, RandomSource random) {
        var start = floor(level, origin.getX(), origin.getZ());
        if (start == null) return false;
        var direction = HORIZONTAL[random.nextInt(HORIZONTAL.length)];
        int length = 3 + random.nextInt(3);
        List<BlockPos> positions = new ArrayList<>();
        for (int i = 0; i < length; i++) {
            var pos = start.relative(direction, i);
            if (!emptySurface(level, pos) || !Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, pos)) return false;
            positions.add(pos);
        }
        var log = Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis());
        for (var pos : positions) level.setBlock(pos, log, 2);
        return true;
    }

    private static boolean mushrooms(WorldGenLevel level, BlockPos origin, RandomSource random) {
        boolean placed = false;
        for (int i = 0, attempts = 3 + random.nextInt(3); i < attempts; i++) {
            var pos = floor(level, origin.getX()+random.nextInt(9)-4, origin.getZ()+random.nextInt(9)-4);
            if (pos == null || !emptySurface(level, pos)) continue;
            boolean shade = false;
            for (int dy = 2; dy <= 32 && pos.getY()+dy < level.getMaxBuildHeight(); dy++) {
                var above = pos.above(dy);
                var state = level.getBlockState(above);
                if (state.is(BlockTags.LEAVES) || state.isSolidRender(level, above)) { shade = true; break; }
            }
            var soil = level.getBlockState(pos.below());
            boolean damp = soil.is(Blocks.PODZOL) || soil.is(Blocks.ROOTED_DIRT)
                    || soil.is(Blocks.MUD) || soil.is(Blocks.MOSS_BLOCK);
            for (var direction : HORIZONTAL) {
                for (int d = 1; d <= 3 && !damp; d++) {
                    var water = pos.relative(direction, d);
                    if (level.ensureCanWrite(water) && (level.getFluidState(water).is(FluidTags.WATER)
                            || level.getFluidState(water.below()).is(FluidTags.WATER))) damp = true;
                }
            }
            // Strongly favor shaded, damp sites; an occasional sheltered dry site can host one too.
            if (!shade || (!damp && random.nextInt(4) != 0)) continue;
            var mushroom = (random.nextInt(5) == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState();
            if (!mushroom.canSurvive(level, pos)) continue;
            level.setBlock(pos, mushroom, 2);
            placed = true;
        }
        return placed;
    }
}
