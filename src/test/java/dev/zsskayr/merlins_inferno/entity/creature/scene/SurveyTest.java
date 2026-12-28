package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The land of a scene is that of the blocks: what is stood on, what is in the way, and what is over one's head. */
class SurveyTest {
    @BeforeAll static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    /** Grass whose top is at 64, and what is put on it. */
    private static final class Yard implements BlockGetter {
        final Map<BlockPos, BlockState> put = new HashMap<>();
        Yard put(int x, int y, int z, Block what) {
            put.put(new BlockPos(x, y, z), what.defaultBlockState());
            return this;
        }
        Yard box(int x0, int y0, int z0, int x1, int y1, int z1, Block what) {
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) put(x, y, z, what);
            return this;
        }
        @Override public BlockEntity getBlockEntity(BlockPos at) { return null; }
        @Override public BlockState getBlockState(BlockPos at) {
            BlockState is = put.get(at);
            return is != null ? is : (at.getY() < 64 ? Blocks.DIRT : Blocks.AIR).defaultBlockState();
        }
        @Override public FluidState getFluidState(BlockPos at) { return getBlockState(at).getFluidState(); }
        @Override public int getHeight() { return 384; }
        @Override public int getMinBuildHeight() { return -64; }
        Land land(Predicate<BlockPos> there) {
            Survey survey = new Survey(new Survey.Ground(this, there), .5, 64, .5, 3);
            int ticks = 1;
            while (!survey.tick()) ticks++;
            assertTrue(ticks < 120, "read in " + ticks + " ticks");
            return survey.land();
        }
        Land land() { return land(at -> true); }
    }
    private static void is(Land land, double x, double z, double height, double thing) {
        assertEquals(height, land.floor(x, z), .01, "height at " + x + " " + z);
        assertEquals(thing, land.thing(x, z), .01, "what stands at " + x + " " + z);
    }

    @Test void anOpenFieldIsFlat() { assertTrue(new Yard().put(3, 64, 3, Blocks.SHORT_GRASS).put(5, 64, 5, Blocks.POPPY).land().flat()); }

    @Test void whatIsStoodOnAndWhatIsNot() {
        Land land = new Yard().put(3, 64, 0, Blocks.STONE_SLAB).put(5, 64, 0, Blocks.STONE).put(7, 64, 0, Blocks.OAK_FENCE).put(9, 64, 0, Blocks.CHEST).box(11, 64, 0, 13, 66, 3, Blocks.STONE)
                .put(0, 63, 5, Blocks.WATER).put(0, 64, 8, Blocks.FIRE).put(0, 63, 11, Blocks.AIR).put(-4, 64, 0, Blocks.OAK_LOG).put(-4, 65, 0, Blocks.OAK_LOG).box(-4, 66, -2, -2, 67, 2, Blocks.OAK_LEAVES).land();
        is(land, 3.5, .5, .5, 0);
        is(land, 5.5, .5, 1, 0);
        is(land, 7.5, .5, 0, 1.5);
        assertTrue(land.thing(9.5, .5) > .5, "a chest is not stood on");
        is(land, 12.5, 1.5, 0, 3);
        assertTrue(land.room(5.5, .5) > .5 && land.room(11.2, 1.5) < .5, "one block is a step, three are a wall");
        assertTrue(land.thing(.5, 5.5) > 0 && land.thing(.5, 5.5) < .2, "water is not walked through, and hides nothing");
        assertTrue(land.thing(.5, 8.5) > 0);
        is(land, .5, 11.5, -1, 0);
        assertTrue(land.thing(-3.5, .5) >= 2, "a trunk");
        is(land, -1.5, .5, 0, 0); // leaves two blocks up are brushed aside
    }
    @Test void aRoomIsItsFloorAndNotItsRoof() {
        Yard yard = new Yard().box(-12, 69, -12, 12, 69, 12, Blocks.STONE);
        for (int y = 64; y < 69; y++) for (int i = -12; i <= 12; i++) yard.put(i, y, -12, Blocks.STONE).put(i, y, 12, Blocks.STONE).put(-12, y, i, Blocks.STONE).put(12, y, i, Blocks.STONE);
        yard.box(2, 66, 2, 4, 66, 4, Blocks.STONE); // too low to be under
        Land land = yard.land();
        is(land, 8.5, 8.5, 0, 0);
        assertTrue(land.thing(3.5, 3.5) > 2 && land.room(11.5, .5) < 1);
        assertNull(land.way(new double[]{0, 0}, new double[]{30, 30}, 1, List.of()), "nothing goes through a wall");
    }
    @Test void aHillWithAWayUpIsGround() {
        Yard yard = new Yard();
        for (int i = 0; i < 4; i++) yard.box(6 + i, 64, -39, 39, 64 + i, 39, Blocks.DIRT);
        is(yard.land(), 20.5, .5, 4, 0);
        is(new Yard().box(6, 64, -39, 39, 67, 39, Blocks.DIRT).land(), 20.5, .5, 0, 4);
    }
    @Test void aCliffIsSeenDownAndNobodyWalksOffIt() {
        Land land = new Yard().box(6, 56, -39, 39, 63, 39, Blocks.AIR).land();
        is(land, 10.5, .5, -8, 0);
        assertTrue(land.room(5.8, .5) < .5 && land.room(3, .5) > 1);
    }
    @Test void landThatIsNotLoadedIsClosed() {
        Land land = new Yard().land(at -> at.getX() < 16);
        assertTrue(land.thing(20, 0) > 0);
        is(land, 10, 0, 0, 0);
    }
    /** Two in a walled yard with a tree in it, as the blocks have it. */
    @Test void theyPlayInAYard() {
        Yard yard = new Yard().box(5, 64, 5, 5, 68, 5, Blocks.OAK_LOG);
        for (int i = -24; i <= 24; i++) yard.box(i, 64, -24, i, 66, -24, Blocks.STONE_BRICKS).box(i, 64, 24, i, 66, 24, Blocks.STONE_BRICKS).box(-24, 64, i, -24, 66, i, Blocks.STONE_BRICKS).box(24, 64, i, 24, 66, i, Blocks.STONE_BRICKS);
        Land land = yard.land();
        Figure a = new Figure(WyvernBreed.of(WyvernSpecies.SOLSTICE), false, 50), b = new Figure(WyvernBreed.of(WyvernSpecies.VERDANT), true, 50);
        double[] at = {-8, 0, 1};
        Take take = Scene.PLAY.take(new Scene.Cast(land, a, b, at, new double[]{8, -8, -1}, false, null, 3));
        assertNotNull(take);
        assertArrayEquals(new double[]{-8, 0}, new double[]{take.number(0, Take.X, 0), take.number(0, Take.Z, 0)}, .1);
        for (int i = 0; i < 2; i++) for (int f = 0; f < take.frames; f++) {
            double x = take.number(i, Take.X, f), z = take.number(i, Take.Z, f);
            assertTrue(Math.abs(x) < 23 && Math.abs(z) < 23 && Math.hypot(x - 5.5, z - 5.5) > .8, "through a wall at " + x + " " + z);
            if (f > 0) assertTrue(take.feet(i, f, .2, 1).distanceTo(take.feet(i, f - 1, .2, 1)) < 1, "a leap in frame " + f);
        }
    }
}
