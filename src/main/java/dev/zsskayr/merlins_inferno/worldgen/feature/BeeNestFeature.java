package dev.zsskayr.merlins_inferno.worldgen.feature;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A bee nest on the side of a trunk, already holding its bees - the Evergarden's bees come from here.
 * They are stored as hive occupants (plain NBT), so no Bee is built on the worldgen thread: a Bee's goals
 * read the level's own random in their constructors, which crashes when it races the server thread.
 */
public final class BeeNestFeature extends Feature<NoneFeatureConfiguration> {
    private final boolean grove;

    public BeeNestFeature() { this(false); }

    public BeeNestFeature(boolean grove) {
        super(NoneFeatureConfiguration.CODEC);
        this.grove = grove;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        BlockPos origin = context.origin();
        if (grove) {
            // Placement samples the ground in a gap beside the trunk, ignoring the canopy.
            // Keep both the nest and its entrance inside the decorating chunk.
            int minX = origin.getX() & ~15;
            int minZ = origin.getZ() & ~15;
            if (!level.getBlockState(origin.below()).is(BlockTags.DIRT)) return false;
            if (random.nextInt(3) != 0 && BlockPos.betweenClosedStream(origin.offset(-5, -2, -5), origin.offset(5, 2, 5))
                    .noneMatch(pos -> level.getBlockState(pos).is(BlockTags.FLOWERS))) return false;
            for (BlockPos at : BlockPos.spiralAround(origin.above(2), 5, Direction.EAST, Direction.SOUTH)) {
                if (at.getX() <= minX + 1 || at.getX() >= minX + 14 || at.getZ() <= minZ + 1 || at.getZ() >= minZ + 14) continue;
                for (int dy = 0; dy < 4; dy++) {
                    BlockPos log = at.above(dy);
                    if (level.getBlockState(log).is(BlockTags.LOGS) && attach(context, log)) return true;
                }
            }
            return false;
        }
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, origin.getX(), origin.getZ());
        // walk the column down from the canopy to the first trunk log with room beside it
        for (int y = top; y >= ground + 2; y--) {
            BlockPos log = new BlockPos(origin.getX(), y, origin.getZ());
            if (!level.getBlockState(log).is(BlockTags.LOGS)) continue;
            return attach(context, log);
        }
        return false;
    }

    private boolean attach(FeaturePlaceContext<NoneFeatureConfiguration> context, BlockPos log) {
        var level = context.level();
        var random = context.random();
        Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        for (int i = 0; i < 4; i++, side = side.getClockWise()) {
            BlockPos nest = log.relative(side);
            if (!level.ensureCanWrite(nest) || !level.isEmptyBlock(nest)) continue;
            if (level.getBlockState(nest.below()).isSolid()) continue; // hang off the trunk, not sit on the ground
            if (grove && !level.isEmptyBlock(nest.relative(side))) continue;
            level.setBlock(nest, Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING, side), 2);
            level.getBlockEntity(nest, BlockEntityType.BEEHIVE).ifPresent(hive -> {
                int bees = (grove ? 1 : 2) + random.nextInt(2);
                for (int b = 0; b < bees; b++) {
                    hive.storeBee(BeehiveBlockEntity.Occupant.create(random.nextInt(599)));
                }
            });
            return true;
        }
        return false;
    }
}
