package dev.zsskayr.merlins_inferno.gametest;

import java.util.List;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Run only with explicit permission to start a GameTest server. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class MonaziteGameTests {
    private static LootTable table(GameTestHelper h) {
        return h.getLevel().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath("merlins_inferno", "blocks/monazite_block")));
    }

    private static LootParams params(GameTestHelper h, ItemStack tool, boolean explosion) {
        var builder = new LootParams.Builder(h.getLevel())
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 2, 2))))
                .withParameter(LootContextParams.BLOCK_STATE, ModBlocks.MONAZITE_BLOCK.get().defaultBlockState())
                .withParameter(LootContextParams.TOOL, tool);
        if (explosion) builder.withParameter(LootContextParams.THIS_ENTITY, new PrimedTnt(h.getLevel(), 0, 0, 0, null))
                .withParameter(LootContextParams.EXPLOSION_RADIUS, 4.0F);
        return builder.create(LootContextParamSets.BLOCK);
    }

    private static boolean assertOutcome(GameTestHelper h, List<ItemStack> drops) {
        h.assertTrue(drops.size() == 1, "Exactly one mutually exclusive result per block");
        ItemStack drop = drops.getFirst();
        boolean rare = drop.is(ModItems.RARE_EARTH_ELEMENT.get());
        h.assertTrue((rare && drop.getCount() == 1) || (drop.is(ModItems.MONAZITE.get()) && drop.getCount() == 3),
                "A result is either three Monazite or one Rare Earth Element");
        return rare;
    }

    @GameTest(template = "bench_empty")
    public static void miningFortuneAndExplosionUseTheSameLottery(GameTestHelper h) {
        var table = table(h);
        ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
        ItemStack fortune = pick.copy();
        fortune.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
        var normal = params(h, pick, false);
        var enchanted = params(h, fortune, false);
        var tnt = params(h, ItemStack.EMPTY, true);
        int rare = 0;
        for (int seed = 1; seed <= 2000; seed++) {
            var drops = table.getRandomItems(normal, seed);
            if (assertOutcome(h, drops)) rare++;
            h.assertTrue(ItemStack.matches(drops.getFirst(), table.getRandomItems(enchanted, seed).getFirst()),
                    "Fortune must not change the seeded result");
            var blastDrops = table.getRandomItems(tnt, seed);
            assertOutcome(h, blastDrops);
            h.assertTrue(ItemStack.matches(drops.getFirst(), blastDrops.getFirst()),
                    "TNT with explosion decay uses the same result and never loses drops");
        }
        h.assertTrue(rare > 220 && rare < 380, "The fixed seed sample is consistent with 15% rare drops");
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void silkTouchAndWrongTools(GameTestHelper h) {
        var silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        var drops = table(h).getRandomItems(params(h, silk, false), 17);
        h.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.MONAZITE_BLOCK_ITEM.get())
                && drops.getFirst().getCount() == 1, "Silk Touch recovers one intact block");
        for (ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.DIAMOND_AXE))) {
            h.assertTrue(table(h).getRandomItems(params(h, tool, false), 17).isEmpty(), "Wrong tools give no loot");
        }
        h.succeed();
    }

    @GameTest(template = "bench_empty")
    public static void actualTntBlastPreservesTheCompleteResult(GameTestHelper h) {
        var level = h.getLevel();
        boolean oldDecay = level.getGameRules().getBoolean(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY);
        try {
            level.getGameRules().getRule(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY).set(true, level.getServer());
            BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
            level.setBlock(pos, ModBlocks.MONAZITE_BLOCK.get().defaultBlockState(), 3);
            var tnt = new PrimedTnt(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, null);
            // Uses the vanilla TNT explosion path synchronously, with a real TNT source.
            level.explode(tnt, tnt.getX(), tnt.getY(), tnt.getZ(), 4, Level.ExplosionInteraction.TNT);
            h.assertTrue(level.getBlockState(pos).isAir(), "TNT destroys the mineral block");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)).stream()
                    .map(ItemEntity::getItem).filter(s -> s.is(ModItems.MONAZITE.get()) || s.is(ModItems.RARE_EARTH_ELEMENT.get())).toList();
            assertOutcome(h, drops);
        } finally {
            level.getGameRules().getRule(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY).set(oldDecay, level.getServer());
        }
        h.succeed();
    }
}
