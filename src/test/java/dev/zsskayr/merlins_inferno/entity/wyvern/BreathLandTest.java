package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.block.BorealFrostBlock;
import dev.zsskayr.merlins_inferno.block.BreathMarkBlock;
import dev.zsskayr.merlins_inferno.block.MoltenStoneBlock;
import dev.zsskayr.merlins_inferno.block.SolarScorchBlock;
import dev.zsskayr.merlins_inferno.block.ThinIceBlock;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** What a breath does to the land: only stone of the land melts, only still water freezes, and its mark goes from its edge. */
class BreathLandTest {
    @BeforeAll static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    @Test void onlyStoneOfTheLandMelts() {
        for (Block stone : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRANITE, Blocks.NETHERRACK, Blocks.END_STONE)) assertTrue(MoltenStoneBlock.melts(stone.defaultBlockState()), stone + "");
        for (Block other : List.of(Blocks.STONE_BRICKS, Blocks.COBBLESTONE, Blocks.POLISHED_GRANITE, Blocks.OBSIDIAN, Blocks.IRON_ORE, Blocks.GRASS_BLOCK, Blocks.SAND, Blocks.OAK_PLANKS, Blocks.AIR, Blocks.BEDROCK))
            assertFalse(MoltenStoneBlock.melts(other.defaultBlockState()), other + "");
        // laid on its side by somebody, it would come back upright
        assertFalse(MoltenStoneBlock.melts(Blocks.DEEPSLATE.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X)));
    }
    @Test void goesFromItsEdge() {
        for (int seconds : new int[]{SolarScorchBlock.HOT, SolarScorchBlock.EMBERS, SolarScorchBlock.SOOT, BorealFrostBlock.THICK, BorealFrostBlock.RIME, BorealFrostBlock.WET}) {
            assertTrue(BreathMarkBlock.ticks(seconds, 0) < BreathMarkBlock.ticks(seconds, .5F) && BreathMarkBlock.ticks(seconds, .5F) < BreathMarkBlock.ticks(seconds, 1));
            assertEquals(seconds * 20, BreathMarkBlock.ticks(seconds, .65F));
        }
    }
    @Test void deepestInItsMiddle() {
        var mark = new Object() { int at(double off) { return BreathMarkBlock.deeper(-1, (float) (1 - off * off), false); } };
        assertEquals(3, mark.at(0));
        assertEquals(0, mark.at(.95));
        for (double off = .1; off < 1; off += .1) assertTrue(mark.at(off) <= mark.at(off - .1));
        assertEquals(2, BreathMarkBlock.deeper(2, .1F, true), "never less than it was");
        assertEquals(1, BreathMarkBlock.deeper(0, .1F, true), "and its edge goes one step deeper at the most");
        assertEquals(1, BreathMarkBlock.deeper(1, .1F, true));
    }
    @Test void grassAndFlowersDieAndNothingElse() {
        for (Block plant : List.of(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.DEAD_BUSH, Blocks.POPPY, Blocks.TORCHFLOWER, Blocks.ROSE_BUSH, Blocks.PINK_PETALS, Blocks.CRIMSON_ROOTS, Blocks.VINE))
            assertTrue(WyvernGrief.withers(plant.defaultBlockState()), plant + "");
        // all of these are among the game's flowers or what may be built over
        for (Block other : List.of(Blocks.CHERRY_LEAVES, Blocks.FLOWERING_AZALEA, Blocks.FLOWERING_AZALEA_LEAVES, Blocks.MANGROVE_PROPAGULE, Blocks.CHORUS_FLOWER, Blocks.SEAGRASS, Blocks.WATER, Blocks.SNOW, Blocks.LIGHT, Blocks.STRUCTURE_VOID))
            assertFalse(WyvernGrief.withers(other.defaultBlockState()), other + "");
    }
    @Test void theWindHasLeavesOffAtOnceAndTurfInTheEnd() {
        for (Block loose : List.of(Blocks.OAK_LEAVES, Blocks.CHERRY_LEAVES, Blocks.AZALEA_LEAVES, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.POPPY, Blocks.SUNFLOWER)) assertTrue(WyvernGrief.loose(loose.defaultBlockState()), loose + "");
        for (Block firm : List.of(Blocks.OAK_LOG, Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.OAK_SAPLING, Blocks.WHEAT, Blocks.CARROTS, Blocks.MELON_STEM, Blocks.NETHER_WART, Blocks.OAK_PLANKS, Blocks.WATER)) assertFalse(WyvernGrief.loose(firm.defaultBlockState()), firm + "");
        int[] bare = new int[14];
        for (BlockPos pos : BlockPos.betweenClosed(0, 64, 0, 31, 64, 31)) for (int waves = 0; waves < 14; waves++) if (WyvernGrief.bares(pos, waves)) bare[waves]++;
        // two waves a second: none of it within 2.5 s, some of it by 3 s, all of it by 5 s
        assertEquals(0, bare[5]);
        assertTrue(bare[6] > 50 && bare[8] > bare[6] + 100 && bare[8] < 1024, java.util.Arrays.toString(bare));
        assertEquals(1024, bare[10]);
    }
    @Test void onlyStillWaterFreezes() {
        assertTrue(ThinIceBlock.freezes(Blocks.WATER.defaultBlockState()));
        assertFalse(ThinIceBlock.freezes(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3)), "what flows would come back as a spring");
        for (Block other : List.of(Blocks.LAVA, Blocks.SEAGRASS, Blocks.KELP, Blocks.AIR, Blocks.ICE)) assertFalse(ThinIceBlock.freezes(other.defaultBlockState()), other + "");
    }
}
