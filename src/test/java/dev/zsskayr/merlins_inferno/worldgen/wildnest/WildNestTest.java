package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Column;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.EvergardenWorld;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Bed;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestFit;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSites;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Tree;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The wild nests, built in land that is no more than its heights: whether they stand whole, and whoever is put there has room. */
class WildNestTest {
    private static final Path DATA = Path.of("src/main/resources/data/merlins_inferno");
    private static final long SEED = 1;
    private static final Map<String, Tree> TREES = new ConcurrentHashMap<>();
    private static WildNestPlacement placement;

    @BeforeAll static void boot() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ((MappedRegistry<Block>) BuiltInRegistries.BLOCK).unfreeze();
        for (DeferredBlock<?> leaves : List.of(ModBlocks.AMBER_LEAVES, ModBlocks.SCARLET_LEAVES, ModBlocks.RUSSET_LEAVES, ModBlocks.ROWANWOOD_LEAVES)) stand(leaves, new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)));
        stand(ModBlocks.ROWANWOOD_WOOD, new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_WOOD)));
        for (DeferredBlock<?> plant : List.of(ModBlocks.WILD_GRASS, ModBlocks.WILD_FERN)) stand(plant, new TallGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS)));
        placement = WildNestPlacement.CODEC.codec().parse(JsonOps.INSTANCE, json("worldgen/structure_set/wild_nests.json").get("placement")).getOrThrow();
    }
    /** One like it in the mod's place, which is not loaded here. */
    private static void stand(DeferredBlock<?> of, Block block) {
        if (!BuiltInRegistries.BLOCK.containsKey(of.getId())) Registry.register(BuiltInRegistries.BLOCK, of.getId(), block);
    }
    private static JsonObject json(String file) throws Exception { return JsonParser.parseString(Files.readString(DATA.resolve(file))).getAsJsonObject(); }
    private static Tree tree(String name) {
        return TREES.computeIfAbsent(name, n -> {
            try { return GrownNests.tree(NbtIo.readCompressed(DATA.resolve(GrownNests.file(n)), NbtAccounter.unlimitedHeap())); } catch (Exception e) { throw new IllegalStateException(e); }
        });
    }

    @Test void everyStuffIsABlock() {
        for (Stuff b : Stuff.values()) {
            BlockState state = NestBlocks.of(b, 70);
            assertEquals(b == Stuff.AIR, state.isAir(), b.name());
            if (b.name().matches(".*_[XYZ]")) assertEquals(b.name().substring(b.name().length() - 1), state.getValue(RotatedPillarBlock.AXIS).name(), b.name());
            if (b.name().startsWith("LEAF")) assertTrue(state.getValue(LeavesBlock.PERSISTENT), b.name());
        }
        assertTrue(NestBlocks.of(Stuff.STONE, -1).is(Blocks.DEEPSLATE));
    }

    /** The structures would never start in a biome their own file leaves out, and the search would be for nothing. */
    @Test void theFilesAgree() throws Exception {
        JsonObject set = json("worldgen/structure_set/wild_nests.json"), homes = set.getAsJsonObject("placement").getAsJsonObject("homes");
        List<String> structures = new ArrayList<>();
        for (JsonElement e : set.getAsJsonArray("structures")) structures.add(e.getAsJsonObject().get("structure").getAsString());
        for (Kind kind : Kind.values()) {
            String name = kind.name().toLowerCase(Locale.ROOT);
            List<String> all = new ArrayList<>();
            for (String size : WildNests.SIZES) {
                String id = "wild_nest_" + name + "_" + size;
                JsonObject structure = json("worldgen/structure/" + id + ".json");
                assertEquals(name, structure.get("kind").getAsString());
                assertEquals(size, structure.get("size").getAsString());
                assertEquals(new TreeSet<>(names(homes.getAsJsonArray(name))), new TreeSet<>(names(structure.getAsJsonArray("biomes"))));
                all.add("merlins_inferno:" + id);
            }
            assertTrue(structures.containsAll(all));
            assertEquals(all, names(json("tags/worldgen/structure/wild_nest_" + name + ".json").getAsJsonArray("values")));
        }
        assertEquals(Kind.values().length * WildNests.SIZES.size(), structures.size());
    }
    private static List<String> names(JsonArray list) { List<String> names = new ArrayList<>(); list.forEach(e -> names.add(e.getAsString())); return names; }

    /** What starts in a square is asked of any chunk of it, and only one chunk says yes. */
    @Test void oneChunkOfASquareStartsIt() {
        int found = 0;
        for (int i = -3; i < 3; i++) for (int k = -3; k < 3; k++) {
            ChunkPos at = placement.getPotentialStructureChunk(SEED, i * 80 + 7, k * 80 + 70);
            assertEquals(at, placement.getPotentialStructureChunk(SEED, i * 80 + 79, k * 80));
            assertEquals(i, Math.floorDiv(at.x, 80));
            assertEquals(k, Math.floorDiv(at.z, 80));
            NestSite site = placement.starts(SEED, at);
            if (site == null) continue;
            found++;
            assertTrue(site.reach() <= 132, "reaches further than the game looks for it");
            assertNull(placement.starts(SEED, new ChunkPos(at.x + 1, at.z)));
            assertTrue(site.holds(site.x() + 10, site.z(), 12) && !site.holds(site.x() + site.reach(), site.z(), 0));
        }
        assertTrue(found > 12, "only " + found);
    }

    @Test void theyStandWholeAndHaveRoom() {
        NestSites sites = placement.sites(SEED);
        Map<Kind, NestSite> first = new EnumMap<>(Kind.class);
        int size = Integer.getInteger("nest.size", 0);
        for (int ring = 0; ring < 12 && first.size() < 4; ring++) for (int i = -ring; i <= ring; i++) for (int k = -ring; k <= ring; k++)
            if (Math.max(Math.abs(i), Math.abs(k)) == ring) sites.in(i * 80, k * 80).filter(s -> s.size() == size).ifPresent(s -> first.putIfAbsent(s.kind(), s));
        assertEquals(4, first.size());
        List<String> wrong = first.values().parallelStream().flatMap(s -> build(sites.world(), s).stream()).toList();
        assertEquals(List.of(), wrong);
    }

    private static List<String> build(EvergardenWorld world, NestSite site) {
        List<String> wrong = new ArrayList<>();
        Land land = new Land(world, site);
        NestFit nest = new NestFit(site, WildNests.grow(site.kind(), site.size(), site.seed(), WildNestTest::tree), land::top);
        WorldGenLevel level = land.level();
        long began = System.nanoTime();
        int reach = site.reach(), chunks = 0;
        long most = 0;
        for (int x = site.x() - reach >> 4; x <= site.x() + reach >> 4; x++) for (int z = site.z() - reach >> 4; z <= site.z() + reach >> 4; z++, chunks++) {
            long one = System.nanoTime();
            nest.build(new WildNestPiece.Land(level), Math.max(x << 4, site.x() - reach), Math.max(z << 4, site.z() - reach), Math.min((x << 4) + 15, site.x() + reach), Math.min((z << 4) + 15, site.z() + reach));
            most = Math.max(most, System.nanoTime() - one);
        }
        String who = site.kind() + " " + site.size() + " ";
        System.out.printf(Locale.ROOT, "%sat %d %d %d: %d chunks in %d ms, the longest %d ms%n", who, site.x(), site.y(), site.z(), chunks, (System.nanoTime() - began) / 1000000, most / 1000000);
        for (Bed bed : nest.land.beds) for (int side : new int[]{1, -1}) {
            BlockPos at = NestDwellers.place(nest, bed, side);
            int full = 0;
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 3, 1))) if (level.getBlockState(p).blocksMotion()) full++;
            if (full > 6 || !level.getBlockState(at.below()).blocksMotion() && !level.getBlockState(at.below(2)).blocksMotion()) wrong.add(who + "no room at " + at + " in a bed " + bed.wide + " wide: " + full);
        }
        int eggs = 0;
        for (double[] egg : nest.land.eggs) {
            double[] p = nest.world(egg[0], egg[1], egg[2]);
            BlockPos at = BlockPos.containing(p[0], p[1], p[2]);
            if (!level.getBlockState(at).canBeReplaced() || !level.getBlockState(at.below()).blocksMotion()) wrong.add(who + "an egg in " + level.getBlockState(at) + " on " + level.getBlockState(at.below()));
            else eggs++;
        }
        int lit = 0, vines = 0;
        for (Map.Entry<Long, BlockState> e : land.set.entrySet()) {
            BlockPos at = BlockPos.of(e.getKey());
            if (e.getValue().is(Blocks.CAVE_VINES) && level.getBlockState(at.below()).is(Blocks.CAVE_VINES_PLANT)) vines++;
            if (e.getValue().is(Blocks.LAVA) || e.getValue().is(Blocks.FIRE))
                for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, e.getValue().is(Blocks.FIRE) ? 4 : 2, 1))) if (level.getBlockState(p).ignitedByLava()) lit++;
        }
        int top = land.set.entrySet().stream().filter(e -> !e.getValue().isAir()).mapToInt(e -> BlockPos.getY(e.getKey())).max().orElseThrow();
        if (top >= 320) wrong.add(who + "reaches up to " + top);
        if (vines > 0) wrong.add(who + vines + " vines the wrong way up");
        System.out.printf(Locale.ROOT, "%s%d beds, %d eggs, %d glades, %d blocks near fire that burn, up to %d%n", who, nest.land.beds.size(), eggs, nest.land.glades.size(), lit, top);
        return wrong;
    }

    /** Plain ground up to the height the Evergarden has there, the sea over it, and what was set since. */
    private static final class Land implements InvocationHandler {
        final Map<Long, BlockState> set = new ConcurrentHashMap<>();
        private final int[] tops;
        private final int fromX, fromZ, wide;

        Land(EvergardenWorld world, NestSite site) {
            wide = site.reach() * 2 + 81;
            fromX = site.x() - wide / 2;
            fromZ = site.z() - wide / 2;
            tops = new int[wide * wide];
            Column column = new Column();
            for (int i = 0; i < tops.length; i++) { world.sample(fromX + i % wide, fromZ + i / wide, column); tops[i] = column.top; }
        }
        int top(int x, int z) { return tops[(z - fromZ) * wide + x - fromX]; }
        WorldGenLevel level() { return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[]{WorldGenLevel.class}, this); }

        @Override public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "getMinBuildHeight": return -64;
                case "getHeight": if (args != null) { int top = top((int) args[1], (int) args[2]); return 1 + (args[0] == Heightmap.Types.OCEAN_FLOOR_WG ? top : Math.max(top, 62)); } break;
                case "isEmptyBlock": return state((BlockPos) args[0]).isAir();
                case "getBlockState": return state((BlockPos) args[0]);
                case "getFluidState": return state((BlockPos) args[0]).getFluidState();
                case "setBlock": set.put(((BlockPos) args[0]).asLong(), (BlockState) args[1]); return true;
                default:
            }
            throw new UnsupportedOperationException(method + " " + Arrays.toString(args));
        }
        private BlockState state(BlockPos pos) {
            BlockState there = set.get(pos.asLong());
            if (there != null) return there;
            int top = top(pos.getX(), pos.getZ()), y = pos.getY();
            return (y > top ? y > 62 ? Blocks.AIR : Blocks.WATER : y < top - 3 ? Blocks.STONE : y < top ? Blocks.DIRT : top < 62 ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState();
        }
    }
}
