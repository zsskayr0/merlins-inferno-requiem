package dev.zsskayr.merlins_inferno.worldgen.feature;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import dev.zsskayr.merlins_inferno.Config;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Connected, shallow mineral lenses in Vestra's vanilla sand, never in rock or other biomes. */
public final class MonaziteDepositFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceLocation VESTRA = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "vestra");
    private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST,
            Direction.DOWN, Direction.UP};

    public MonaziteDepositFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var random = context.random();
        boolean placed = false;
        int chunkX = context.origin().getX() & ~15;
        int chunkZ = context.origin().getZ() & ~15;
        for (int attempt = 0; attempt < Config.monaziteDepositAttempts; attempt++) {
            int x = chunkX + random.nextInt(16), z = chunkZ + random.nextInt(16);
            int surface = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            BlockPos start = new BlockPos(x, surface - random.nextInt(2), z);
            var frontier = new ArrayList<BlockPos>();
            Set<BlockPos> visited = new HashSet<>();
            frontier.add(start);
            int limit = Math.max(1, Config.monaziteDepositSize / 2)
                    + random.nextInt(Config.monaziteDepositSize - Math.max(1, Config.monaziteDepositSize / 2) + 1);
            int count = 0;
            while (!frontier.isEmpty() && count < limit) {
                BlockPos pos = frontier.remove(random.nextInt(frontier.size()));
                if (!visited.add(pos) || pos.getX() < chunkX || pos.getX() >= chunkX + 16
                        || pos.getZ() < chunkZ || pos.getZ() >= chunkZ + 16
                        || pos.getY() < surface - 3 || pos.getY() > surface
                        || !level.getBiome(pos).is(VESTRA) || !level.getBlockState(pos).is(Blocks.SAND)) continue;
                level.setBlock(pos, ModBlocks.MONAZITE_SAND.get().defaultBlockState(), 2);
                count++;
                placed = true;
                // Horizontal growth is favored, with occasional vertical grains.
                for (Direction direction : DIRECTIONS) {
                    if (direction.getAxis().isHorizontal() || random.nextInt(3) == 0) frontier.add(pos.relative(direction));
                }
            }
        }
        return placed;
    }
}
