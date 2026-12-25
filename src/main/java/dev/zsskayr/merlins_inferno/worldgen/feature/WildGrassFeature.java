package dev.zsskayr.merlins_inferno.worldgen.feature;

import dev.zsskayr.merlins_inferno.block.WildGrassBlock;
import dev.zsskayr.merlins_inferno.block.flora.FloraFamily;
import dev.zsskayr.merlins_inferno.block.flora.FloraSpecies;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenChunkGenerator;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenTerrain;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.RiverBed;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WildFlora;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WildGrass;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Lays the grass of one Evergarden chunk, vanilla's included, as {@link WildGrass} has it, and the wild flora of {@link WildFlora}, with the bed of the rivers under it. It runs once per chunk, last of its
 * step, so that trees, flowers and the biomes' own plants keep their places and grass fills in round them.
 */
public final class WildGrassFeature extends Feature<NoneFeatureConfiguration> {
    /** Blocks round a trunk that it shelters from snow. */
    private static final int SHELTER = 5;
    /** How far trunks matter to the flora, and how far from the bank reeds stand in the water. */
    private static final int WOODS = 7, WADE = 3;
    /** Deepest water, in blocks, that weeds grow in and that lilies float on. */
    private static final int DEEP = 6, CALM = 2;

    public WildGrassFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!(context.chunkGenerator() instanceof EvergardenChunkGenerator)) return false;
        WorldGenLevel level = context.level();
        WildGrass grass = EvergardenTerrain.grass();
        int chunkX = SectionPos.blockToSectionCoord(context.origin().getX()), chunkZ = SectionPos.blockToSectionCoord(context.origin().getZ());
        WildGrass.Ground ground = grass.ground(chunkX, chunkZ);
        byte[] plants = grass.chunk(chunkX, chunkZ, ground);
        WildFlora.Growth flora = EvergardenTerrain.flora().chunk(chunkX, chunkZ, ground, plants, trunks(level, ground, chunkX, chunkZ));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean placed = rivers(level, flora, chunkX, chunkZ);
        for (int i = 0; i < plants.length; i++) {
            if (plants[i] == WildGrass.NONE && flora.land()[i] == null) continue;
            int x = SectionPos.sectionToBlockCoord(chunkX, i & 15), z = SectionPos.sectionToBlockCoord(chunkZ, i >> 4);
            // the ground as the terrain left it, under any tree
            pos.set(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z), z);
            if (level.isEmptyBlock(pos)) {
                BlockPos at = pos.immutable();
                if (flora.land()[i] != null && flower(level, at, flora.land()[i])) placed = true;
                else if (plants[i] != WildGrass.NONE) placed |= plant(level, grass, at, plants[i]);
            }
        }
        return placed;
    }

    /** Lays the river bed and plants the water. */
    private static boolean rivers(WorldGenLevel level, WildFlora.Growth flora, int chunkX, int chunkZ) {
        int x0 = SectionPos.sectionToBlockCoord(chunkX), z0 = SectionPos.sectionToBlockCoord(chunkZ);
        int[] floors = new int[RiverBed.SIDE * RiverBed.SIDE], water = new int[256];
        for (int dz = -RiverBed.MARGIN; dz < 16 + RiverBed.MARGIN; dz++) {
            for (int dx = -RiverBed.MARGIN; dx < 16 + RiverBed.MARGIN; dx++) {
                floors[RiverBed.at(dx, dz)] = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x0 + dx, z0 + dz);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int i = 0; i < 256; i++) {
            int floor = floors[RiverBed.at(i & 15, i >> 4)];
            water[i] = floor - 1;
            pos.set(x0 + (i & 15), floor, z0 + (i >> 4));
            while (water[i] < floor + DEEP && level.isWaterAt(pos)) {
                water[i]++;
                pos.move(0, 1, 0);
            }
            any |= water[i] >= floor;
        }
        if (!any) return false;
        RiverBed.Laid bed = EvergardenTerrain.riverBed().lay(chunkX, chunkZ, floors, water, flora);
        for (int i = 0; i < 256; i++) {
            int floor = floors[RiverBed.at(i & 15, i >> 4)], x = x0 + (i & 15), z = z0 + (i >> 4);
            if (water[i] < floor) continue;
            if (bed.kind()[i] != RiverBed.NONE) floor = lay(level, pos.set(x, floor, z), bed, i, floor);
            plantWater(level, new BlockPos(x, floor, z), water[i] - floor + 1, flora, i);
        }
        return true;
    }

    /** Lays one column of the bed. Only loose ground gives way to it: rock and anything built stay. Returns the lowest block of water. */
    private static int lay(WorldGenLevel level, BlockPos.MutableBlockPos pos, RiverBed.Laid bed, int i, int floor) {
        BlockState state = switch (bed.kind()[i]) {
            case RiverBed.CLAY -> Blocks.CLAY.defaultBlockState();
            case RiverBed.MUD -> Blocks.MUD.defaultBlockState();
            case RiverBed.SAND -> Blocks.SAND.defaultBlockState();
            case RiverBed.MOSSY -> ModBlocks.MOSSY_RIVER_PEBBLES.get().defaultBlockState();
            case RiverBed.MURKY -> ModBlocks.MURKY_RIVER_PEBBLES.get().defaultBlockState();
            case RiverBed.PALE -> ModBlocks.PALE_RIVER_PEBBLES.get().defaultBlockState();
            case RiverBed.DARK -> ModBlocks.DARK_RIVER_PEBBLES.get().defaultBlockState();
            default -> ModBlocks.RIVER_PEBBLES.get().defaultBlockState();
        };
        boolean laid = false;
        for (int y = floor - 1; y >= bed.low()[i]; y--) {
            BlockState there = level.getBlockState(pos.setY(y));
            if (!there.is(BlockTags.DIRT) && !there.is(BlockTags.SAND) && !there.is(Blocks.GRAVEL) && !there.is(Blocks.CLAY)
                    && !there.is(ModBlocks.MIRE_SOIL.get())) break;
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            laid = true;
        }
        if (!laid || bed.floor()[i] == floor || !level.getBlockState(pos.setY(floor)).is(Blocks.WATER)) return floor;
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return bed.floor()[i];
    }

    private static void plantWater(WorldGenLevel level, BlockPos pos, int depth, WildFlora.Growth flora, int i) {
        if (flora.water()[i] != null && depth == 1 && level.isEmptyBlock(pos.above()) && byBank(level, pos) && flower(level, pos, flora.water()[i])) return;
        if (flora.seagrass()[i]) {
            boolean tall = depth > 1 && level.getRandom().nextFloat() < .3F;
            sink(level, pos, (tall ? Blocks.TALL_SEAGRASS : Blocks.SEAGRASS).defaultBlockState());
        }
        if (flora.bed()[i] != null && depth <= DEEP) {
            sink(level, pos, Species.STATES.get(depth == 1 && flora.bed()[i] == WildFlora.Plant.TALL_RIBBON ? WildFlora.Plant.RIBBON : flora.bed()[i]));
        }
        if (flora.surface()[i] != null && depth <= CALM && level.isEmptyBlock(pos.above(depth))) flower(level, pos.above(depth), flora.surface()[i]);
    }

    /** Puts a plant that lives under water where there is nothing but water. */
    private static void sink(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!level.getBlockState(pos).is(Blocks.WATER) || !state.canSurvive(level, pos)) return;
        if (!(state.getBlock() instanceof DoublePlantBlock)) level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        else if (level.getBlockState(pos.above()).is(Blocks.WATER)) DoublePlantBlock.placeAt(level, state, pos, Block.UPDATE_CLIENTS);
    }

    private static boolean flower(WorldGenLevel level, BlockPos pos, WildFlora.Plant plant) {
        BlockState state = Species.STATES.get(plant);
        if (!state.canSurvive(level, pos)) return false;
        if (!(state.getBlock() instanceof DoublePlantBlock)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            return true;
        }
        if (!level.isEmptyBlock(pos.above())) return false;
        DoublePlantBlock.placeAt(level, state, pos, Block.UPDATE_CLIENTS);
        return true;
    }

    /** The plants as blocks; apart, so that it waits for the blocks to be registered. */
    private static final class Species {
        static final Map<WildFlora.Plant, BlockState> STATES = new EnumMap<>(WildFlora.Plant.class);
        static {
            for (Block block : List.of(ModBlocks.WILDFLOWERS.get(), ModBlocks.TALL_WILDFLOWERS.get(), ModBlocks.WILD_FERN.get(), ModBlocks.REEDS.get(), ModBlocks.WILD_SHRUB.get(),
                    ModBlocks.RIVER_WEED.get(), ModBlocks.TALL_RIVER_WEED.get(), ModBlocks.WATER_LILY.get())) {
                FloraFamily family = (FloraFamily) block;
                for (FloraSpecies species : family.species().getPossibleValues()) {
                    STATES.put(WildFlora.Plant.valueOf(species.name()), family.withSpecies(block.defaultBlockState(), species));
                }
            }
        }
    }

    /** Whether there is dry land beside, a step up from the water at most. */
    private static boolean byBank(WorldGenLevel level, BlockPos water) {
        for (BlockPos by : BlockPos.betweenClosed(water.offset(-WADE, 0, -WADE), water.offset(WADE, 0, WADE))) {
            if (level.getBlockState(by).isSolidRender(level, by) && !level.getBlockState(by.above(2)).isSolidRender(level, by.above(2))) return true;
        }
        return false;
    }

    /** Blocks from each column of the chunk to the nearest trunk. */
    private static double[] trunks(WorldGenLevel level, WildGrass.Ground ground, int chunkX, int chunkZ) {
        double[] far = new double[256];
        Arrays.fill(far, WOODS + 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = -WOODS; z < 16 + WOODS; z++) {
            for (int x = -WOODS; x < 16 + WOODS; x++) {
                pos.set((chunkX << 4) + x, ground.top(x, z) + 2, (chunkZ << 4) + z);
                if (!level.getBlockState(pos).is(BlockTags.LOGS)) continue;
                for (int dz = Math.max(0, z - WOODS); dz <= Math.min(15, z + WOODS); dz++) {
                    for (int dx = Math.max(0, x - WOODS); dx <= Math.min(15, x + WOODS); dx++) {
                        far[dz * 16 + dx] = Math.min(far[dz * 16 + dx], Math.hypot(dx - x, dz - z));
                    }
                }
            }
        }
        return far;
    }

    private static boolean plant(WorldGenLevel level, WildGrass grass, BlockPos pos, byte plant) {
        BlockState state = switch (plant) {
            case WildGrass.SHORT -> Blocks.SHORT_GRASS.defaultBlockState();
            case WildGrass.TALL -> Blocks.TALL_GRASS.defaultBlockState();
            case WildGrass.FERN -> Blocks.FERN.defaultBlockState();
            case WildGrass.LARGE_FERN -> Blocks.LARGE_FERN.defaultBlockState();
            case WildGrass.TALL_WILD -> ModBlocks.TALL_WILD_GRASS.get().defaultBlockState();
            case WildGrass.THIN -> ModBlocks.WILD_GRASS.get().defaultBlockState().setValue(WildGrassBlock.THIN, true);
            default -> ModBlocks.WILD_GRASS.get().grownAt(level, pos);
        };
        // the vanilla ones do not take to mire soil, and tall ones may lack the room
        if (!state.canSurvive(level, pos) || state.getBlock() instanceof DoublePlantBlock && !level.isEmptyBlock(pos.above())) {
            state = ModBlocks.WILD_GRASS.get().grownAt(level, pos);
            if (!state.canSurvive(level, pos)) return false;
        }
        if (state.hasProperty(WildGrassBlock.SNOW) && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY()
                && level.getBiome(pos).value().shouldSnow(level, pos)) {
            state = state.setValue(WildGrassBlock.SNOW, grass.snow(pos.getX(), pos.getZ(), toTrunk(level, pos)));
            BlockState soil = level.getBlockState(pos.below());
            if (soil.hasProperty(SnowyDirtBlock.SNOWY)) level.setBlock(pos.below(), soil.setValue(SnowyDirtBlock.SNOWY, true), Block.UPDATE_CLIENTS);
        }
        if (state.getBlock() instanceof DoublePlantBlock) DoublePlantBlock.placeAt(level, state, pos, Block.UPDATE_CLIENTS);
        else level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        return true;
    }

    private static double toTrunk(WorldGenLevel level, BlockPos pos) {
        double nearest = SHELTER;
        BlockPos.MutableBlockPos by = new BlockPos.MutableBlockPos();
        for (int dz = -SHELTER; dz <= SHELTER; dz++) {
            for (int dx = -SHELTER; dx <= SHELTER; dx++) {
                double far = Math.sqrt(dx * dx + dz * dz);
                if (far < nearest && level.getBlockState(by.setWithOffset(pos, dx, 1, dz)).is(BlockTags.LOGS)) nearest = far;
            }
        }
        return nearest;
    }
}
