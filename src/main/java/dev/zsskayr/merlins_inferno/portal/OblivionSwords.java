package dev.zsskayr.merlins_inferno.portal;

import java.util.ArrayList;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.ModStructures;
import dev.zsskayr.merlins_inferno.worldgen.structure.AncientBattlefieldPiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.AncientBattlefieldStructure;

/**
 * The Oblivion swords tied to Andras' Ancient Battlefields: every island in the Nether has, at the same coordinates in
 * Oblivion, a sword like the ones travel raises (see {@link OblivionDimension}), so the two portals lead to each other.
 * <p>
 * Nothing is stored for the pairing: an island's place is a pure function of the world seed and the Nether's own generator, and
 * Oblivion's {@code oblivion_sword} structure asks the same question ({@link AncientBattlefieldStructure#findSite}) from the same
 * start chunk, because it shares the island's placement (spacing, separation, salt). So the sword is generated whenever Oblivion's land
 * is, by exploration or by a pre-generator; and a traveller entering the island's portal makes that land generate if it has not yet.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class OblivionSwords {
    /** Template-local spot of the island's portal in the Battlefield template, and the floor level under its opening. */
    private static final int ISLAND_PORTAL_X = 40, ISLAND_PORTAL_Z = 21, ISLAND_FLOOR_Y = 26, ISLAND_EXIT_Z = 2;
    /** Template-local spot of the portal's middle in {@code oblivion_sword}, and its footprint. */
    private static final int SWORD_MID_X = 6, SWORD_MID_Z = 1;
    public static final int SWORD_WIDTH = 13, SWORD_DEPTH = 6;
    /** How close (blocks, horizontally) to an island's portal a traveller must stand for the sword to be theirs. */
    private static final int LINK_REACH = 14;
    /** An island's start chunk this far (blocks) from a traveller may still be the one whose portal they stand at. */
    private static final int START_REACH = 192;
    /** Ticks a finished sword waits for its land to be done before it is asked for. */
    private static final int PATIENCE = 200;

    private static final RandomSpreadStructurePlacement PLACEMENT = new RandomSpreadStructurePlacement(
            AncientBattlefieldStructure.SPACING, AncientBattlefieldStructure.SEPARATION, RandomSpreadType.LINEAR, AncientBattlefieldStructure.SALT);

    /** What one island asks of Oblivion: where its sword's template goes, and where the island's own portal and the way out of it are. */
    public record Plan(BlockPos origin, BlockPos nether, BlockPos exit) {
        public BlockPos portal() {
            return origin.offset(4, 1, 1);
        }

        OblivionPortals.Link link() {
            return new OblivionPortals.Link(portal(), nether, exit);
        }
    }

    private static final Map<Long, Optional<Plan>> PLANS = new ConcurrentHashMap<>();
    /** Swords generated and waiting, on the server thread, to have their portal lit and entered in the books. */
    private static final Map<BlockPos, int[]> PENDING = new ConcurrentHashMap<>();
    private static final Map<BlockPos, OblivionPortals.Link> PENDING_LINKS = new ConcurrentHashMap<>();

    private OblivionSwords() {
    }

    /** The sword the island born of {@code start} has in Oblivion, or empty when that start chunk has no island. Safe on any thread. */
    public static Optional<Plan> plan(MinecraftServer server, ChunkPos start, ChunkGenerator oblivionGenerator, LevelHeightAccessor oblivionHeights,
            RandomState oblivionRandom, StructureTemplateManager templates) {
        Optional<Plan> known = PLANS.get(start.toLong());
        if (known != null) {
            return known;
        }
        ServerLevel nether = server.getLevel(Level.NETHER);
        if (nether == null) {
            return Optional.empty();
        }
        ServerChunkCache netherChunks = nether.getChunkSource();
        ChunkGenerator netherGenerator = netherChunks.getGenerator();
        RandomState netherRandom = netherChunks.randomState();
        Vec3i size = templates.getOrCreate(AncientBattlefieldPiece.TEMPLATE).getSize();
        Optional<AncientBattlefieldStructure.Site> site = AncientBattlefieldStructure.findSite(netherGenerator, nether, netherRandom, start, size);
        // the island only exists where its own structure would be accepted: same biome test the Nether applies
        if (site.isPresent()) {
            Registry<Structure> structures = server.registryAccess().registryOrThrow(Registries.STRUCTURE);
            Structure island = structures.get(ModStructures.ANCIENT_BATTLEFIELD);
            if (island != null) {
                Holder<Biome> biome = netherGenerator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(site.get().centerX()),
                        QuartPos.fromBlock(site.get().originY()), QuartPos.fromBlock(site.get().centerZ()), netherRandom.sampler());
                if (!island.biomes().contains(biome)) {
                    site = Optional.empty();
                }
            }
        }
        Optional<Plan> plan = site.map(s -> {
            int portalX = s.origin().getX() + ISLAND_PORTAL_X, portalZ = s.origin().getZ() + ISLAND_PORTAL_Z;
            int ground = OblivionDimension.clampGround(oblivionGenerator.getBaseHeight(portalX, portalZ, Heightmap.Types.WORLD_SURFACE_WG,
                    oblivionHeights, oblivionRandom));
            // the sword's layer 1 is ground level; its middle stands over the island portal's middle
            BlockPos origin = new BlockPos(portalX - SWORD_MID_X, ground - 1, portalZ - SWORD_MID_Z);
            int floorY = s.originY() + ISLAND_FLOOR_Y;
            return new Plan(origin, new BlockPos(portalX, floorY, portalZ), new BlockPos(portalX, floorY, portalZ + ISLAND_EXIT_Z));
        });
        if (PLANS.size() > 4096) {
            PLANS.clear();
        }
        PLANS.put(start.toLong(), plan);
        return plan;
    }

    /** The sword whose island's portal a traveller from {@code from} stands at, or null. */
    private static Plan planNear(ServerLevel oblivion, BlockPos from) {
        MinecraftServer server = oblivion.getServer();
        ServerChunkCache chunks = oblivion.getChunkSource();
        int regionX = Math.floorDiv(from.getX() >> 4, AncientBattlefieldStructure.SPACING);
        int regionZ = Math.floorDiv(from.getZ() >> 4, AncientBattlefieldStructure.SPACING);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                ChunkPos start = PLACEMENT.getPotentialStructureChunk(oblivion.getSeed(), regionX + dx, regionZ + dz);
                if (Math.abs(start.getMiddleBlockX() - from.getX()) > START_REACH || Math.abs(start.getMiddleBlockZ() - from.getZ()) > START_REACH) {
                    continue;
                }
                Optional<Plan> plan = plan(server, start, chunks.getGenerator(), oblivion, chunks.randomState(), server.getStructureManager());
                if (plan.isPresent() && Math.abs(plan.get().nether().getX() - from.getX()) <= LINK_REACH
                        && Math.abs(plan.get().nether().getZ() - from.getZ()) <= LINK_REACH) {
                    return plan.get();
                }
            }
        }
        return null;
    }

    /**
     * The portal (lower-left interior block) of the sword tied to the island whose portal {@code from} stands at, with the sword made
     * to exist and be lit if the land had not yet been generated; null when there is no such island or sword.
     */
    public static BlockPos resolve(ServerLevel oblivion, BlockPos from) {
        Plan plan = planNear(oblivion, from);
        if (plan == null) {
            return null;
        }
        generate(oblivion, plan.origin());
        drain(oblivion, true);
        BlockPos portal = plan.portal();
        if (!oblivion.getBlockState(portal).is(ModBlocks.OBLIVION_PORTAL.get()) && !activate(oblivion, plan.link())) {
            return null;
        }
        OblivionPortals.get(oblivion).addLink(plan.link());
        return portal;
    }

    /** Land under the sword's whole footprint, finished: what makes its structure place. */
    private static void generate(ServerLevel level, BlockPos origin) {
        ChunkPos low = new ChunkPos(origin), high = new ChunkPos(origin.offset(SWORD_WIDTH - 1, 0, SWORD_DEPTH - 1));
        for (int x = low.x; x <= high.x; x++) {
            for (int z = low.z; z <= high.z; z++) {
                level.getChunk(x, z);
            }
        }
    }

    /** Called from the sword's piece while Oblivion generates, off the server thread: the portal is lit later, on it. */
    public static void queue(OblivionPortals.Link link) {
        PENDING_LINKS.put(link.portal(), link);
        PENDING.putIfAbsent(link.portal(), new int[1]);
    }

    private static void drain(ServerLevel level, boolean force) {
        for (BlockPos portal : new ArrayList<>(PENDING.keySet())) {
            int[] age = PENDING.get(portal);
            OblivionPortals.Link link = PENDING_LINKS.get(portal);
            if (age == null || link == null) {
                PENDING.remove(portal);
                PENDING_LINKS.remove(portal);
                continue;
            }
            BlockPos origin = portal.offset(-4, -1, -1);
            if (!force && ++age[0] < PATIENCE && !landDone(level, origin)) {
                continue;
            }
            generate(level, origin);
            PENDING.remove(portal);
            PENDING_LINKS.remove(portal);
            activate(level, link);
        }
    }

    private static boolean landDone(ServerLevel level, BlockPos origin) {
        ChunkPos low = new ChunkPos(origin), high = new ChunkPos(origin.offset(SWORD_WIDTH - 1, 0, SWORD_DEPTH - 1));
        for (int x = low.x; x <= high.x; x++) {
            for (int z = low.z; z <= high.z; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Lights the sword's opening, if it is not lit, and puts it among Oblivion's portals with its link. */
    private static boolean activate(ServerLevel level, OblivionPortals.Link link) {
        BlockPos portal = link.portal();
        if (!level.getBlockState(portal).is(ModBlocks.OBLIVION_PORTAL.get())) {
            Optional<OblivionPortalShape> shape = OblivionPortalShape.findEmptyPortalShape(level, portal, Direction.Axis.X);
            if (shape.isEmpty()) {
                return false;
            }
            shape.get().createPortalBlocks();
        }
        OblivionPortals data = OblivionPortals.get(level);
        if (!data.all().contains(portal)) {
            data.add(portal);
        }
        data.addLink(link);
        return true;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        ServerLevel oblivion = event.getServer().getLevel(OblivionDimension.LEVEL);
        if (oblivion != null) {
            drain(oblivion, false);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PLANS.clear();
        PENDING.clear();
        PENDING_LINKS.clear();
    }

    /** Generates the land round an island's way out, so a traveller coming back finds the island there. */
    public static void prepareExit(ServerLevel nether, BlockPos exit) {
        ChunkPos at = new ChunkPos(exit);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                nether.getChunk(at.x + dx, at.z + dz);
            }
        }
    }
}
