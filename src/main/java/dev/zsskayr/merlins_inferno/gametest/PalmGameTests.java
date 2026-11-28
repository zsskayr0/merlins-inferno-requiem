package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Prepared for a separately authorized GameTest server; compilation never starts Minecraft. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class PalmGameTests {
    private static final Block[] SOILS = {Blocks.SAND, Blocks.RED_SAND, Blocks.GRASS_BLOCK, Blocks.DIRT,
            Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.ROOTED_DIRT};

    @GameTest(template = "bench_empty")
    public static void explicitPlantingSoilsAndBonemeal(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(2,2,2));
        var sapling = ModBlocks.PALM_SAPLING.get();
        for (Block soil : SOILS) {
            h.getLevel().setBlock(pos.below(), soil.defaultBlockState(), 2);
            h.assertTrue(sapling.defaultBlockState().canSurvive(h.getLevel(), pos), "Palm accepts " + soil);
        }
        h.getLevel().setBlock(pos.below(), Blocks.GRAVEL.defaultBlockState(), 2);
        h.assertTrue(!sapling.defaultBlockState().canSurvive(h.getLevel(), pos), "Gravel is not a planting soil");
        h.getLevel().setBlock(pos.below(), Blocks.SAND.defaultBlockState(), 2);
        h.getLevel().setBlock(pos, sapling.defaultBlockState(), 2);
        sapling.performBonemeal(h.getLevel(), RandomSource.create(42), pos, h.getLevel().getBlockState(pos));
        h.assertTrue(h.getLevel().getBlockState(pos).getValue(SaplingBlock.STAGE) == 1, "Bonemeal advances the vanilla growth stage on sand");
        h.succeed();
    }

    private static void grow(GameTestHelper h, boolean boneMeal) {
        var level = h.getLevel();
        var origin = h.absolutePos(new BlockPos(20,2,20));
        h.assertTrue(!level.getBiome(origin).is(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("merlins_inferno","vestra")),
                "This test must exercise cultivation outside Vestra");
        for (int x=-18;x<=18;x++) for (int z=-18;z<=18;z++) level.setBlock(origin.offset(x,-1,z),Blocks.SAND.defaultBlockState(),2);
        var sapling = ModBlocks.PALM_SAPLING.get();
        var state = sapling.defaultBlockState().setValue(SaplingBlock.STAGE,1);
        level.setBlock(origin,state,2);
        if (boneMeal) sapling.performBonemeal(level,RandomSource.create(88),origin,state);
        else sapling.advanceTree(level,origin,state,RandomSource.create(88));
        h.assertTrue(level.getBlockState(origin).is(Blocks.JUNGLE_LOG),"A palm trunk replaces the planted sapling on sand");
        int leaves=0;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-18,0,-18),origin.offset(18,28,18))) {
            if (level.getBlockState(pos).is(ModBlocks.PALM_LEAVES.get())) {
                leaves++;
            }
        }
        h.assertTrue(leaves>20,"An authored palm crown grows, not a vanilla Jungle tree");
        h.succeed();
    }

    @GameTest(template = "palm_empty")
    public static void stageGrowthOutsideVestraOnSand(GameTestHelper h) { grow(h,false); }

    @GameTest(template = "palm_empty")
    public static void bonemealGrowsAuthoredPalmOutsideVestra(GameTestHelper h) { grow(h,true); }

    @GameTest(template = "bench_empty")
    public static void palmLeavesAndVanillaJungleLeavesHaveSeparateDrops(GameTestHelper h) {
        var level=h.getLevel();
        var pos=h.absolutePos(new BlockPos(2,2,2));
        var state=ModBlocks.PALM_LEAVES.get().defaultBlockState();
        level.setBlock(pos,state,2);
        boolean gotPalm=false;
        for (int i=0;i<600;i++) {
            var builder=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.TOOL,ItemStack.EMPTY);
            for (ItemStack drop : state.getDrops(builder)) {
                h.assertTrue(!drop.is(Items.JUNGLE_SAPLING),"Palm Leaves do not produce Jungle Saplings");
                gotPalm |= drop.is(ModItems.PALM_SAPLING_ITEM.get());
            }
        }
        h.assertTrue(gotPalm,"Palm Saplings appear at the vanilla Jungle drop chance");
        state=Blocks.JUNGLE_LEAVES.defaultBlockState();
        level.setBlock(pos,state,2);
        boolean gotJungle=false;
        for (int i=0;i<600;i++) {
            var builder=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(pos))
                    .withParameter(LootContextParams.TOOL,ItemStack.EMPTY);
            for (ItemStack drop : state.getDrops(builder)) {
                h.assertTrue(!drop.is(ModItems.PALM_SAPLING_ITEM.get()),"Vanilla Jungle Leaves never produce Palm Saplings");
                gotJungle |= drop.is(Items.JUNGLE_SAPLING);
            }
        }
        h.assertTrue(gotJungle,"Vanilla Jungle Sapling drops remain intact");
        h.succeed();
    }
}
