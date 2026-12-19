package dev.zsskayr.merlins_inferno.covenant;

import java.util.List;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonStructure;

/**
 * The Covenant shrines. Their stones sleep through the First Circle and wake in the Second (see {@code CovenantStoneBlock}).
 * <ul>
 *   <li>The Overworld shrine (the three stones, Second Circle) is a structure scattered about 1300 blocks apart
 *   ({@code covenant_shrine_overworld}); the routes' own shrines (one stone each, Third Circle) stand about 1500 blocks apart in
 *   the Evergarden, El'ysium and the Oblivion.</li>
 *   <li>One more Overworld shrine is laid 20-50 blocks from the world spawn, <b>only in a world created with the mod</b>: the flag
 *   is set when the world picks its first spawn ({@link LevelEvent.CreateSpawnPosition}, never fired for an existing save), and
 *   the shrine is laid on the first server tick with the same template and ground blending as the scattered ones, on the evenest
 *   dry ground found. Installing the mod into an old world never drops a shrine on top of it.</li>
 * </ul>
 */
public final class CovenantShrine {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final ResourceLocation OVERWORLD = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "covenant_shrine_overworld");
    private static final int MIN_DISTANCE = 20, MAX_DISTANCE = 50, TRIES = 24, HALF = 9, MAX_UNEVENNESS = 4;

    public CovenantShrine() {
    }

    @SubscribeEvent
    public void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == ServerLevel.OVERWORLD) {
            level.setData(ModAttachments.COVENANT_SHRINE_PENDING, true);
        }
    }

    private boolean checked;

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        checked = false;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (checked) return;
        checked = true;
        ServerLevel level = event.getServer().overworld();
        if (!level.getData(ModAttachments.COVENANT_SHRINE_PENDING)) return;
        level.setData(ModAttachments.COVENANT_SHRINE_PENDING, false);
        RandomSource random = level.random;
        BlockPos spawn = level.getSharedSpawnPos();
        BlockPos best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int i = 0; i < TRIES && bestScore > 1; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            BlockPos centre = spawn.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            int[] ground = ground(level, centre);
            if (ground == null) continue;
            if (ground[1] < bestScore) {
                bestScore = ground[1];
                best = centre.atY(ground[0]);
            }
        }
        if (best == null || bestScore > MAX_UNEVENNESS * 2) {
            LOGGER.info("No dry ground near the spawn for the Covenant shrine; the scattered ones remain");
            return;
        }
        lay(level, best, random);
    }

    /** The ground level (top solid block) under a 19x19 footprint and how uneven it is, or null over water. */
    private static int[] ground(ServerLevel level, BlockPos centre) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0, n = 0;
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                BlockPos column = centre.offset(-HALF + 2 * HALF * i / 3, 0, -HALF + 2 * HALF * j / 3);
                int floor = level.getHeightmapPos(Heightmap.Types.OCEAN_FLOOR, column).getY() - 1;
                int top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).getY() - 1;
                if (top - floor > 1) return null;
                min = Math.min(min, floor);
                max = Math.max(max, floor);
                sum += floor;
                n++;
            }
        }
        return new int[] {Math.round(sum / (float) n), max - min};
    }

    /** Lays the Overworld shrine with its surface layer at {@code ground}, blended into the land like the scattered ones. */
    public static boolean lay(ServerLevel level, BlockPos ground, RandomSource random) {
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(OVERWORLD);
        if (!(structure instanceof DungeonStructure dungeon) || dungeon.surface().unwrap().isEmpty()) {
            LOGGER.warn("Structure {} is missing; no spawn Covenant shrine", OVERWORLD);
            return false;
        }
        ResourceLocation template = dungeon.surface().unwrap().get(0).data();
        List<StructurePiece> pieces = dungeon.build(level.registryAccess(), level.getStructureManager(), template, Rotation.getRandom(random),
                ground, random.nextLong(), level.getMinBuildHeight());
        if (pieces == null) return false;
        for (StructurePiece piece : pieces) {
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), random, piece.getBoundingBox(),
                    new ChunkPos(ground), ground);
        }
        LOGGER.info("Laid the spawn Covenant shrine at {}", ground);
        return true;
    }
}
