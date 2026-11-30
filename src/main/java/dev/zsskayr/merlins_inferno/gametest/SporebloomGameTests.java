package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.registry.SporebloomFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class SporebloomGameTests {
    @GameTest(template = "palm_empty")
    public static void plantedHostAndRepeatHarvest(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(20, 2, 20));
        var flora = SporebloomFlora.MOSS;
        for (Block soil : new Block[]{Blocks.DIRT, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK}) {
            level.setBlock(origin.below(), soil.defaultBlockState(), 2);
            h.assertTrue(flora.sporeling.get().defaultBlockState().canSurvive(level, origin), "Accepts " + soil);
        }
        for (var pos : BlockPos.betweenClosed(origin.offset(-15,-1,-15), origin.offset(15,-1,15)))
            level.setBlock(pos, Blocks.MOSS_BLOCK.defaultBlockState(), 2);
        var plant = flora.sporeling.get();
        var seed = plant.defaultBlockState().setValue(SaplingBlock.STAGE, 1);
        level.setBlock(origin, seed, 2);
        // A low ceiling blocks every possible model. Both the obstacle and the seed must survive.
        for (var pos : BlockPos.betweenClosed(origin.offset(-15,1,-15), origin.offset(15,1,15)))
            level.setBlock(pos, Blocks.GLASS.defaultBlockState(), 2);
        plant.performBonemeal(level, RandomSource.create(35), origin, seed);
        h.assertTrue(level.getBlockState(origin).equals(seed), "Failed growth preserves the staged sporeling");
        for (var pos : BlockPos.betweenClosed(origin.offset(-15,1,-15), origin.offset(15,1,15))) {
            h.assertTrue(level.getBlockState(pos).is(Blocks.GLASS), "Glass preserved");
            level.removeBlock(pos, false);
        }
        plant.performBonemeal(level, RandomSource.create(35), origin, seed);
        h.assertTrue(level.getBlockState(origin).is(Blocks.MUSHROOM_STEM), "The host grows outside Evergarden");
        BlockPos fruitPos = null;
        boolean cap = false;
        for (var pos : BlockPos.betweenClosed(origin.offset(-15,0,-15), origin.offset(15,12,15))) {
            var state = level.getBlockState(pos);
            if (state.is(flora.fruit.get())) fruitPos = pos.immutable();
            cap |= state.is(flora.cap());
        }
        h.assertTrue(cap && fruitPos != null, "A green cap and a matching crop grew");
        var fruit = flora.fruit.get();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (int harvest = 0; harvest < 2; harvest++) {
            var state = level.getBlockState(fruitPos);
            while (state.getValue(CocoaBlock.AGE) < 2) {
                fruit.performBonemeal(level, level.random, fruitPos, state);
                state = level.getBlockState(fruitPos);
            }
            state.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(fruitPos), Direction.UP, fruitPos, false));
            h.assertTrue(level.getBlockState(fruitPos).getValue(CocoaBlock.AGE) == 0, "Harvest resets the crop");
        }
        level.removeBlock(fruitPos.relative(level.getBlockState(fruitPos).getValue(CocoaBlock.FACING)), false);
        h.assertTrue(level.isEmptyBlock(fruitPos), "The unsupported crop falls");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void distinctBrownFoods(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (var flora : new SporebloomFlora[]{SporebloomFlora.GENTLE, SporebloomFlora.FALSE}) {
            player.removeAllEffects();
            var stack = new ItemStack(flora.food.get());
            stack.finishUsingItem(h.getLevel(), player);
            boolean good = flora == SporebloomFlora.GENTLE;
            h.assertTrue(player.hasEffect(MobEffects.REGENERATION) == good
                    && player.hasEffect(MobEffects.POISON) != good, "Eating " + flora.id + " gives its fixed effect");
        }
        h.succeed();
    }

    @GameTest(template = "palm_empty", skyAccess = true)
    public static void naturalGrowthAndFourGardeners(GameTestHelper h) {
        var level = h.getLevel();
        var flora = SporebloomFlora.BLUE;
        var seed = flora.sporeling.get().defaultBlockState();
        var center = h.absolutePos(new BlockPos(20, 3, 20));
        for (var soil : BlockPos.betweenClosed(center.offset(-19,-1,-19), center.offset(19,-1,19)))
            level.setBlock(soil, Blocks.PODZOL.defaultBlockState(), 2);
        for (int dx : new int[]{-10, 10}) for (int dz : new int[]{-10, 10}) {
            var pos = center.offset(dx, 0, dz);
            level.setBlock(pos, seed, 2);
            level.setBlock(pos.offset(2,-1,0), Blocks.GLOWSTONE.defaultBlockState(), 2);
        }
        // Light updates are queued by ServerLevel. Start the growth callbacks after propagation.
        h.runAfterDelay(30, () -> tickGardens(h, center));
    }

    private static void tickGardens(GameTestHelper h, BlockPos center) {
        var level = h.getLevel();
        var flora = SporebloomFlora.BLUE;
        var random = RandomSource.create(427);
        for (int dx : new int[]{-10, 10}) for (int dz : new int[]{-10, 10}) {
            var pos = center.offset(dx, 0, dz);
            h.assertTrue(level.getMaxLocalRawBrightness(pos.above()) >= 9, "The garden has growing light");
            // Deliver the random-tick callback directly, independent of the server's randomTickSpeed.
            for (int tick = 0; tick < 240 && level.getBlockState(pos).is(flora.sporeling.get()); tick++)
                level.getBlockState(pos).randomTick(level, pos, random);
            h.assertTrue(level.getBlockState(pos).is(Blocks.MUSHROOM_STEM), "A naturally ticked blue host grows");
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            boolean harvested = false;
            for (var cell : BlockPos.betweenClosed(pos.offset(-10,0,-10), pos.offset(10,4,10))) {
                var state = level.getBlockState(cell);
                if (!state.is(flora.fruit.get())) continue;
                for (int tick = 0; tick < 180 && state.getValue(CocoaBlock.AGE) < 2; tick++) {
                    state.randomTick(level, cell, random);
                    state = level.getBlockState(cell);
                }
                h.assertTrue(state.getValue(CocoaBlock.AGE) == 2, "Random ticks ripen the blue fruit");
                state.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(cell), Direction.UP, cell, false));
                harvested = level.getBlockState(cell).getValue(CocoaBlock.AGE) == 0;
                break;
            }
            h.assertTrue(harvested, "Each gardener harvests a renewable crop");
        }
        h.succeed();
    }
}
