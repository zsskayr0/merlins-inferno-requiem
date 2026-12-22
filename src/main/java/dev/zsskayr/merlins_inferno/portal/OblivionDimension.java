package dev.zsskayr.merlins_inferno.portal;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.OblivionTerrain;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionArrival;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

/**
 * Oblivion: a Nether with no ceiling (Nether Wastes, Soul Sand Valley, Crimson, Warped, Basalt Deltas and the
 * Black Forest). Travel works like any dimension's: same coordinates (scale 1), the nearest existing arrival portal is
 * reused, and when there is none one is raised on the nearest land that will do. That portal is Andras' giant sword, the way it hangs
 * ({@code structure/oblivion_sword.nbt}, built by {@code tools/build_oblivion_sword.py}): the portal is the blade, its
 * tip on the ground, with the guard, grip and pommel towering above. Arrivals simply stand on the ground in front.
 */
public final class OblivionDimension {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "oblivion"));
    public static final ResourceLocation SWORD_TEMPLATE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "oblivion_sword");

    /** An existing portal this close (horizontally) to the target is reused instead of building a new sword. */
    private static final int REUSE_RADIUS = 128;
    private static final int MIN_GROUND_Y = OblivionWorld.SEA_LEVEL + 1;
    private static final int MAX_GROUND_Y = 285;
    /** How far from the place asked for an arrival may be moved to find Haunted Wood within a walk, and then just dry land. */
    private static final int WOOD_REACH = 1500, LAND_REACH = 6000;
    /** Template-local layout, from the tool's printout: ground level is layer 1, portal's lower-left interior at (4, 1, 1), arrival at (6, 1, 3). */
    private static final BlockPos GROUND_TO_ORIGIN = new BlockPos(-4, -1, -1);
    private static final BlockPos ARRIVAL_FROM_PORTAL = new BlockPos(2, 0, 2);

    private OblivionDimension() {
    }

    /** The ground level a sword stands at when the land there would put it lower or higher than Oblivion allows. */
    public static int clampGround(int ground) {
        return Math.max(MIN_GROUND_Y, Math.min(MAX_GROUND_Y, ground));
    }

    /**
     * The block a player arrives on, beside the (found or freshly built) portal nearest to {@code target}. Coming from the Nether at the
     * portal of an Ancient Battlefield, it is the sword Oblivion holds at that island's coordinates (see {@link OblivionSwords}).
     */
    public static BlockPos ensureArrival(ServerLevel level, BlockPos target, ResourceKey<Level> from) {
        if (from == Level.NETHER) {
            BlockPos linked = OblivionSwords.resolve(level, target);
            if (linked != null) {
                return linked.offset(ARRIVAL_FROM_PORTAL);
            }
        }
        OblivionPortals data = OblivionPortals.get(level);
        BlockPos best = nearest(level, target, data);
        if (best == null) {
            // the same place always sends to the same shore, so the sword raised for it last time is found there again
            BlockPos shore = shore(target);
            best = nearest(level, shore, data);
            if (best == null) {
                best = buildSword(level, shore, data);
            }
        }
        return best.offset(ARRIVAL_FROM_PORTAL);
    }

    /** Where a traveller to {@code target} comes out: settled land, with wood for a first boat near enough to walk to when there is any. */
    private static BlockPos shore(BlockPos target) {
        int[] shore = seek(target).join();
        return new BlockPos(shore[0], target.getY(), shore[1]);
    }

    /**
     * Starts looking for where a traveller to {@code target} comes out, away from the server's thread: called while they still
     * stand in the portal, so that the answer, and the caves under it, are there when they leave.
     */
    public static CompletableFuture<int[]> seek(BlockPos target) {
        OblivionTerrain.Core core = OblivionTerrain.core();
        int x = (target.getX() & ~15) + 8, z = (target.getZ() & ~15) + 8;
        if (SHORES.size() > 256) {
            SHORES.clear();
        }
        return SHORES.computeIfAbsent(new Way(core.seed(), x, z), k -> CompletableFuture.supplyAsync(() -> {
            OblivionArrival.Place place = core.arrival().find(x, z, WOOD_REACH, true);
            if (place == null) {
                place = core.arrival().find(x, z, LAND_REACH, false);
            }
            int[] shore = place == null ? new int[] {x, z} : new int[] {place.x(), place.z()};
            OblivionTerrain.prepare(shore[0], shore[1]);
            return shore;
        }, Util.backgroundExecutor()));
    }

    private record Way(long seed, int x, int z) {
    }

    private static final Map<Way, CompletableFuture<int[]>> SHORES = new ConcurrentHashMap<>();

    /** The standing portal nearest to a place and close enough to be used for it, or null. */
    private static BlockPos nearest(ServerLevel level, BlockPos target, OblivionPortals data) {
        BlockPos best = null;
        double bestDist = (double) REUSE_RADIUS * REUSE_RADIUS;
        for (BlockPos portal : new java.util.ArrayList<>(data.all())) {
            if (Math.abs(portal.getX() - target.getX()) > REUSE_RADIUS || Math.abs(portal.getZ() - target.getZ()) > REUSE_RADIUS) {
                continue;
            }
            level.getChunk(portal);
            if (!level.getBlockState(portal).is(ModBlocks.OBLIVION_PORTAL.get())) {
                data.remove(portal);
                continue;
            }
            double dx = portal.getX() - target.getX(), dz = portal.getZ() - target.getZ();
            if (dx * dx + dz * dz <= bestDist) {
                bestDist = dx * dx + dz * dz;
                best = portal;
            }
        }
        return best;
    }

    private static BlockPos buildSword(ServerLevel level, BlockPos target, OblivionPortals data) {
        level.getChunk(target);
        int ground = clampGround(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getX(), target.getZ()));
        BlockPos origin = new BlockPos(target.getX(), ground, target.getZ()).offset(GROUND_TO_ORIGIN);
        StructureTemplate template = level.getServer().getStructureManager().getOrCreate(SWORD_TEMPLATE);
        // the sword always stands on solid ground: fill any gap under its footprint (rift edges, cave roofs)
        net.minecraft.core.Vec3i size = template.getSize();
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                for (int dy = 1; dy <= 12; dy++) {
                    BlockPos under = origin.offset(x, -dy, z);
                    if (!level.getBlockState(under).canBeReplaced()) {
                        break;
                    }
                    level.setBlock(under, net.minecraft.world.level.block.Blocks.BLACKSTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        template.placeInWorld(level, origin, origin, new StructurePlaceSettings().setIgnoreEntities(true), level.getRandom(), Block.UPDATE_CLIENTS);
        BlockPos portal = origin.offset(4, 1, 1);
        OblivionPortalShape.findEmptyPortalShape(level, portal, Direction.Axis.X).ifPresent(OblivionPortalShape::createPortalBlocks);
        data.add(portal);
        return portal;
    }
}
