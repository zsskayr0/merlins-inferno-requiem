package dev.zsskayr.merlins_inferno.worldgen.evergarden;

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

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome;

/**
 * The Evergarden's biomes come from the same core that shapes its terrain, so a river biome is always on a river and
 * an ocean always in the sea. One biome per column, top to bottom, except under a Webbed Nest, which is a cave biome. JSON: {@code {"type": "merlins_inferno:evergarden"}}.
 */
public final class EvergardenBiomeSource extends BiomeSource {
    public static final MapCodec<EvergardenBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryOps.<Biome, EvergardenBiomeSource>retrieveGetter(Registries.BIOME)
    ).apply(instance, EvergardenBiomeSource::new));

    /** A nest is a biome of its own from this strength inward (the core's nest field fades to 0 at the rim). */
    private static final double NEST_EDGE = 0.2;

    /** Holders by {@link EvergardenBiome#ordinal()}. */
    private final List<Holder<Biome>> holders;

    public EvergardenBiomeSource(HolderGetter<Biome> biomes) {
        List<Holder<Biome>> list = new ArrayList<>();
        for (EvergardenBiome b : EvergardenBiome.values()) {
            list.add(biomes.getOrThrow(key(b)));
        }
        this.holders = List.copyOf(list);
    }

    public static ResourceKey<Biome> key(EvergardenBiome biome) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(biome.namespace, biome.path));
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
        Column column = EvergardenTerrain.column(QuartPos.toBlock(x) + 2, QuartPos.toBlock(z) + 2);
        int blockY = QuartPos.toBlock(y);
        if (column.nest > NEST_EDGE && blockY >= Column.NEST_BOTTOM && blockY < Column.NEST_TOP) {
            return holders.get(EvergardenBiome.WEBBED_NEST.ordinal());
        }
        return holders.get(column.biome.ordinal());
    }
}
