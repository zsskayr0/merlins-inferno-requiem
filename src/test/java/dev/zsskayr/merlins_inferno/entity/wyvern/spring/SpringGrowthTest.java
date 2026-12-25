package dev.zsskayr.merlins_inferno.entity.wyvern.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SpringGrowthTest {
    private static final Map<TagKey<Block>, Set<Block>> TAGS = new HashMap<>();
    private static final BlockPos HERE = new BlockPos(0, 64, 0);

    @BeforeAll static void boot() throws IOException {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (TagKey<Block> tag : List.of(ModTags.Blocks.SPRING_SOIL, ModTags.Blocks.SPRING_STONE, ModTags.Blocks.SPRING_WEATHERS, ModTags.Blocks.SPRING_CLINGS, ModTags.Blocks.SPRING_WORKED, ModTags.Blocks.SPRING_FLOWERS,
                net.minecraft.tags.BlockTags.LEAVES, net.minecraft.tags.BlockTags.SNOW)) TAGS.put(tag, read(tag.location(), true));
    }
    /** A tag as the game would read it, out of every pack that adds to it; a block or a tag that does not exist fails here. */
    private static Set<Block> read(ResourceLocation id, boolean must) throws IOException {
        List<URL> packs = Collections.list(SpringGrowthTest.class.getClassLoader().getResources("data/" + id.getNamespace() + "/tags/block/" + id.getPath() + ".json"));
        assertFalse(must && packs.isEmpty(), "no tag " + id);
        Set<Block> all = new HashSet<>();
        for (URL pack : packs) try (var reader = new InputStreamReader(pack.openStream(), StandardCharsets.UTF_8)) {
            for (JsonElement one : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("values")) {
                boolean needed = !one.isJsonObject() || !one.getAsJsonObject().has("required") || one.getAsJsonObject().get("required").getAsBoolean();
                String name = one.isJsonObject() ? one.getAsJsonObject().get("id").getAsString() : one.getAsString();
                if (name.startsWith("#")) all.addAll(read(ResourceLocation.parse(name.substring(1)), needed));
                else {
                    ResourceLocation block = ResourceLocation.parse(name);
                    boolean known = BuiltInRegistries.BLOCK.containsKey(block);
                    assertTrue(known || !needed || block.getNamespace().equals("merlins_inferno"), name + " in " + id); // the mod's own are not registered without the game
                    if (known) all.add(BuiltInRegistries.BLOCK.get(block));
                }
            }
        }
        return all;
    }

    /** A land made up by a rule, and what has been done to it. */
    private static final class Land implements SpringGround {
        final Function<BlockPos, Block> made;
        final Map<BlockPos, BlockState> now = new HashMap<>(), was = new HashMap<>();
        final Map<BlockPos, BlockState> own = new HashMap<>();
        Predicate<BlockPos> ruin = at -> false, guarded = at -> false;
        int light = 15;
        boolean roofed;

        Land(Function<BlockPos, Block> made) { this.made = made; }
        void set(BlockPos at, Block block) { own.put(at.immutable(), block.defaultBlockState()); }
        BlockState before(BlockPos at) {
            BlockState state = own.get(at);
            return state != null ? state : made.apply(at).defaultBlockState();
        }
        @Override public BlockState at(BlockPos at) {
            BlockState state = now.get(at);
            return state != null ? state : before(at);
        }
        @Override public boolean there(BlockPos at) { return true; }
        @Override public boolean open(BlockPos at, BlockState state) { return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty(); }
        @Override public boolean is(BlockState state, TagKey<Block> tag) { return TAGS.get(tag).contains(state.getBlock()); }
        @Override public boolean sturdy(BlockPos at, BlockState state, Direction face) { return state.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, face); }
        @Override public boolean lives(BlockPos at, BlockState plant) {
            Block under = at(at.below()).getBlock();
            return !(plant.getBlock() instanceof BushBlock) || under == Blocks.GRASS_BLOCK || under == Blocks.MOSS_BLOCK || under == Blocks.DIRT || under == Blocks.COARSE_DIRT || under == Blocks.PODZOL;
        }
        @Override public boolean spared(BlockPos at) {
            if (ruin(at)) return false;
            for (Map.Entry<BlockPos, BlockState> one : own.entrySet()) if (is(one.getValue(), ModTags.Blocks.SPRING_WORKED) && one.getKey().distSqr(at) <= 25) return true;
            return false;
        }
        @Override public boolean ruin(BlockPos at) { return ruin.test(at); }
        @Override public int light(BlockPos at) { return light; }
        @Override public boolean sky(BlockPos at) { return !roofed; }
        @Override public List<Block> flowers() { return new ArrayList<>(TAGS.get(ModTags.Blocks.SPRING_FLOWERS)); }
        @Override public boolean put(List<Change> all) {
            for (Change one : all) if (guarded.test(one.at())) return false;
            for (Change one : all) {
                was.putIfAbsent(one.at().immutable(), before(one.at()));
                now.put(one.at().immutable(), one.to());
            }
            return true;
        }
        long count(Block block) { return now.values().stream().filter(s -> s.is(block)).count(); }
    }
    /** A held breath of 15 seconds. The most that changed in one tick. */
    private static int breathe(Land land, BlockPos from, long seed) {
        SpringGrowth growth = new SpringGrowth(land, from, SpringGrowth.WIDEST, seed);
        double reach = SpringGrowth.START;
        int most = 0;
        for (int i = 0; i < 300; i++) most = Math.max(most, growth.grow(reach = Math.min(SpringGrowth.CREEPS, reach + SpringGrowth.QUICK / 20), SpringGrowth.PACE));
        return most;
    }
    private static Land plain(Block top) { return new Land(at -> at.getY() >= 64 ? Blocks.AIR : at.getY() == 63 ? top : Blocks.STONE); }

    @Test void itTurnsTheGroundInPatchesWithoutADrawnRim() {
        for (Block top : new Block[]{Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.STONE, Blocks.DEEPSLATE}) {
            for (long seed = 1; seed <= 4; seed++) {
                Land land = plain(top);
                int most = breathe(land, HERE, seed);
                assertTrue(most <= SpringGrowth.PACE + 12, "at once " + most);
                Block turned = top == Blocks.DIRT || top == Blocks.COARSE_DIRT ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK;
                double[] rim = new double[24];
                int near = 0, nearAll = 0, far = 0, farAll = 0, plants = 0;
                for (int x = -46; x <= 46; x++) for (int z = -46; z <= 46; z++) {
                    double d = Math.hypot(x, z);
                    boolean is = land.at(new BlockPos(x, 63, z)).is(turned);
                    if (is) {
                        assertTrue(d <= SpringGrowth.WIDEST + .01, "as far as " + d);
                        int i = (int) ((Math.atan2(z, x) + Math.PI) / (2 * Math.PI) * 23.999);
                        rim[i] = Math.max(rim[i], d);
                    }
                    if (d < 9) { nearAll++; if (is) near++; if (!land.at(new BlockPos(x, 64, z)).isAir()) plants++; }
                    if (d > 31 && d < 42) { farAll++; if (is) far++; }
                }
                double least = 99, furthest = 0;
                for (double r : rim) { least = Math.min(least, r); furthest = Math.max(furthest, r); }
                String said = top + " " + seed + ": near " + near * 100 / nearAll + "%, far " + far * 100 / farAll + "%, plants near " + plants * 100 / nearAll + "%, rim " + (int) least + " to " + (int) furthest + ", " + land.now.size() + " blocks";
                System.out.println(said);
                assertTrue(near > nearAll * .85, said);
                assertTrue(far < farAll * .45 && far > farAll * .12, said);
                assertTrue(plants > nearAll * .35 && plants < nearAll * .85, said);
                assertTrue(furthest - least > 3 && furthest > 39, said);
            }
        }
    }

    @Test void nothingButSoilRockAndAirEverChanges() {
        Block[] spread = {Blocks.IRON_ORE, Blocks.DEEPSLATE_DIAMOND_ORE, Blocks.SAND, Blocks.SNOW_BLOCK, Blocks.NETHERRACK, Blocks.CLAY, Blocks.WATER, Blocks.OAK_LEAVES, Blocks.BEE_NEST, Blocks.SPAWNER, Blocks.STONE, Blocks.DIRT, Blocks.GRASS_BLOCK};
        Land land = new Land(at -> at.getY() >= 64 ? Blocks.AIR : spread[Math.floorMod(at.getX() * 7 + at.getZ() * 3 + at.getY(), spread.length)]);
        land.set(new BlockPos(3, 64, 2), Blocks.DANDELION);
        breathe(land, HERE, 5);
        assertTrue(land.now.size() > 250, "changed " + land.now.size());
        for (Map.Entry<BlockPos, BlockState> one : land.was.entrySet()) {
            BlockState was = one.getValue();
            assertTrue(was.isAir() || land.is(was, ModTags.Blocks.SPRING_SOIL) || land.is(was, ModTags.Blocks.SPRING_STONE), "changed " + was);
        }
        assertTrue(land.at(new BlockPos(3, 64, 2)).is(Blocks.DANDELION));
    }

    @Test void whatWasBuiltIsLeftWithFourMetresRoundIt() {
        Land land = plain(Blocks.DIRT);
        BlockPos chest = new BlockPos(9, 64, 0), farm = new BlockPos(-8, 63, 6);
        land.set(chest, Blocks.CHEST);
        land.set(farm, Blocks.FARMLAND);
        land.set(farm.above(), Blocks.WHEAT);
        breathe(land, HERE, 6);
        for (BlockPos at : land.now.keySet()) assertTrue(at.distSqr(chest) > 16 && at.distSqr(farm) > 16, "changed " + at);
        assertTrue(land.now.size() > 800);
    }

    @Test void aTempleGoesMossyAndKeepsItsShape() {
        Land land = plain(Blocks.DIRT);
        BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        for (int x = 3; x <= 12; x++) for (int z = -5; z <= 5; z++) for (int y = 63; y <= 68; y++) {
            boolean shell = x == 3 || x == 12 || z == -5 || z == 5 || y == 63;
            if (shell && !(x == 3 && z == 0 && y > 63 && y < 66)) land.set(new BlockPos(x, y, z), y == 63 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
        }
        BlockPos step = new BlockPos(6, 64, 0), chest = new BlockPos(9, 64, 3), planks = new BlockPos(9, 64, -3);
        land.own.put(step, stair);
        land.set(chest, Blocks.CHEST);
        land.set(planks, Blocks.OAK_PLANKS);
        land.ruin = at -> at.getX() >= -2 && at.getX() <= 17 && Math.abs(at.getZ()) <= 10;
        breathe(land, HERE, 7);
        assertTrue(land.count(Blocks.MOSSY_STONE_BRICKS) > 40 && land.count(Blocks.MOSSY_COBBLESTONE) > 15, "bricks " + land.count(Blocks.MOSSY_STONE_BRICKS));
        assertTrue(land.at(chest).is(Blocks.CHEST) && land.at(planks).is(Blocks.OAK_PLANKS));
        BlockState now = SpringGrowth.mossy(stair);
        assertTrue(now.is(Blocks.MOSSY_STONE_BRICK_STAIRS) && now.getValue(StairBlock.FACING) == Direction.WEST);
        assertEquals(null, SpringGrowth.mossy(Blocks.OAK_PLANKS.defaultBlockState()));
    }

    @Test void itNeverGetsIntoAClosedRoom() {
        Land land = plain(Blocks.STONE);
        for (int x = 5; x <= 11; x++) for (int y = 63; y <= 68; y++) for (int z = -3; z <= 3; z++)
            if (x == 5 || x == 11 || y == 63 || y == 68 || Math.abs(z) == 3) land.set(new BlockPos(x, y, z), Blocks.STONE);
        breathe(land, HERE, 8);
        int over = 0;
        for (BlockPos at : land.now.keySet()) {
            assertFalse(at.getX() > 5 && at.getX() < 11 && at.getY() > 63 && at.getY() < 68 && Math.abs(at.getZ()) < 3, "inside at " + at);
            if (at.getY() == 68 && at.getX() > 5 && at.getX() < 11 && Math.abs(at.getZ()) < 3) over++;
        }
        assertTrue(over > 4, "on its roof " + over); // it goes over the top, though
    }

    @Test void itClimbsACliffAndHangsFromIt() {
        Land land = new Land(at -> at.getX() >= 6 && at.getY() < 80 || at.getY() < 64 ? Blocks.STONE : Blocks.AIR);
        breathe(land, HERE, 9);
        long face = land.now.keySet().stream().filter(at -> at.getX() == 6 && at.getY() > 65).count();
        assertTrue(face > 200, "on the face " + face);
        assertTrue(land.now.keySet().stream().anyMatch(at -> at.getY() >= 79 && at.getX() > 7), "over the top");
        assertTrue(land.count(Blocks.VINE) > 25, "vines " + land.count(Blocks.VINE));
        assertEquals(0, land.count(Blocks.CAVE_VINES) + land.count(Blocks.HANGING_ROOTS));
        // each hangs from the one above it, or holds on to the rock
        for (Map.Entry<BlockPos, BlockState> one : land.now.entrySet()) {
            if (!one.getValue().is(Blocks.VINE)) continue;
            assertTrue(land.at(one.getKey().east()).isSolid() || land.at(one.getKey().above()).is(Blocks.VINE), "loose vine at " + one.getKey());
        }
    }

    @Test void aCaveGetsRootsLichenAndCaveVines() {
        Land land = new Land(at -> Math.abs(at.getX()) < 14 && Math.abs(at.getZ()) < 9 && at.getY() >= 64 && at.getY() < 71 ? Blocks.AIR : Blocks.STONE);
        land.light = 0;
        land.roofed = true;
        breathe(land, HERE, 10);
        long roots = land.count(Blocks.HANGING_ROOTS), heads = land.count(Blocks.CAVE_VINES), lichen = land.count(Blocks.GLOW_LICHEN);
        assertTrue(roots > 8 && heads > 5 && lichen > 10, "roots " + roots + ", cave vines " + heads + ", lichen " + lichen);
        for (Map.Entry<BlockPos, BlockState> one : land.now.entrySet()) {
            BlockPos at = one.getKey();
            if (one.getValue().is(Blocks.CAVE_VINES)) for (int i = 1; i <= 2; i++) assertTrue(land.before(at.below(i)).isAir(), "in the way at " + at);
            if (one.getValue().is(Blocks.CAVE_VINES_PLANT)) assertTrue(land.at(at.below()).is(Blocks.CAVE_VINES) || land.at(at.below()).is(Blocks.CAVE_VINES_PLANT));
        }
    }

    @Test void tallPlantsAreWhole() {
        Land land = plain(Blocks.DIRT);
        breathe(land, HERE, 11);
        int tall = 0;
        for (Map.Entry<BlockPos, BlockState> one : land.now.entrySet()) {
            if (!(one.getValue().getBlock() instanceof DoublePlantBlock)) continue;
            boolean lower = one.getValue().getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER;
            assertTrue(land.at(lower ? one.getKey().above() : one.getKey().below()).is(one.getValue().getBlock()), "half a plant at " + one.getKey());
            tall++;
        }
        assertTrue(tall > 40, "tall " + tall);
    }

    @Test void aGuardedPlaceStaysAsItIs() {
        Land land = plain(Blocks.DIRT);
        land.guarded = at -> at.getX() > 4;
        breathe(land, HERE, 12);
        assertTrue(land.now.size() > 500 && land.now.keySet().stream().noneMatch(at -> at.getX() > 4));
    }

    @Test void whereNothingMayChangeItStillGoesOut() {
        Land land = plain(Blocks.DIRT);
        land.guarded = at -> true;
        SpringGrowth growth = new SpringGrowth(land, HERE, SpringGrowth.WIDEST, 13);
        double reach = SpringGrowth.START;
        growth.grow(reach, SpringGrowth.PACE);
        assertTrue(growth.reached(HERE.east(2)) && !growth.reached(HERE.east(12)), "at once");
        for (int i = 0; i < 300; i++) growth.grow(reach = Math.min(SpringGrowth.CREEPS, reach + SpringGrowth.QUICK / 20), SpringGrowth.PACE);
        assertTrue(land.now.isEmpty());
        assertTrue(growth.reached(HERE.east(12)) && !growth.reached(HERE.east(46)) && !growth.reached(HERE.below(3)), "in the end");
    }
}
