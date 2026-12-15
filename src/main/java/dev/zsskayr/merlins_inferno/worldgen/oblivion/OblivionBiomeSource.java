package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionBiome;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;

/**
 * The Oblivion's biomes, from the core that shapes its land: one per column on the surface, and the caves' own map from
 * {@link dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionStrata#UNDERGROUND} blocks under it. JSON:
 * {@code {"type": "merlins_inferno:oblivion"}}.
 */
public final class OblivionBiomeSource extends BiomeSource {
    public static final MapCodec<OblivionBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryOps.<Biome, OblivionBiomeSource>retrieveGetter(Registries.BIOME)
    ).apply(instance, OblivionBiomeSource::new));

    /** Holders by {@link OblivionBiome#ordinal()}. */
    private final List<Holder<Biome>> holders;

    public OblivionBiomeSource(HolderGetter<Biome> biomes) {
        List<Holder<Biome>> list = new ArrayList<>();
        for (OblivionBiome biome : OblivionBiome.values()) {
            list.add(biomes.getOrThrow(key(biome)));
        }
        this.holders = List.copyOf(list);
    }

    public static ResourceKey<Biome> key(OblivionBiome biome) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.parse(biome.id));
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return holders.stream();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        int blockX = QuartPos.toBlock(x) + 2, blockY = QuartPos.toBlock(y) + 2, blockZ = QuartPos.toBlock(z) + 2;
        OblivionColumn column = OblivionTerrain.column(blockX, blockZ);
        return holders.get(OblivionTerrain.core().strata().biome(blockX, blockY, blockZ, column).ordinal());
    }
}
