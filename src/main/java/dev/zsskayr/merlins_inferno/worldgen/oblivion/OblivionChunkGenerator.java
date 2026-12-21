package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.CaveColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionBiome;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionRock;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;

/**
 * The Oblivion's generator. Land, caves, fluids, rock and the biomes' ground all come from the core
 * ({@link OblivionTerrain}); nothing of them is left to vanilla's noise, aquifers, carvers or surface rules, which do not
 * run here. It is still a {@link NoiseBasedChunkGenerator} because structures recognise the dimension by its noise settings
 * and because the settings hold its height and its sea.
 *
 * <p>The Nether's own structures are raised to this dimension's sea, which lies 96 blocks higher than theirs. JSON:
 * {@code {"type": "merlins_inferno:oblivion", "settings": "merlins_inferno:oblivion", "biome_source": {"type": "merlins_inferno:oblivion"}}}.
 */
public final class OblivionChunkGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<OblivionChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings)
    ).apply(instance, instance.stable(OblivionChunkGenerator::new)));

    private static final int MIN_Y = OblivionTerrain.MIN_Y, HEIGHT = OblivionTerrain.HEIGHT;
    /** How far above the Nether's sea this one lies. */
    private static final int RAISED = OblivionWorld.SEA_LEVEL - 32;
    /** Blocks of ground that a full unit of a structure's terrain adaptation adds or takes. */
    private static final double BEARD = 16.0;

    public OblivionChunkGenerator(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings) {
        super(biomeSource, settings);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    /** Built on first use, once the blocks are registered. */
    private static final class States {
        static final BlockState[] OF = new BlockState[OblivionRock.ALL.length];

        static {
            for (OblivionRock rock : OblivionRock.ALL) {
                OF[rock.ordinal()] = switch (rock) {
                    case AIR -> Blocks.AIR.defaultBlockState();
                    case LAVA -> Blocks.LAVA.defaultBlockState();
                    case SOUL_LAVA -> ModFluids.SOUL_LAVA_BLOCK.get().defaultBlockState();
                    case BEDROCK -> Blocks.BEDROCK.defaultBlockState();
                    case BLIGHTSTONE -> ModBlocks.BLIGHTSTONE.get().defaultBlockState();
                    case CARMITE -> ModBlocks.CARMITE.get().defaultBlockState();
                    case NETHERRACK -> Blocks.NETHERRACK.defaultBlockState();
                    case BLIGHTSTONE_NYLIUM -> ModBlocks.BLIGHTSTONE_NYLIUM.get().defaultBlockState();
                    case CRIMSON_NYLIUM -> Blocks.CRIMSON_NYLIUM.defaultBlockState();
                    case NETHER_WART_BLOCK -> Blocks.NETHER_WART_BLOCK.defaultBlockState();
                    case SOUL_SAND -> Blocks.SOUL_SAND.defaultBlockState();
                    case SOUL_SOIL -> Blocks.SOUL_SOIL.defaultBlockState();
                    case GRAVEL -> Blocks.GRAVEL.defaultBlockState();
                    case BASALT -> Blocks.BASALT.defaultBlockState();
                    case SMOOTH_BASALT -> Blocks.SMOOTH_BASALT.defaultBlockState();
                    case BLACKSTONE -> Blocks.BLACKSTONE.defaultBlockState();
                    case MAGMA -> Blocks.MAGMA_BLOCK.defaultBlockState();
                    case FLESH -> ModBlocks.FLESH_BLOCK.get().defaultBlockState();
                    case POROUS_FLESH -> ModBlocks.POROUS_FLESH.get().defaultBlockState();
                    case GRAVE_SAND -> ModBlocks.GRAVE_SAND.get().defaultBlockState();
                    case GRAVE_SANDSTONE -> ModBlocks.GRAVE_SANDSTONE.get().defaultBlockState();
                    case BONE -> Blocks.BONE_BLOCK.defaultBlockState();
                    case SOUL_MAGMA -> ModBlocks.SOUL_MAGMA.get().defaultBlockState();
                    case RED_LYRIUM -> ModBlocks.RED_LYRIUM_BLOCK.get().defaultBlockState();
                    case LYRIUM_CRYSTAL -> ModBlocks.RED_LYRIUM_CLUSTER.get().defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.UP);
                    case LYRIUM_CRYSTAL_DOWN -> ModBlocks.RED_LYRIUM_CLUSTER.get().defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING, net.minecraft.core.Direction.DOWN);
                };
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------- terrain

    @Override
    public CompletableFuture<ChunkAccess> createBiomes(RandomState randomState, Blender blender, StructureManager structureManager, ChunkAccess chunk) {
        OblivionTerrain.prepare(chunk.getPos().getMiddleBlockX(), chunk.getPos().getMiddleBlockZ());
        return super.createBiomes(randomState, blender, structureManager, chunk);
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(Util.wrapThreadWithTaskName("oblivion_fill", () -> {
            for (LevelChunkSection section : chunk.getSections()) {
                section.acquire();
            }
            try {
                fill(structureManager, chunk);
            } finally {
                for (LevelChunkSection section : chunk.getSections()) {
                    section.release();
                }
            }
            return chunk;
        }), Util.backgroundExecutor());
    }

    private static void fill(StructureManager structureManager, ChunkAccess chunk) {
        OblivionTerrain.Core core = OblivionTerrain.core();
        ChunkPos pos = chunk.getPos();
        Heightmap floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG), surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        // heights no structure nearby reaches are left as the core has them
        int[] reach = beardReach(structureManager, pos);
        Beardifier beard = reach == null ? null : Beardifier.forStructuresInChunk(structureManager, pos);
        boolean[] solid = new boolean[HEIGHT];
        OblivionRock[] rock = new OblivionRock[HEIGHT];
        int low = Math.max(MIN_Y, chunk.getMinBuildHeight()), high = Math.min(MIN_Y + HEIGHT, chunk.getMaxBuildHeight());
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                int x = pos.getMinBlockX() + dx, z = pos.getMinBlockZ() + dz;
                OblivionColumn column = OblivionTerrain.column(x, z);
                CaveColumn hollows = OblivionTerrain.hollows(x, z);
                core.strata().carve(column, hollows, solid);
                if (beard != null) {
                    for (int y = Math.max(low + 5, reach[0]); y < Math.min(high, reach[1]); y++) {
                        double push = beard.compute(new DensityFunction.SinglePointContext(x, y, z));
                        if (push != 0) {
                            solid[y - MIN_Y] = depth(column, hollows, y) + BEARD * push > 0;
                        }
                    }
                }
                core.strata().fill(x, z, column, hollows, solid, rock);
                for (int y = high - 1; y >= low; y--) {
                    OblivionRock r = rock[y - MIN_Y];
                    if (r == OblivionRock.AIR) {
                        continue;
                    }
                    BlockState state = States.OF[r.ordinal()];
                    chunk.getSection(chunk.getSectionIndex(y)).setBlockState(dx, y & 15, dz, state, false);
                    floor.update(dx, y, dz, state);
                    surface.update(dx, y, dz, state);
                }
            }
        }
        OblivionRoadRuins.place(chunk, floor, surface);
        OblivionTrenchTunnels.place(chunk);
    }

    /** Blocks into the rock (positive) or out in the open (negative), straight up or down. */
    private static double depth(OblivionColumn column, CaveColumn hollows, int y) {
        double depth = column.top + 0.5 - y;
        for (int i = 0; i < hollows.count; i++) {
            depth = Math.min(depth, Math.max(hollows.floor[i] + 0.5 - y, y - hollows.ceiling[i] - 0.5));
        }
        return depth;
    }

    /** The heights that structures around a chunk want the ground changed at, or null when none does. */
    private static int[] beardReach(StructureManager structureManager, ChunkPos pos) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (StructureStart start : structureManager.startsForStructure(pos, structure -> structure.terrainAdaptation() != TerrainAdjustment.NONE)) {
            BoundingBox box = start.getBoundingBox();
            low = Math.min(low, box.minY() - Beardifier.BEARD_KERNEL_RADIUS);
            high = Math.max(high, box.maxY() + Beardifier.BEARD_KERNEL_RADIUS + 1);
        }
        return low > high ? null : new int[] {low, high};
    }

    /** The ground is dressed as it is laid. */
    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void buildSurface(ChunkAccess chunk, WorldGenerationContext context, RandomState random, StructureManager structureManager, BiomeManager biomeManager,
            Registry<Biome> biomes, Blender blender) {
    }

    /** The caves are the core's: the Nether's carver, which the vanilla biomes bring along, has no work here. */
    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomeManager, StructureManager structureManager, ChunkAccess chunk,
            GenerationStep.Carving step) {
    }

    // ------------------------------------------------------------------------------------------- what structures look at

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        OblivionColumn column = OblivionTerrain.column(x, z);
        if (column.lava != OblivionColumn.LAVA_NONE) {
            return type.isOpaque().test(States.OF[OblivionRock.LAVA.ordinal()]) ? column.fluidTop + 1 : column.top + 1;
        }
        CaveColumn hollows = OblivionTerrain.hollows(x, z);
        return (hollows.open ? hollows.floor[hollows.count - 1] : column.top) + 1;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        OblivionTerrain.Core core = OblivionTerrain.core();
        OblivionColumn column = OblivionTerrain.column(x, z);
        CaveColumn hollows = OblivionTerrain.hollows(x, z);
        boolean[] solid = new boolean[HEIGHT];
        OblivionRock[] rock = new OblivionRock[HEIGHT];
        core.strata().carve(column, hollows, solid);
        core.strata().fill(x, z, column, hollows, solid, rock);
        BlockState[] states = new BlockState[HEIGHT];
        for (int i = 0; i < HEIGHT; i++) {
            states[i] = States.OF[rock[i].ordinal()];
        }
        return new NoiseColumn(MIN_Y, states);
    }

    // ---------------------------------------------------------------------------------------------------- structures

    @Override
    public void createStructures(RegistryAccess registryAccess, ChunkGeneratorStructureState structureState, StructureManager structureManager, ChunkAccess chunk,
            StructureTemplateManager structureTemplateManager) {
        super.createStructures(registryAccess, structureState, structureManager, chunk, structureTemplateManager);
        Registry<Structure> registry = registryAccess.registryOrThrow(Registries.STRUCTURE);
        for (Map.Entry<Structure, StructureStart> entry : List.copyOf(chunk.getAllStarts().entrySet())) {
            StructureStart start = entry.getValue();
            ResourceKey<Structure> key = registry.getResourceKey(entry.getKey()).orElse(null);
            if (key == null || !start.isValid()) {
                continue;
            }
            if (key == BuiltinStructures.FORTRESS && overTrench(start.getBoundingBox())) {
                chunk.setStartForStructure(entry.getKey(), StructureStart.INVALID_START);
                continue;
            }
            int up = raise(key, start);
            if (up != 0) {
                start.getPieces().forEach(piece -> piece.move(0, up, 0));
                chunk.setStartForStructure(entry.getKey(), new StructureStart(entry.getKey(), start.getChunkPos(), start.getReferences(), new PiecesContainer(start.getPieces())));
            }
        }
    }

    private static final ResourceKey<Structure> TRENCH_TOWER = ResourceKey.create(Registries.STRUCTURE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("merlins_inferno", "downreach"));
    /** How many regions of the tunnels out from the asker a tower is looked for: about 12 km. */
    private static final int TOWER_REACH = 6;

    /** The towers are built with the terrain, not from a start, so the generator itself says where the nearest stands. */
    @Override
    public com.mojang.datafixers.util.Pair<BlockPos, Holder<Structure>> findNearestMapStructure(net.minecraft.server.level.ServerLevel level,
            net.minecraft.core.HolderSet<Structure> structures, BlockPos pos, int searchRadius, boolean skipKnownStructures) {
        for (Holder<Structure> holder : structures) {
            if (holder.is(TRENCH_TOWER)) {
                int[] tower = OblivionTerrain.core().tunnels().nearestTower(pos.getX(), pos.getZ(), TOWER_REACH);
                if (tower != null) {
                    return com.mojang.datafixers.util.Pair.of(new BlockPos(tower[0], tower[1] + 1, tower[2]), holder);
                }
            }
        }
        return super.findNearestMapStructure(level, structures, pos, searchRadius, skipKnownStructures);
    }

    /** Whether any of a box stands over a trench: no fortress is built over the Scalding Deep. */
    private static boolean overTrench(BoundingBox box) {
        for (int x = box.minX(); x <= box.maxX() + 15; x += 16) {
            for (int z = box.minZ(); z <= box.maxZ() + 15; z += 16) {
                if (OblivionTerrain.column(Math.min(x, box.maxX()), Math.min(z, box.maxZ())).biome == OblivionBiome.SCALDING_DEEP) {
                    return true;
                }
            }
        }
        return false;
    }

    /** How far up a structure made for the Nether's heights has to go; 0 for any other, and for one already raised. */
    private static int raise(ResourceKey<Structure> key, StructureStart start) {
        boolean portal = key == BuiltinStructures.RUINED_PORTAL_NETHER, bastion = key == BuiltinStructures.BASTION_REMNANT;
        if (!portal && !bastion && key != BuiltinStructures.FORTRESS) {
            return 0;
        }
        BoundingBox first = start.getPieces().get(0).getBoundingBox();
        if (start.getBoundingBox().minY() >= OblivionWorld.SEA_LEVEL - 24) {
            return 0;
        }
        OblivionColumn column = OblivionTerrain.column(first.getCenter().getX(), first.getCenter().getZ());
        if (portal) {
            int ground = Integer.MAX_VALUE;
            for (int i = 0; i < 4; i++) {
                OblivionColumn corner = OblivionTerrain.column((i & 1) == 0 ? first.minX() : first.maxX(), (i & 2) == 0 ? first.minZ() : first.maxZ());
                ground = Math.min(ground, corner.lava != OblivionColumn.LAVA_NONE ? corner.fluidTop : corner.top);
            }
            return ground - 1 - first.minY();
        }
        // a bastion is sunk into the land it stands in, so that its upper halls stand clear of it
        return bastion ? Math.max(RAISED, Math.min(RAISED + 48, column.top - 18 - 33)) : RAISED;
    }
}
