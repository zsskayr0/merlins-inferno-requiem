package dev.zsskayr.merlins_inferno.registry;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.worldgen.elysium.ElysiumBiomeSource;
import dev.zsskayr.merlins_inferno.worldgen.elysium.ElysiumChunkGenerator;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenBiomeSource;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenChunkGenerator;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenDensity;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.OblivionBiomeSource;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.OblivionChunkGenerator;

/** Chunk generator, biome source and density function types of this mod ({@code merlins_inferno:elysium}, {@code :evergarden}, {@code :oblivion}). */
public final class ModChunkGenerators {
    public static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, Merlins_inferno.MODID);
    public static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, Merlins_inferno.MODID);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<ElysiumChunkGenerator>> ELYSIUM_GENERATOR =
            CHUNK_GENERATORS.register("elysium", () -> ElysiumChunkGenerator.CODEC);
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<ElysiumBiomeSource>> ELYSIUM_BIOME_SOURCE =
            BIOME_SOURCES.register("elysium", () -> ElysiumBiomeSource.CODEC);

    public static final DeferredRegister<MapCodec<? extends net.minecraft.world.level.levelgen.DensityFunction>> DENSITY_FUNCTIONS =
            DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, Merlins_inferno.MODID);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<EvergardenChunkGenerator>> EVERGARDEN_GENERATOR =
            CHUNK_GENERATORS.register("evergarden", () -> EvergardenChunkGenerator.CODEC);
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<EvergardenBiomeSource>> EVERGARDEN_BIOME_SOURCE =
            BIOME_SOURCES.register("evergarden", () -> EvergardenBiomeSource.CODEC);
    public static final DeferredHolder<MapCodec<? extends net.minecraft.world.level.levelgen.DensityFunction>, MapCodec<EvergardenDensity>> EVERGARDEN_DENSITY =
            DENSITY_FUNCTIONS.register("evergarden", () -> EvergardenDensity.DATA_CODEC);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<OblivionChunkGenerator>> OBLIVION_GENERATOR =
            CHUNK_GENERATORS.register("oblivion", () -> OblivionChunkGenerator.CODEC);
    public static final DeferredHolder<MapCodec<? extends BiomeSource>, MapCodec<OblivionBiomeSource>> OBLIVION_BIOME_SOURCE =
            BIOME_SOURCES.register("oblivion", () -> OblivionBiomeSource.CODEC);

    private ModChunkGenerators() {
    }

    public static void register(IEventBus bus) {
        CHUNK_GENERATORS.register(bus);
        BIOME_SOURCES.register(bus);
        DENSITY_FUNCTIONS.register(bus);
    }
}
