package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.mixin.ChunkGeneratorAccessor;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Keeps the ground of the wild nests to themselves: no other structure starts on it, and no tree or grass of the biome grows in it. */
public final class NestGround {
    /** From the middle of a chunk to its corner. */
    private static final double CORNER = 11.4;
    /** How far round a nest no other structure starts. */
    private static final int CLEAR = 24;

    private NestGround() {}

    /** Takes back what started in that chunk, if it stands where a nest is. */
    public static void clearStarts(RegistryAccess registries, long seed, ChunkAccess chunk) {
        Map<Structure, StructureStart> starts = chunk.getAllStarts();
        if (starts.values().stream().noneMatch(s -> s.isValid() && !(s.getStructure() instanceof WildNestStructure))) return;
        WildNestPlacement placement = WildNestPlacement.of(registries);
        ChunkPos pos = chunk.getPos();
        if (placement == null || placement.sites(seed).at(pos.getMiddleBlockX(), pos.getMiddleBlockZ(), CLEAR) == null) return;
        for (Structure structure : new ArrayList<>(starts.keySet())) if (!(structure instanceof WildNestStructure)) chunk.setStartForStructure(structure, StructureStart.INVALID_START);
    }

    /** Whether all of that chunk is a nest's own. */
    public static boolean holds(WorldGenLevel level, ChunkPos pos) {
        WildNestPlacement placement = WildNestPlacement.of(level.registryAccess());
        if (placement == null) return false;
        NestSite site = placement.sites(level.getSeed()).at(pos.getMiddleBlockX(), pos.getMiddleBlockZ(), 0);
        return site != null && site.holds(pos.getMiddleBlockX(), pos.getMiddleBlockZ(), CORNER);
    }

    /** The game's own decoration of a chunk, with the same dice, but of the biome only what lies underground: ores and the like. */
    public static void decorate(ChunkGenerator generator, WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        ChunkPos pos = chunk.getPos();
        SectionPos section = SectionPos.of(pos, level.getMinSection());
        BlockPos origin = section.origin();
        Registry<Structure> all = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        List<FeatureSorter.StepFeatureData> steps = ((ChunkGeneratorAccessor) generator).merlins_inferno$featuresPerStep().get();
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0));
        long seed = random.setDecorationSeed(level.getSeed(), origin.getX(), origin.getZ());
        Set<Holder<Biome>> biomes = new HashSet<>();
        ChunkPos.rangeClosed(pos, 1).forEach(near -> { for (LevelChunkSection part : level.getChunk(near.x, near.z).getSections()) part.getBiomes().getAll(biomes::add); });
        biomes.retainAll(generator.getBiomeSource().possibleBiomes());
        BoundingBox area = new BoundingBox(pos.getMinBlockX(), level.getMinBuildHeight() + 1, pos.getMinBlockZ(), pos.getMaxBlockX(), level.getMaxBuildHeight() - 1, pos.getMaxBlockZ());
        for (GenerationStep.Decoration step : GenerationStep.Decoration.values()) {
            int k = step.ordinal(), n = 0;
            if (structures.shouldGenerateStructures()) for (Structure structure : all) {
                if (structure.step() != step) continue;
                random.setFeatureSeed(seed, n++, k);
                level.setCurrentlyGenerating(() -> String.valueOf(all.getKey(structure)));
                for (StructureStart start : structures.startsForStructure(section, structure)) start.placeInChunk(level, structures, generator, random, area, pos);
            }
            if (k > GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal() || k >= steps.size()) continue;
            FeatureSorter.StepFeatureData features = steps.get(k);
            Set<Integer> grow = new java.util.TreeSet<>();
            for (Holder<Biome> biome : biomes) {
                List<HolderSet<PlacedFeature>> own = generator.getBiomeGenerationSettings(biome).features();
                if (k < own.size()) own.get(k).forEach(f -> grow.add(features.indexMapping().applyAsInt(f.value())));
            }
            for (int i : grow) {
                PlacedFeature feature = features.features().get(i);
                random.setFeatureSeed(seed, i, k);
                level.setCurrentlyGenerating(feature::toString);
                feature.placeWithBiomeCheck(level, generator, random, origin);
            }
        }
        level.setCurrentlyGenerating(null);
    }
}
