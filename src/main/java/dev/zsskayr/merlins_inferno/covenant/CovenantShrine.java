package dev.zsskayr.merlins_inferno.covenant;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/**
 * The Covenant shrine: a small worn platform with three pillars, each crowned by one route's Covenant Stone.
 * <ul>
 *   <li>One is built 15-45 blocks from the world spawn, <b>only in a world created with the mod</b>: the flag is set when the world
 *   picks its first spawn ({@link LevelEvent.CreateSpawnPosition}, never fired for an existing save), and the shrine is built on the
 *   first server tick. Installing the mod into an old world, or a spawn-structure mod, never gets a shrine dropped on top of it.</li>
 *   <li>Others are scattered, rarely, through the Overworld as a feature ({@code worldgen.feature.CovenantShrineFeature}).</li>
 * </ul>
 */
public final class CovenantShrine {
    private static final int RADIUS = 3;
    private static final int MIN_DISTANCE = 15, MAX_DISTANCE = 45, TRIES = 32;

    public CovenantShrine() {
    }

    /** Builds the shrine centred on {@code centre}, whose y is the ground surface (the first air block). */
    public static void build(WorldGenLevel level, BlockPos centre, RandomSource random) {
        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                if (Math.abs(dx) == RADIUS && Math.abs(dz) == RADIUS) continue; // rounded corners
                BlockPos floor = centre.offset(dx, -1, dz);
                level.setBlock(floor, floorBlock(random), Block.UPDATE_CLIENTS);
                // A short footing down to the ground, so the floor never floats over a dip.
                for (int down = 1; down <= 4 && level.getBlockState(floor.below(down)).canBeReplaced(); down++) {
                    level.setBlock(floor.below(down), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                for (int up = 0; up <= 4; up++) {
                    BlockPos air = centre.offset(dx, up, dz);
                    if (!level.getBlockState(air).isAir()) level.setBlock(air, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        pillar(level, centre.offset(-2, 0, -1), ModBlocks.INFERNAL_COVENANT_STONE.get().defaultBlockState(), random);
        pillar(level, centre.offset(2, 0, -1), ModBlocks.ANGELIC_COVENANT_STONE.get().defaultBlockState(), random);
        pillar(level, centre.offset(0, 0, 2), ModBlocks.MUNDANE_COVENANT_STONE.get().defaultBlockState(), random);
    }

    private static void pillar(WorldGenLevel level, BlockPos base, BlockState stone, RandomSource random) {
        level.setBlock(base, Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.above(), random.nextInt(3) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.above(2), stone, Block.UPDATE_CLIENTS);
    }

    private static BlockState floorBlock(RandomSource random) {
        int roll = random.nextInt(10);
        if (roll < 2) return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        if (roll < 4) return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        return Blocks.STONE_BRICKS.defaultBlockState();
    }

    /** True when the 7x7 footprint around {@code centre} is dry land with no more than 2 blocks of slope. */
    public static boolean suitable(WorldGenLevel level, BlockPos centre) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
        for (int dx = -RADIUS; dx <= RADIUS; dx += RADIUS) {
            for (int dz = -RADIUS; dz <= RADIUS; dz += RADIUS) {
                BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.offset(dx, 0, dz));
                BlockState ground = level.getBlockState(top.below());
                if (!ground.getFluidState().isEmpty() || !ground.isSolid()) return false;
                min = Math.min(min, top.getY());
                max = Math.max(max, top.getY());
            }
        }
        return max - min <= 2;
    }

    // --- The spawn shrine ---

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
        for (int i = 0; i < TRIES; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            BlockPos column = spawn.offset((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (best == null) best = top;
            if (suitable(level, top)) {
                best = top;
                break;
            }
        }
        build(level, best, random);
    }
}
