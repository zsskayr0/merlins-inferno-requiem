package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenTerrain;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenBiome;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSites;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/**
 * Where the wild nests start. As the game's own random spread, one to a square, but the place in the square is the one
 * {@link NestSites} found for it, so that it fits the land; {@code /locate} works as with any other. In the structure set:
 * {@code homes} says in which biomes each kind nests, {@code sizes} how common the three sizes are.
 */
public class WildNestPlacement extends RandomSpreadStructurePlacement {
    public static final ResourceKey<StructureSet> SET = ResourceKey.create(Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wild_nests"));

    private static final Codec<Kind> KIND = named(Kind.values(), k -> k.name().toLowerCase(Locale.ROOT));
    private static final Codec<EvergardenBiome> BIOME = named(EvergardenBiome.values(), b -> b.namespace + ":" + b.path);
    public static final MapCodec<WildNestPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("salt").forGetter(p -> p.rules.salt()),
            Codec.intRange(24, 4096).fieldOf("spacing").forGetter(p -> p.rules.spacing()),
            Codec.intRange(0, 4096).fieldOf("separation").forGetter(p -> p.rules.apart()),
            Codec.intRange(0, 1000).listOf(1, 3).fieldOf("sizes").forGetter(p -> p.rules.sizes()),
            Codec.unboundedMap(KIND, BIOME.listOf()).fieldOf("homes").forGetter(p -> p.homes)).apply(i, WildNestPlacement::new));

    private final NestSites.Rules rules;
    private final Map<Kind, List<EvergardenBiome>> homes;
    private volatile NestSites sites;

    public WildNestPlacement(int salt, int spacing, int separation, List<Integer> sizes, Map<Kind, List<EvergardenBiome>> homes) {
        super(spacing, Math.min(separation, spacing - 1), RandomSpreadType.LINEAR, salt);
        this.homes = homes;
        Map<Kind, Set<EvergardenBiome>> lands = new EnumMap<>(Kind.class);
        homes.forEach((kind, biomes) -> { Set<EvergardenBiome> set = EnumSet.noneOf(EvergardenBiome.class); set.addAll(biomes); lands.put(kind, set); });
        this.rules = new NestSites.Rules(spacing, Math.min(separation, spacing - 1), salt, sizes, lands);
    }

    static <E extends Enum<E>> Codec<E> named(E[] all, java.util.function.Function<E, String> name) {
        return Codec.STRING.comapFlatMap(s -> Arrays.stream(all).filter(e -> name.apply(e).equals(s)).findFirst().map(DataResult::success)
                .orElseGet(() -> DataResult.error(() -> "There is no " + s)), name);
    }

    /** The one the running game has, or null where a data pack took it away. */
    public static WildNestPlacement of(RegistryAccess registries) {
        Registry<StructureSet> sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        StructureSet set = sets.get(SET);
        return set != null && set.placement() instanceof WildNestPlacement own ? own : null;
    }

    public NestSites sites(long seed) {
        NestSites known = sites;
        if (known == null || known.world().seed() != seed) {
            EvergardenWorld world = EvergardenTerrain.world();
            sites = known = new NestSites(world.seed() == seed ? world : new EvergardenWorld(seed), rules);
        }
        return known;
    }
    /** The nest that starts in that chunk, or null. */
    public NestSite starts(long seed, ChunkPos chunk) {
        NestSite site = sites(seed).in(chunk.x, chunk.z).orElse(null);
        return site != null && site.x() >> 4 == chunk.x && site.z() >> 4 == chunk.z ? site : null;
    }

    @Override public ChunkPos getPotentialStructureChunk(long seed, int chunkX, int chunkZ) {
        return sites(seed).in(chunkX, chunkZ).map(site -> new ChunkPos(site.x() >> 4, site.z() >> 4))
                .orElseGet(() -> new ChunkPos(Math.floorDiv(chunkX, spacing()) * spacing(), Math.floorDiv(chunkZ, spacing()) * spacing())); // nothing starts there
    }
    @Override public StructurePlacementType<?> type() { return WildNestContent.PLACEMENT.get(); }
}
