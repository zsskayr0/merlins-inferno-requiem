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
    public BeeNestFeature() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        BlockPos origin = context.origin();
        int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, origin.getX(), origin.getZ());
        // walk the column down from the canopy to the first trunk log with room beside it
        for (int y = top; y >= ground + 2; y--) {
            BlockPos log = new BlockPos(origin.getX(), y, origin.getZ());
            if (!level.getBlockState(log).is(BlockTags.LOGS)) continue;
            Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            for (int i = 0; i < 4; i++, side = side.getClockWise()) {
                BlockPos nest = log.relative(side);
                if (!level.ensureCanWrite(nest) || !level.isEmptyBlock(nest)) continue;
                if (level.getBlockState(nest.below()).isSolid()) continue; // hang off the trunk, not sit on the ground
                level.setBlock(nest, Blocks.BEE_NEST.defaultBlockState().setValue(BeehiveBlock.FACING, side), 2);
                level.getBlockEntity(nest, BlockEntityType.BEEHIVE).ifPresent(hive -> {
                    int bees = 2 + random.nextInt(2);
                    for (int b = 0; b < bees; b++) {
                        hive.storeBee(BeehiveBlockEntity.Occupant.create(random.nextInt(599)));
                    }
                });
                return true;
            }
            return false;
        }
        return false;
    }
}
