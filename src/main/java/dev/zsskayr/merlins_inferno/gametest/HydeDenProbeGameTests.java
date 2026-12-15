package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeDenSites;
import dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenStructure;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Runs the real Oblivion noise off-thread and does what the den structure does on every candidate chunk of its
 * structure set: biome check, then the template fit. Reports the category and size mix, how often each template is refused and
 * the cost of a fit, to {@code <gametest dir>/hyde_den_probe/report.txt}, and the first den of each category with its
 * terrain to {@code gallery/} (the test server has no Oblivion level to look at). Every template must load.
 */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class HydeDenProbeGameTests {
    private static final int GRID = 11, SPACING = 11, SEPARATION = 6;

    private record Report(String text, int habitat, int built, int kindsBuilt) {}

    @GameTest(template = "bench_empty", timeoutTicks = 24000)
    public static void oblivionDensFollowTheTerrain(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        net.minecraft.world.level.dimension.LevelStem stem;
        try (var reader = level.getServer().getResourceManager()
                .openAsReader(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "dimension/oblivion.json"))) {
            stem = net.minecraft.world.level.dimension.LevelStem.CODEC
                    .parse(net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, access),
                            com.google.gson.JsonParser.parseReader(reader))
                    .getOrThrow(IllegalStateException::new);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
        var gen = (NoiseBasedChunkGenerator) stem.generator();
        var structure = (HydeDenStructure) access.registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_den"));
        helper.assertTrue(structure != null, "hyde_den structure is registered");
        for (var t : structure.templates()) {
            var template = level.getStructureManager().get(ResourceLocation.parse(t.id()));
            helper.assertTrue(template.isPresent(), "template " + t.id() + " is missing");
            var size = template.get().getSize();
            helper.assertTrue(size.getX() == t.size().getX() && size.getY() == t.size().getY() && size.getZ() == t.size().getZ(),
                    t.id() + " is " + size + " but the structure JSON says " + t.size());
        }
        TagKey<Biome> allowed = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "has_structure/hyde_den"));
        long seed = 4242L;
        RandomState randomState = RandomState.create(gen.generatorSettings().value(), access.lookupOrThrow(Registries.NOISE), seed);
        LevelHeightAccessor heights = LevelHeightAccessor.create(-64, 384);
        Path out = level.getServer().getServerDirectory().resolve("hyde_den_probe");

        AtomicReference<Report> done = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread worker = new Thread(() -> {
            try {
                Files.createDirectories(out);
                int candidates = 0, habitat = 0, built = 0;
                long nanos = 0, worst = 0;
                Map<String, Integer> biomeCount = new TreeMap<>();
                Map<String, int[]> perTemplate = new TreeMap<>();
                Map<String, Integer> perCategory = new TreeMap<>(), perSize = new TreeMap<>();
                Map<String, HydeDenSites.Site> firstOf = new TreeMap<>();
                for (var t : structure.templates()) perTemplate.put(t.id(), new int[2]);
                RandomSource spread = RandomSource.create(seed);
                for (int gx = -GRID / 2; gx <= GRID / 2; gx++) {
                    for (int gz = -GRID / 2; gz <= GRID / 2; gz++) {
                        ChunkPos chunk = new ChunkPos(gx * SPACING + spread.nextInt(SPACING - SEPARATION),
                                gz * SPACING + spread.nextInt(SPACING - SEPARATION));
                        candidates++;
                        int mx = chunk.getMiddleBlockX(), mz = chunk.getMiddleBlockZ();
                        int top = gen.getBaseHeight(mx, mz, Heightmap.Types.WORLD_SURFACE_WG, heights, randomState);
                        var biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(mx), QuartPos.fromBlock(top),
                                QuartPos.fromBlock(mz), randomState.sampler());
                        if (!biome.is(allowed)) continue;
                        habitat++;
                        biomeCount.merge(biome.unwrapKey().map(k -> k.location().getPath()).orElse("?"), 1, Integer::sum);
                        long t0 = System.nanoTime();
                        var terrain = terrain(gen, heights, randomState);
                        RandomSource roll = RandomSource.create(chunk.toLong() ^ seed);
                        int turn = roll.nextInt(4);
                        HydeDenSites.Site site = null;
                        for (var t : structure.order(roll)) {
                            site = HydeDenSites.fit(t, terrain, mx, mz, gen.getSeaLevel(), structure.minY(), structure.maxY(), turn);
                            if (site != null) break;
                            perTemplate.get(t.id())[1]++;
                        }
                        long spent = System.nanoTime() - t0;
                        nanos += spent;
                        worst = Math.max(worst, spent);
                        if (site == null) continue;
                        built++;
                        perTemplate.get(site.template().id())[0]++;
                        perCategory.merge(site.category().id(), 1, Integer::sum);
                        firstOf.putIfAbsent(site.category().id(), site);
                        perSize.merge(site.kind().id(), 1, Integer::sum);
                    }
                }
                StringBuilder text = new StringBuilder("Hyde den probe, Oblivion seed " + seed + "\n");
                text.append(String.format("candidates %d, in habitat %d, placed %d%n", candidates, habitat, built));
                text.append("habitat biomes ").append(biomeCount).append('\n');
                for (var e : perCategory.entrySet())
                    text.append(String.format("  %-13s %3d (%.0f%%)%n", e.getKey(), e.getValue(), 100.0 * e.getValue() / Math.max(1, built)));
                for (var e : perSize.entrySet())
                    text.append(String.format("  %-13s %3d (%.0f%%)%n", e.getKey(), e.getValue(), 100.0 * e.getValue() / Math.max(1, built)));
                for (var e : perTemplate.entrySet())
                    text.append(String.format("  %-40s placed %3d  refused %3d%n", e.getKey(), e.getValue()[0], e.getValue()[1]));
                text.append(String.format("fit: mean %.2f ms, worst %.2f ms per candidate chunk (cold noise caches)%n",
                        habitat == 0 ? 0 : nanos / 1e6 / habitat, worst / 1e6));
                Files.writeString(out.resolve("report.txt"), text);
                gallery(out.resolve("gallery"), firstOf, terrain(gen, heights, randomState), gen, randomState);
                System.out.println(text);
                done.set(new Report(text.toString(), habitat, built, perCategory.size()));
            } catch (Throwable t) {
                t.printStackTrace();
                failure.set(t);
            }
        }, "hyde-den-probe");
        worker.setDaemon(true);
        worker.start();

        helper.succeedWhen(() -> {
            if (done.get() == null && failure.get() == null) {
                try { Thread.sleep(25); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
            }
            helper.assertTrue(failure.get() == null, "Probe failed: " + failure.get());
            Report report = done.get();
            helper.assertTrue(report != null, "Still probing Oblivion");
            helper.assertTrue(report.habitat() > 0, "No candidate chunk in Hyde habitat\n" + report.text());
            helper.assertTrue(report.built() > 0, "No den placed\n" + report.text());
            helper.assertTrue(report.kindsBuilt() >= 2, "Only one category of den ever fits\n" + report.text());
        });
    }

    /**
     * The first den of every category, with the terrain columns around it (height, lava at the top, biome), so it can be
     * pasted and looked at on the real relief outside the game: {@code gallery/<category>.txt}.
     */
    private static void gallery(Path dir, Map<String, HydeDenSites.Site> sites, HydeDenSites.Terrain terrain,
                                NoiseBasedChunkGenerator gen, RandomState state) throws java.io.IOException {
        Files.createDirectories(dir);
        for (var e : sites.entrySet()) {
            var site = e.getValue();
            var t = site.template();
            int reach = t.reach() + 18;
            int cx = site.corner().getX() + t.pivot().getX(), cz = site.corner().getZ() + t.pivot().getZ();
            StringBuilder text = new StringBuilder("# template=" + t.name() + " category=" + t.category().id()
                    + " rotation=" + site.rotation().name() + " facing=" + site.facing().getName()
                    + " corner=" + site.corner().getX() + "," + site.corner().getY() + "," + site.corner().getZ()
                    + " pivot=" + t.pivot().getX() + "," + t.pivot().getZ() + "\n");
            for (int x = cx - reach; x <= cx + reach; x++) for (int z = cz - reach; z <= cz + reach; z++) {
                int h = terrain.height(x, z);
                var biome = gen.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(h), QuartPos.fromBlock(z), state.sampler());
                text.append(x).append(' ').append(z).append(' ').append(h).append(' ').append(terrain.fluid(x, h - 1, z) ? 1 : 0).append(' ')
                        .append(biome.unwrapKey().map(k -> k.location().getPath()).orElse("?")).append('\n');
            }
            Files.writeString(dir.resolve(e.getKey() + ".txt"), text);
        }
    }

    /** The same sampler the structure uses: base heights and noise columns, cached per column. */
    private static HydeDenSites.Terrain terrain(NoiseBasedChunkGenerator gen, LevelHeightAccessor heights, RandomState state) {
        return new HydeDenSites.Terrain() {
            private final Map<Long, NoiseColumn> columns = new HashMap<>();
            private final Map<Long, Integer> tops = new HashMap<>();
            @Override public int height(int x, int z) {
                return tops.computeIfAbsent(ChunkPos.asLong(x, z), k -> gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, heights, state));
            }
            private NoiseColumn column(int x, int z) { return columns.computeIfAbsent(ChunkPos.asLong(x, z), k -> gen.getBaseColumn(x, z, heights, state)); }
            @Override public boolean solid(int x, int y, int z) { var s = column(x, z).getBlock(y); return !s.isAir() && s.getFluidState().isEmpty(); }
            @Override public boolean fluid(int x, int y, int z) { return !column(x, z).getBlock(y).getFluidState().isEmpty(); }
        };
    }
}
