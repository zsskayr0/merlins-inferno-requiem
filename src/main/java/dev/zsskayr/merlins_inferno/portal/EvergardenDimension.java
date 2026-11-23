package dev.zsskayr.merlins_inferno.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.block.EvergardenPortalBlock;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenTerrain;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;

/**
 * The Evergarden: the Mundane route's second world, a whole overworld of its own. It sits 1 to 1 with the world
 * outside, and a portal leads to the same coordinates on the other side: the nearest portal there is reused, and
 * with none near a Mossy Obsidian frame is raised. Going in, a spot that would be sea, a cone or a stranded islet is
 * moved to the nearest land worth arriving on, so no one starts on a rock with nothing in reach.
 */
public final class EvergardenDimension {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "evergarden"));

    public static final int REQUIRED_CIRCLE = ProgressionHelper.SECOND_CIRCLE;

    private static final int REUSE_RADIUS = 128;
    private static final int SEARCH_STEP = 32;
    private static final int SEARCH_RADIUS = 12000;
    private static final int WORLD_LIMIT = 29_999_000;

    private EvergardenDimension() {
    }

    /** The block a player arrives on in the Evergarden, coming from {@code from} outside. */
    public static BlockPos ensureArrival(ServerLevel level, BlockPos from) {
        EvergardenPortals data = EvergardenPortals.get(level);
        BlockPos portal = nearestPortal(level, data, from.getX(), from.getZ());
        if (portal == null) {
            BlockPos land = findLand(from.getX(), from.getZ());
            portal = nearestPortal(level, data, land.getX(), land.getZ());
            if (portal == null) {
                portal = buildFrame(level, land.getX(), land.getZ());
            }
        }
        return standBeside(level, portal);
    }

    /** The block a player arrives on outside, leaving by the Evergarden portal at {@code from}. */
    public static BlockPos ensureExit(ServerLevel level, BlockPos from) {
        BlockPos portal = nearestPortal(level, EvergardenPortals.get(level), from.getX(), from.getZ());
        if (portal == null) {
            portal = buildFrame(level, from.getX(), from.getZ());
        }
        return standBeside(level, portal);
    }

    private static BlockPos nearestPortal(ServerLevel level, EvergardenPortals data, int x, int z) {
        BlockPos best = null;
        double bestDist = (double) REUSE_RADIUS * REUSE_RADIUS;
        for (BlockPos portal : new java.util.ArrayList<>(data.all())) {
            double dx = portal.getX() - x, dz = portal.getZ() - z;
            if (dx * dx + dz * dz > bestDist) {
                continue;
            }
            level.getChunk(portal);
            if (!level.getBlockState(portal).is(ModBlocks.EVERGARDEN_PORTAL.get())) {
                data.remove(portal);
                continue;
            }
            bestDist = dx * dx + dz * dz;
            best = portal;
        }
        return best;
    }

    /** The target itself if it is land worth arriving on, else the nearest such column, walking outward in rings. */
    private static BlockPos findLand(int x, int z) {
        EvergardenWorld world = EvergardenTerrain.world();
        Column scratch = new Column();
        for (int ring = 0; ring <= SEARCH_RADIUS / SEARCH_STEP; ring++) {
            int r = ring * SEARCH_STEP;
            int points = Math.max(1, ring * 6);
            for (int i = 0; i < points; i++) {
                double a = i * 2.0 * Math.PI / points;
                int px = clamp(x + (int) Math.round(r * Math.cos(a))), pz = clamp(z + (int) Math.round(r * Math.sin(a)));
                if (world.habitable(px, pz, scratch)) {
                    return new BlockPos(px, 0, pz);
                }
            }
        }
        return new BlockPos(x, 0, z);
    }

    private static int clamp(int coordinate) {
        return Math.max(-WORLD_LIMIT, Math.min(WORLD_LIMIT, coordinate));
    }

    private static BlockPos standBeside(ServerLevel level, BlockPos portal) {
        boolean alongX = level.getBlockState(portal).getValue(EvergardenPortalBlock.AXIS) == Direction.Axis.X;
        for (int side : new int[] {2, -2, 1, -1}) {
            for (int dy : new int[] {0, -1, 1, -2}) {
                BlockPos p = portal.offset(alongX ? 0 : side, dy, alongX ? side : 0);
                if (level.getBlockState(p.below()).isSolid() && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) {
                    return p;
                }
            }
        }
        return portal;
    }

    /** A 4 x 5 Mossy Obsidian frame on a small plinth at the surface of the column; returns the portal block it records. */
    private static BlockPos buildFrame(ServerLevel level, int x, int z) {
        level.getChunk(new BlockPos(x, 0, z));
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        ground = Math.max(level.getMinBuildHeight() + 2, Math.min(level.getMaxBuildHeight() - 8, ground));
        BlockPos origin = new BlockPos(x - 1, ground, z);
        BlockState frame = ModBlocks.MOSSY_OBSIDIAN.get().defaultBlockState();
        for (int dx = -1; dx <= 4; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(origin.offset(dx, -1, dz), frame, Block.UPDATE_CLIENTS);
                for (int dy = 0; dy <= 5; dy++) {
                    level.setBlock(origin.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int dx = 0; dx <= 3; dx++) {
            for (int dy = 0; dy <= 4; dy++) {
                if (dx == 0 || dx == 3 || dy == 0 || dy == 4) {
                    level.setBlock(origin.offset(dx, dy, 0), frame, Block.UPDATE_CLIENTS);
                }
            }
        }
        BlockPos portal = origin.offset(2, 1, 0);
        EvergardenPortalShape.findEmptyPortalShape(level, portal, Direction.Axis.X).ifPresent(EvergardenPortalShape::createPortalBlocks);
        return portal;
    }
}
