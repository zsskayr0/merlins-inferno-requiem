package dev.zsskayr.merlins_inferno.worldgen.evergarden;

import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureSet;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * The Evergarden's generator: vanilla's noise generator, with the terrain coming from the core through
 * {@link EvergardenDensity}, plus the three things the noise generator cannot do by itself.
 *
 * <ul>
 * <li>Water standing above the sea. Rivers, lakes and crater lakes get their water (or lava) here, as still source
 * blocks up to the level the core gives each column; the core guarantees banks around every level.</li>
 * <li>The rock of the volcanoes, laid over what the surface rules made of the cone.</li>
 * <li>No strongholds: the Evergarden keeps every other structure its biomes allow.</li>
 * </ul>
 *
 * JSON: {@code {"type": "merlins_inferno:evergarden", "settings": "merlins_inferno:evergarden", "biome_source": {"type": "merlins_inferno:evergarden"}}}.
 */
public final class EvergardenChunkGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<EvergardenChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(NoiseBasedChunkGenerator::generatorSettings)
    ).apply(instance, instance.stable(EvergardenChunkGenerator::new)));

    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState LAVA = Blocks.LAVA.defaultBlockState();
    /** A cave mouth under raised water is flooded this deep at most. */
    private static final int MAX_FLOOD = 24;

    public EvergardenChunkGenerator(BiomeSource biomeSource, Holder<NoiseGeneratorSettings> settings) {
        super(biomeSource, settings);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structureSets, RandomState randomState, long seed) {
        return ChunkGeneratorStructureState.createForFlat(randomState, seed, getBiomeSource(), structureSets.listElements()
                .filter(set -> set.value().structures().stream().noneMatch(entry -> entry.structure().is(BuiltinStructures.STRONGHOLD)))
                .map(set -> (Holder<StructureSet>) set));
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState randomState, StructureManager structureManager, ChunkAccess chunk) {
        return super.fillFromNoise(blender, randomState, structureManager, chunk).thenApply(filled -> {
            fillRaisedFluids(filled);
            return filled;
        });
    }

    private static void fillRaisedFluids(ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = pos.getMinBlockX() + dx, z = pos.getMinBlockZ() + dz;
                Column column = EvergardenTerrain.column(x, z);
                if (column.fluidTop == Column.NO_FLUID) {
                    continue;
                }
                BlockState fluid = column.lava ? LAVA : WATER;
                int floor = Math.max(chunk.getMinBuildHeight(), column.fluidTop - MAX_FLOOD);
                for (int y = column.fluidTop; y >= floor; y--) {
                    cursor.set(x, y, z);
                    if (!chunk.getBlockState(cursor).isAir()) {
                        break;
                    }
                    chunk.setBlockState(cursor, fluid, false);
                }
            }
        }
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
        super.buildSurface(level, structureManager, random, chunk);
        dressVolcanoes(chunk);
    }

    /** Active cones are basalt and blackstone to the foot; dormant ones keep their soil and show rock only near the rim. */
    private static void dressVolcanoes(ChunkAccess chunk) {
        ChunkPos pos = chunk.getPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < 16; dz++) {
            for (int dx = 0; dx < 16; dx++) {
                int x = pos.getMinBlockX() + dx, z = pos.getMinBlockZ() + dz;
                Column column = EvergardenTerrain.column(x, z);
                if (column.volcano <= 0 || (!column.activeVolcano && column.volcano < 0.8)) {
                    continue;
                }
                boolean active = column.activeVolcano;
                double strength = column.volcano;
                int top = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, dx, dz);
                for (int depth = 0; depth < 4; depth++) {
                    cursor.set(x, top - depth, z);
                    BlockState state = chunk.getBlockState(cursor);
                    if (state.isAir() || !state.getFluidState().isEmpty()) {
                        continue;
                    }
                    double roll = Noise.unit(Noise.hash(0x564F4CL, x, z, top - depth));
                    BlockState rock;
                    if (active) {
                        rock = strength > 0.93 && roll < 0.12 ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                : roll < 0.45 ? Blocks.BASALT.defaultBlockState()
                                : roll < 0.62 ? Blocks.SMOOTH_BASALT.defaultBlockState() : Blocks.BLACKSTONE.defaultBlockState();
                    } else {
                        rock = roll < 0.3 ? Blocks.TUFF.defaultBlockState() : roll < 0.5 ? Blocks.ANDESITE.defaultBlockState()
                                : Blocks.STONE.defaultBlockState();
                    }
                    chunk.setBlockState(cursor, rock, false);
                }
            }
        }
    }
}
