package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The lava of a scene is that of the blocks: how deep it is, what stands in it, and what hangs over it. */
class PoolTest {
    @BeforeAll static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BuiltInRegistries.FLUID.bindTags(Map.of(FluidTags.LAVA, List.of(Fluids.LAVA.builtInRegistryHolder(), Fluids.FLOWING_LAVA.builtInRegistryHolder())));
    }
    /** A square lake of lava in the Nether, 24 to every side and six deep, with its surface in the blocks at 31. */
    private static final class Lake implements BlockGetter {
        final Map<BlockPos, BlockState> put = new HashMap<>();
        Lake put(int x, int y, int z, Block what) {
            put.put(new BlockPos(x, y, z), what.defaultBlockState());
            return this;
        }
        @Override public BlockEntity getBlockEntity(BlockPos at) { return null; }
        @Override public BlockState getBlockState(BlockPos at) {
            BlockState is = put.get(at);
            boolean in = Math.abs(at.getX()) <= 24 && Math.abs(at.getZ()) <= 24;
            return is != null ? is : (at.getY() > 31 ? Blocks.AIR : in && at.getY() > 25 ? Blocks.LAVA : Blocks.NETHERRACK).defaultBlockState();
        }
        @Override public FluidState getFluidState(BlockPos at) { return getBlockState(at).getFluidState(); }
        @Override public int getHeight() { return 256; }
        @Override public int getMinBuildHeight() { return 0; }
        Pool pool(double y) { return Pool.at(new Survey.Ground(this, at -> true), .5, y, .5, 30); }
        Pool read(double y) {
            Pool pool = pool(y);
            assertNotNull(pool);
            int ticks = 1;
            while (!pool.tick()) ticks++;
            assertTrue(ticks < 40, "read in " + ticks + " ticks");
            return pool;
        }
    }

    @Test void howDeepItIsAndWhereItEnds() {
        for (double y : new double[]{27.2, 30.5, 32.1}) {
            Pool pool = new Lake().read(y);
            assertEquals(31.89, pool.y, .02, "its surface, from " + y);
            assertTrue(pool.holds(5.5, 5.5, -5.5, 6));
            assertFalse(pool.holds(5.5, 5.5, -7, 0), "deeper than it is");
            assertTrue(pool.holds(22.5, 0, -2, 0));
            assertFalse(pool.holds(26.5, 0, -1, 0), "ashore");
        }
    }
    @Test void whatStandsInItAndHangsOverIt() {
        Lake lake = new Lake().put(10, 31, 0, Blocks.BASALT).put(-10, 29, 0, Blocks.BASALT).put(0, 35, 12, Blocks.NETHERRACK);
        Pool pool = lake.read(30);
        assertFalse(pool.holds(10.5, .5, -.5, 0), "a rock");
        assertFalse(pool.holds(11.5, .5, -.5, 0), "right beside it");
        assertTrue(pool.holds(13.5, .5, -3, 3));
        assertTrue(pool.holds(-9.5, .5, -1.5, 3), "over one that is under the surface");
        assertFalse(pool.holds(-9.5, .5, -4, 3));
        assertTrue(pool.holds(.5, 12.5, -3, 2));
        assertFalse(pool.holds(.5, 12.5, -3, 5), "under a ceiling");
    }
    @Test void anotherLakeIsNotOfIt() {
        Lake lake = new Lake();
        for (int z = -24; z <= 24; z++) for (int y = 26; y <= 31; y++) lake.put(12, y, z, Blocks.BLACKSTONE);
        Pool pool = lake.read(30);
        assertTrue(pool.holds(5.5, 0, -3, 0));
        assertFalse(pool.holds(18.5, 0, -1, 0), "behind a wall");
    }
    @Test void thereIsNoneAshoreNorInACave() {
        Lake dry = new Lake();
        dry.put(0, 31, 0, Blocks.NETHERRACK);
        assertNull(dry.pool(32.1));
        Pool lid = new Lake().put(0, 32, 0, Blocks.NETHERRACK).read(30);
        assertFalse(lid.holds(5.5, 5.5, -1, 0), "with a lid right over it");
    }
}
