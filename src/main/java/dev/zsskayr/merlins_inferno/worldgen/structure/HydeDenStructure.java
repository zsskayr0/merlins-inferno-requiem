package dev.zsskayr.merlins_inferno.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenSites;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenTemplate;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * A wild Hyde's den, pasted from one of the templates listed in the structure JSON: rock shelters, cliffside ledges,
 * caverns and exposed bowls, each in one or more sizes. The template is rolled by weight; when the ground cannot take it,
 * the others are tried in weighted order. The site is read from base heights only and the mouth turned downhill (see
 * {@link HydeDenSites}); the JSON's terrain adaptation beds the den into the ground.
 */
public final class HydeDenStructure extends Structure {
    public static final MapCodec<HydeDenStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            HydeDenTemplate.CODEC.listOf().fieldOf("templates").forGetter(s -> s.templates),
            Codec.INT.optionalFieldOf("min_y", 132).forGetter(s -> s.minY),
            Codec.INT.optionalFieldOf("max_y", 290).forGetter(s -> s.maxY)
    ).apply(i, HydeDenStructure::new));

    private final List<HydeDenTemplate> templates;
    private final int minY, maxY;

    public HydeDenStructure(StructureSettings settings, List<HydeDenTemplate> templates, int minY, int maxY) {
        super(settings);
        this.templates = List.copyOf(templates);
        this.minY = minY;
        this.maxY = maxY;
    }

    public List<HydeDenTemplate> templates() { return templates; }
    public int minY() { return minY; }
    public int maxY() { return maxY; }

    /**
     * Every template, drawn by weight without putting back: the first is the roll, the rest are what is tried when the
     * ground refuses it. A cliffside rolled on flat ground falls back to something that sits there, so the real mix
     * follows the topography.
     */
    public List<HydeDenTemplate> order(RandomSource random) {
        List<HydeDenTemplate> left = new ArrayList<>(templates.stream().filter(t -> t.weight() > 0).toList());
        List<HydeDenTemplate> order = new ArrayList<>(left.size());
        while (!left.isEmpty()) {
            int total = 0;
            for (var t : left) total += t.weight();
            int pick = random.nextInt(total);
            for (int i = 0; i < left.size(); i++) {
                pick -= left.get(i).weight();
                if (pick < 0) { order.add(left.remove(i)); break; }
            }
        }
        return order;
    }

    /** A template by short name ({@code cavern_large}), or a random one of a category ({@code cliffside}) or a size ({@code small}). */
    public Optional<HydeDenTemplate> find(String query, RandomSource random) {
        var named = templates.stream().filter(t -> t.name().equals(query)).findFirst();
        if (named.isPresent()) return named;
        var of = templates.stream().filter(t -> t.category().id().equals(query) || t.kind().id().equals(query)).toList();
        return of.isEmpty() ? Optional.empty() : Optional.of(of.get(random.nextInt(of.size())));
    }

    /** Every name {@link #find} understands. */
    public List<String> queries() {
        var out = new java.util.TreeSet<String>();
        for (var t : templates) { out.add(t.name()); out.add(t.category().id()); out.add(t.kind().id()); }
        return List.copyOf(out);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        var gen = context.chunkGenerator();
        var heights = context.heightAccessor();
        var randomState = context.randomState();
        HydeDenSites.Terrain terrain = new HydeDenSites.Terrain() {
            private final Map<Long, NoiseColumn> columns = new HashMap<>();
            private final Map<Long, Integer> tops = new HashMap<>();
            @Override public int height(int x, int z) {
                return tops.computeIfAbsent(ChunkPos.asLong(x, z), k -> gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, randomState));
            }
            private NoiseColumn column(int x, int z) {
                return columns.computeIfAbsent(ChunkPos.asLong(x, z), k -> gen.getBaseColumn(x, z, heights, randomState));
            }
            @Override public boolean solid(int x, int y, int z) {
                var s = column(x, z).getBlock(y);
                return !s.isAir() && s.getFluidState().isEmpty();
            }
            @Override public boolean fluid(int x, int y, int z) { return !column(x, z).getBlock(y).getFluidState().isEmpty(); }
        };
        ChunkPos chunk = context.chunkPos();
        RandomSource random = context.random();
        int turn = random.nextInt(4);
        for (HydeDenTemplate t : order(random)) {
            var site = HydeDenSites.fit(t, terrain, chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), gen.getSeaLevel(), minY, maxY, turn);
            if (site == null) continue;
            long seed = random.nextLong();
            var manager = context.structureTemplateManager();
            return Optional.of(new GenerationStub(site.rest(), builder -> builder.addPiece(new HydeDenPiece(manager, site, seed))));
        }
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() { return ModStructureTypes.HYDE_DEN.get(); }
}
