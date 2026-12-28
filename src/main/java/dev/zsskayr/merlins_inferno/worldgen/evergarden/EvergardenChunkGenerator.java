package dev.zsskayr.merlins_inferno.worldgen.evergarden;

import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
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
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.WaterSeal;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestGround;

/**
 * The Evergarden's generator: vanilla's noise generator, with the terrain coming from the core through
 * {@link EvergardenDensity}, plus the three things the noise generator cannot do by itself.
 *
 * <ul>
 * <li>Water standing above the sea. Rivers, lakes and crater lakes get their water (or lava) here, as still source
 * blocks up to the level the core gives each column; the core guarantees banks around every level.</li>
 * <li>The rock of the volcanoes, laid over what the surface rules made of the cone.</li>
 * <li>No strongholds, and none of the structures that exist to house the undead (ocean ruins, trial chambers): the
 * Evergarden has no undead. It keeps every other structure its biomes allow.</li>
 * <li>No ravines: canyon carvers are skipped, including the ones the vanilla oceans and beaches list. Caves stay, but none
 * is dug through a river, lake or crater lake ({@link WaterSeal}).</li>
 * <li>The wild nests of the wyverns have their ground to themselves ({@link NestGround}).</li>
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
                .filter(set -> set.value().structures().stream().noneMatch(entry -> entry.structure().is(BuiltinStructures.STRONGHOLD)
                        || entry.structure().is(BuiltinStructures.OCEAN_RUIN_COLD) || entry.structure().is(BuiltinStructures.OCEAN_RUIN_WARM)
                        || entry.structure().is(BuiltinStructures.TRIAL_CHAMBERS)))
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
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structureManager, ChunkAccess chunk,
            StructureTemplateManager templates) {
        super.createStructures(registries, state, structureManager, chunk, templates);
        NestGround.clearStarts(registries, state.getLevelSeed(), chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {
        if (NestGround.holds(level, chunk.getPos())) {
            NestGround.decorate(this, level, chunk, structureManager);
        } else {
            super.applyBiomeDecoration(level, chunk, structureManager);
        }
    }

    /** Vanilla's carving pass, minus the canyon carvers, and with the waters that stand above the sea left whole. */
    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, net.minecraft.world.level.biome.BiomeManager biomeManager,
            StructureManager structureManager, ChunkAccess chunk, net.minecraft.world.level.levelgen.GenerationStep.Carving step) {
        net.minecraft.world.level.biome.BiomeManager biomes = biomeManager.withDifferentSource(
                (x, y, z) -> this.biomeSource.getNoiseBiome(x, y, z, random.sampler()));
        net.minecraft.world.level.levelgen.WorldgenRandom carverRandom = new net.minecraft.world.level.levelgen.WorldgenRandom(
                new net.minecraft.world.level.levelgen.LegacyRandomSource(net.minecraft.world.level.levelgen.RandomSupport.generateUniqueSeed()));
        ChunkPos center = chunk.getPos();
        // The noise chunk is not saved to disk: a chunk reloaded between the noise and carver steps has none, so rebuild it like vanilla.
        net.minecraft.world.level.levelgen.NoiseChunk noiseChunk = chunk.getOrCreateNoiseChunk(c -> {
            net.minecraft.world.level.levelgen.NoiseGeneratorSettings noiseSettings = generatorSettings().value();
            net.minecraft.world.level.levelgen.Aquifer.FluidStatus lava = new net.minecraft.world.level.levelgen.Aquifer.FluidStatus(-54,
                    net.minecraft.world.level.block.Blocks.LAVA.defaultBlockState());
            net.minecraft.world.level.levelgen.Aquifer.FluidStatus sea = new net.minecraft.world.level.levelgen.Aquifer.FluidStatus(
                    noiseSettings.seaLevel(), noiseSettings.defaultFluid());
            int lavaCeiling = Math.min(-54, noiseSettings.seaLevel());
            return net.minecraft.world.level.levelgen.NoiseChunk.forChunk(c, random,
                    net.minecraft.world.level.levelgen.Beardifier.forStructuresInChunk(structureManager, c.getPos()), noiseSettings,
                    (x, y, z) -> y < lavaCeiling ? lava : sea, net.minecraft.world.level.levelgen.blending.Blender.of(level));
        });
        net.minecraft.world.level.levelgen.Aquifer aquifer = noiseChunk.aquifer();
        net.minecraft.world.level.levelgen.carver.CarvingContext context = new net.minecraft.world.level.levelgen.carver.CarvingContext(
                this, level.registryAccess(), chunk.getHeightAccessorForGeneration(), noiseChunk, random, generatorSettings().value().surfaceRule());
        net.minecraft.world.level.chunk.CarvingMask mask = ((net.minecraft.world.level.chunk.ProtoChunk) chunk).getOrCreateCarvingMask(step);
        WaterSeal seal = new WaterSeal(center.x, center.z, EvergardenTerrain::column);
        mask.setAdditionalMask(seal::holds);
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                ChunkPos from = new ChunkPos(center.x + dx, center.z + dz);
                net.minecraft.world.level.biome.BiomeGenerationSettings settings = level.getChunk(from.x, from.z).carverBiome(
                        () -> this.getBiomeGenerationSettings(this.biomeSource.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(from.getMinBlockX()), 0,
                                net.minecraft.core.QuartPos.fromBlock(from.getMinBlockZ()), random.sampler())));
                int index = 0;
                for (Holder<net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver<?>> holder : settings.getCarvers(step)) {
                    net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver<?> carver = holder.value();
                    carverRandom.setLargeFeatureSeed(seed + index, from.x, from.z);
                    index++;
                    if (carver.worldCarver() instanceof net.minecraft.world.level.levelgen.carver.CanyonWorldCarver) {
                        continue;
                    }
                    if (carver.isStartChunk(carverRandom)) {
                        carver.carve(context, chunk, biomes::getBiome, carverRandom, aquifer, from, mask);
                    }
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
                // Vestra keeps its sand even where a volcanic cone reaches the coast.
                if (column.biome == dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome.VESTRA
                        || column.volcano <= 0 || (!column.activeVolcano && column.volcano < 0.8)) {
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
